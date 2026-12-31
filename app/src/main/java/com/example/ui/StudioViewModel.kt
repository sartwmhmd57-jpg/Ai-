package com.example.ui

import android.app.Application
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiResult
import com.example.ai.GeminiVideoAiService
import com.example.data.AppDatabase
import com.example.data.AspectMode
import com.example.data.ChannelCategory
import com.example.data.ExportProgress
import com.example.data.ExportQuality
import com.example.data.MotionStyle
import com.example.data.ProjectEntity
import com.example.data.ProjectRepository
import com.example.data.ProjectSummaryRelation
import com.example.data.SceneEntity
import com.example.data.StudioSettings
import com.example.data.UserPreferences
import com.example.media.MediaStorageHelper
import com.example.media.VideoExporter
import com.example.media.VoiceoverEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "StudioViewModel"

enum class AppTab {
    HOME,
    STUDIO,
    LIBRARY
}

sealed interface GenerationStatus {
    data object Idle : GenerationStatus
    data class Loading(val label: String) : GenerationStatus
    data class Error(val message: String) : GenerationStatus
}

sealed interface ExportUiState {
    data object Idle : ExportUiState
    data class Running(val progress: ExportProgress) : ExportUiState
    data class Done(
        val videoPath: String,
        val sizeBytes: Long,
        val durationSec: Int,
        val gallerySaved: Boolean,
        val projectTitle: String
    ) : ExportUiState
    data class Error(val message: String) : ExportUiState
}

data class StudioUiState(
    val currentTab: AppTab = AppTab.HOME,
    val topicInput: String = "",
    val selectedCategory: ChannelCategory = ChannelCategory.MYSTERY,
    val selectedAspectMode: AspectMode = AspectMode.PORTRAIT_9_16,
    val desiredSceneCount: Int = 4,
    val planGeneration: GenerationStatus = GenerationStatus.Idle,
    val activeProject: ProjectEntity? = null,
    val scenes: List<SceneEntity> = emptyList(),
    val selectedSceneId: Long? = null,
    val generatingImageSceneIds: Set<Long> = emptySet(),
    val sceneImageErrors: Map<Long, String> = emptyMap(),
    val isPreviewPlaying: Boolean = false,
    val isSpeaking: Boolean = false,
    val hasArabicVoice: Boolean = true,
    val exportState: ExportUiState = ExportUiState.Idle,
    val settings: StudioSettings = StudioSettings(),
    val projects: List<ProjectSummaryRelation> = emptyList(),
    val statusBanner: String? = null
)

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class StudioViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val repository = ProjectRepository(db.projectDao())
    private val preferences = UserPreferences(application)
    private val aiService = GeminiVideoAiService()
    private val voiceoverEngine = VoiceoverEngine(application)
    private val videoExporter = VideoExporter(application, voiceoverEngine)

    private val _currentTab = MutableStateFlow(AppTab.HOME)
    private val _topicInput = MutableStateFlow("")
    private val _selectedCategory = MutableStateFlow(ChannelCategory.MYSTERY)
    private val _selectedAspectMode = MutableStateFlow(AspectMode.PORTRAIT_9_16)
    private val _desiredSceneCount = MutableStateFlow(4)
    private val _planGeneration = MutableStateFlow<GenerationStatus>(GenerationStatus.Idle)
    private val _activeProjectId = MutableStateFlow<Long?>(null)
    private val _selectedSceneId = MutableStateFlow<Long?>(null)
    private val _generatingImageSceneIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _sceneImageErrors = MutableStateFlow<Map<Long, String>>(emptyMap())
    private val _isPreviewPlaying = MutableStateFlow(false)
    private val _exportState = MutableStateFlow<ExportUiState>(ExportUiState.Idle)
    private val _statusBanner = MutableStateFlow<String?>(null)

    private var previewJob: Job? = null
    private var exportJob: Job? = null

    private val settingsFlow: StateFlow<StudioSettings> = preferences.settingsFlow.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StudioSettings()
    )

    private val projectsFlow: StateFlow<List<ProjectSummaryRelation>> =
        repository.projectSummaries.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val activeProjectFlow = _activeProjectId.flatMapLatest { id ->
        if (id == null) flowOf(null) else repository.observeProject(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    private val activeScenesFlow = _activeProjectId.flatMapLatest { id ->
        if (id == null) flowOf(emptyList()) else repository.observeScenes(id)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val uiState: StateFlow<StudioUiState> = combine(
        combine(_currentTab, _topicInput, _selectedCategory, _selectedAspectMode, _desiredSceneCount) {
                tab, topic, cat, aspect, count ->
            CreatorInputs(tab, topic, cat, aspect, count)
        },
        combine(_planGeneration, activeProjectFlow, activeScenesFlow, _selectedSceneId) {
                gen, proj, scenes, selId ->
            val resolvedSelId = selId?.takeIf { id -> scenes.any { it.id == id } }
                ?: scenes.firstOrNull()?.id
            ActiveData(gen, proj, scenes, resolvedSelId)
        },
        combine(_generatingImageSceneIds, _sceneImageErrors, _isPreviewPlaying, _exportState, _statusBanner) {
                genIds, imgErrs, playing, exp, banner ->
            RuntimeFlags(genIds, imgErrs, playing, exp, banner)
        },
        combine(voiceoverEngine.isSpeaking, voiceoverEngine.hasArabicVoice, settingsFlow, projectsFlow) {
                speaking, hasAr, settings, projs ->
            SystemData(speaking, hasAr, settings, projs)
        }
    ) { inputs, active, flags, system ->
        StudioUiState(
            currentTab = inputs.tab,
            topicInput = inputs.topic,
            selectedCategory = inputs.category,
            selectedAspectMode = inputs.aspect,
            desiredSceneCount = inputs.sceneCount,
            planGeneration = active.generation,
            activeProject = active.project,
            scenes = active.scenes,
            selectedSceneId = active.selectedSceneId,
            generatingImageSceneIds = flags.generatingIds,
            sceneImageErrors = flags.imageErrors,
            isPreviewPlaying = flags.isPlaying,
            isSpeaking = system.isSpeaking,
            hasArabicVoice = system.hasArabicVoice,
            exportState = flags.exportState,
            settings = system.settings,
            projects = system.projects,
            statusBanner = flags.statusBanner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StudioUiState()
    )

    private data class CreatorInputs(
        val tab: AppTab,
        val topic: String,
        val category: ChannelCategory,
        val aspect: AspectMode,
        val sceneCount: Int
    )

    private data class ActiveData(
        val generation: GenerationStatus,
        val project: ProjectEntity?,
        val scenes: List<SceneEntity>,
        val selectedSceneId: Long?
    )

    private data class RuntimeFlags(
        val generatingIds: Set<Long>,
        val imageErrors: Map<Long, String>,
        val isPlaying: Boolean,
        val exportState: ExportUiState,
        val statusBanner: String?
    )

    private data class SystemData(
        val isSpeaking: Boolean,
        val hasArabicVoice: Boolean,
        val settings: StudioSettings,
        val projects: List<ProjectSummaryRelation>
    )

    init {
        viewModelScope.launch {
            preferences.settingsFlow.collect { s ->
                if (_activeProjectId.value == null) {
                    _selectedAspectMode.value = s.defaultAspectMode
                }
            }
        }
    }

    fun selectTab(tab: AppTab) {
        if (tab != AppTab.STUDIO) {
            stopPreview()
        }
        _currentTab.value = tab
    }

    fun onTopicChange(value: String) {
        _topicInput.value = value
        if (_planGeneration.value is GenerationStatus.Error) {
            _planGeneration.value = GenerationStatus.Idle
        }
    }

    fun selectCategory(category: ChannelCategory) {
        _selectedCategory.value = category
    }

    fun applySampleIdea(category: ChannelCategory) {
        _selectedCategory.value = category
        _topicInput.value = category.samplePrompt
        _planGeneration.value = GenerationStatus.Idle
    }

    fun selectAspectMode(mode: AspectMode) {
        _selectedAspectMode.value = mode
        viewModelScope.launch { preferences.updateAspectMode(mode) }
    }

    fun setDesiredSceneCount(count: Int) {
        _desiredSceneCount.value = count.coerceIn(3, 6)
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun clearPlanError() {
        _planGeneration.value = GenerationStatus.Idle
    }

    fun clearExportState() {
        _exportState.value = ExportUiState.Idle
    }

    fun generateProjectFromTopic() {
        val topic = _topicInput.value.trim()
        if (topic.isBlank()) {
            _planGeneration.value = GenerationStatus.Error("اكتب فكرة الفيديو أو اختر أحد الاقتراحات السريعة أولاً.")
            return
        }
        val category = _selectedCategory.value
        val aspect = _selectedAspectMode.value
        val sceneCount = _desiredSceneCount.value
        val currentSettings = settingsFlow.value

        viewModelScope.launch {
            _planGeneration.value = GenerationStatus.Loading("جاري البحث وصياغة مشاهد \"خلف مشهد\" بالذكاء الاصطناعي...")
            try {
                when (val result = aiService.generateVideoPlan(topic, category, sceneCount, aspect)) {
                    is AiResult.Success -> {
                        val plan = result.data
                        val project = ProjectEntity(
                            title = plan.title,
                            topic = topic,
                            category = category.labelAr,
                            hook = plan.hook,
                            researchSummary = plan.researchSummary,
                            hashtags = plan.hashtags,
                            aspectMode = aspect.name,
                            showWatermark = currentSettings.showWatermark,
                            showCaptions = currentSettings.showCaptions,
                            speechRate = currentSettings.speechRate,
                            speechPitch = currentSettings.speechPitch
                        )
                        val sceneEntities = plan.scenes.mapIndexed { idx, draft ->
                            SceneEntity(
                                projectId = 0L,
                                orderIndex = idx,
                                title = draft.title,
                                narration = draft.narration,
                                caption = draft.caption,
                                imagePrompt = draft.imagePrompt,
                                motionStyle = draft.motionStyle.name,
                                durationSeconds = draft.durationSeconds
                            )
                        }
                        val projectId = repository.createProjectWithScenes(project, sceneEntities)
                        _activeProjectId.value = projectId
                        _selectedSceneId.value = null
                        _sceneImageErrors.value = emptyMap()
                        _planGeneration.value = GenerationStatus.Idle
                        _currentTab.value = AppTab.STUDIO
                        _statusBanner.value = "تم إعداد ${sceneEntities.size} مشاهد! ولّد صور AI أو اختر صوراً من جهازك ثم صدّر الفيديو."
                    }
                    is AiResult.Error -> {
                        _planGeneration.value = GenerationStatus.Error(result.messageAr)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Unexpected error creating AI plan", e)
                _planGeneration.value = GenerationStatus.Error(
                    e.localizedMessage ?: "حدث خطأ غير متوقع أثناء إنشاء السيناريو."
                )
            }
        }
    }

    fun createManualPhotoProject() {
        val topic = _topicInput.value.trim().ifBlank { "حلقة جديدة - خلف مشهد" }
        val category = _selectedCategory.value
        val aspect = _selectedAspectMode.value
        val s = settingsFlow.value

        viewModelScope.launch {
            val project = ProjectEntity(
                title = topic,
                topic = topic,
                category = category.labelAr,
                hook = "",
                researchSummary = "مشروع صور وصوت يدوي لقناة خلف مشهد.",
                hashtags = "#خلف_مشهد",
                aspectMode = aspect.name,
                showWatermark = s.showWatermark,
                showCaptions = s.showCaptions,
                speechRate = s.speechRate,
                speechPitch = s.speechPitch
            )
            val starterScenes = listOf(
                SceneEntity(
                    projectId = 0L,
                    orderIndex = 0,
                    title = "المقدمة",
                    narration = "أهلاً بكم في حلقة جديدة من خلف مشهد. اليوم سنكتشف تفاصيل لم يرها الجميع من قبل.",
                    caption = "خلف مشهد • قصة اليوم",
                    imagePrompt = "dark cinematic studio spotlight opening scene, moody atmospheric dust, warm gold light, no text",
                    motionStyle = MotionStyle.ZOOM_IN.name,
                    durationSeconds = 6
                ),
                SceneEntity(
                    projectId = 0L,
                    orderIndex = 1,
                    title = "الحقيقة المخفية",
                    narration = "أضف صورتك من الجهاز واكتب هنا التعليق الصوتي الذي ترغب في إضافته لهذا المشهد.",
                    caption = "الحقيقة وراء الكواليس",
                    imagePrompt = "mysterious glowing evidence desk dark dramatic film still, warm amber lighting, no text",
                    motionStyle = MotionStyle.PAN_LEFT.name,
                    durationSeconds = 6
                ),
                SceneEntity(
                    projectId = 0L,
                    orderIndex = 2,
                    title = "الخاتمة",
                    narration = "لا تنسَ الاشتراك في قناة خلف مشهد ومشاركة رأيك في التعليقات.",
                    caption = "اشترك في خلف مشهد",
                    imagePrompt = "cinematic camera lens sunset bokeh dark obsidian background, warm rim light, no text",
                    motionStyle = MotionStyle.ZOOM_OUT.name,
                    durationSeconds = 5
                )
            )
            val projectId = repository.createProjectWithScenes(project, starterScenes)
            _activeProjectId.value = projectId
            _selectedSceneId.value = null
            _sceneImageErrors.value = emptyMap()
            _currentTab.value = AppTab.STUDIO
            _statusBanner.value = "تم فتح مشروع جاهز — أضف صورك أو ولّد الصور بالذكاء الاصطناعي."
        }
    }

    fun openProject(projectId: Long) {
        stopPreview()
        _activeProjectId.value = projectId
        _selectedSceneId.value = null
        _sceneImageErrors.value = emptyMap()
        _currentTab.value = AppTab.STUDIO
    }

    fun deleteProject(projectId: Long) {
        viewModelScope.launch {
            val project = repository.getProjectById(projectId) ?: return@launch
            val scenes = repository.getScenesByProjectId(projectId)
            scenes.forEach { scene ->
                scene.imagePath?.let { path -> File(path).delete() }
            }
            project.exportedVideoPath?.let { path -> File(path).delete() }
            if (_activeProjectId.value == projectId) {
                stopPreview()
                _activeProjectId.value = null
                _selectedSceneId.value = null
            }
            repository.deleteProject(project)
            _statusBanner.value = "تم حذف المشروع."
        }
    }

    fun selectScene(sceneId: Long) {
        stopPreview()
        _selectedSceneId.value = sceneId
    }

    fun updateScene(updated: SceneEntity) {
        viewModelScope.launch {
            repository.updateScene(updated)
        }
    }

    fun addBlankScene() {
        val projectId = _activeProjectId.value ?: return
        val currentScenes = activeScenesFlow.value
        viewModelScope.launch {
            val newScene = SceneEntity(
                projectId = projectId,
                orderIndex = currentScenes.size,
                title = "مشهد ${currentScenes.size + 1}",
                narration = "",
                caption = "",
                imagePrompt = "cinematic documentary moody lighting still, warm amber contrast, no text",
                motionStyle = MotionStyle.ZOOM_IN.name,
                durationSeconds = 6
            )
            val id = repository.insertScene(newScene)
            _selectedSceneId.value = id
        }
    }

    fun deleteScene(scene: SceneEntity) {
        val projectId = _activeProjectId.value ?: return
        val scenes = activeScenesFlow.value
        if (scenes.size <= 1) {
            _statusBanner.value = "يجب إبقاء مشهد واحد على الأقل داخل الفيديو."
            return
        }
        viewModelScope.launch {
            stopPreview()
            scene.imagePath?.let { File(it).delete() }
            repository.deleteSceneById(projectId, scene.id)
        }
    }

    fun updateActiveProject(transform: (ProjectEntity) -> ProjectEntity) {
        val current = activeProjectFlow.value ?: return
        viewModelScope.launch {
            val updated = transform(current)
            repository.updateProject(updated)
        }
    }

    fun updateExportQuality(quality: ExportQuality) {
        viewModelScope.launch { preferences.updateExportQuality(quality) }
    }

    fun generateSceneImage(scene: SceneEntity) {
        val project = activeProjectFlow.value ?: return
        if (scene.id in _generatingImageSceneIds.value) return
        val aspect = AspectMode.entries.firstOrNull { it.name == project.aspectMode }
            ?: AspectMode.PORTRAIT_9_16

        viewModelScope.launch {
            _generatingImageSceneIds.value = _generatingImageSceneIds.value + scene.id
            _sceneImageErrors.value = _sceneImageErrors.value - scene.id
            try {
                val promptToUse = scene.imagePrompt.ifBlank {
                    "cinematic documentary scene illustrating ${project.topic}, dramatic studio lighting, no text"
                }
                when (val res = aiService.generateSceneImage(promptToUse, aspect)) {
                    is AiResult.Success -> {
                        val savedPath = MediaStorageHelper.saveBitmapToInternal(
                            context = getApplication(),
                            bitmap = res.data,
                            fileName = "scene_${project.id}_${scene.id}_${System.currentTimeMillis()}"
                        )
                        res.data.recycle()
                        scene.imagePath?.let { old -> if (old != savedPath) File(old).delete() }
                        repository.updateScene(scene.copy(imagePath = savedPath))
                        _statusBanner.value = "تم توليد صورة \"${scene.title}\" بنجاح!"
                    }
                    is AiResult.Error -> {
                        _sceneImageErrors.value = _sceneImageErrors.value + (scene.id to res.messageAr)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Scene image error", e)
                _sceneImageErrors.value = _sceneImageErrors.value + (
                    scene.id to (e.localizedMessage ?: "تعذر توليد الصورة.")
                )
            } finally {
                _generatingImageSceneIds.value = _generatingImageSceneIds.value - scene.id
            }
        }
    }

    fun attachPickedPhoto(scene: SceneEntity, uri: Uri) {
        val project = activeProjectFlow.value ?: return
        viewModelScope.launch {
            val savedPath = MediaStorageHelper.copyPickedUriToInternal(
                context = getApplication(),
                uri = uri,
                fileName = "picked_${project.id}_${scene.id}_${System.currentTimeMillis()}"
            )
            if (savedPath != null) {
                scene.imagePath?.let { old -> if (old != savedPath) File(old).delete() }
                repository.updateScene(scene.copy(imagePath = savedPath))
                _sceneImageErrors.value = _sceneImageErrors.value - scene.id
                _statusBanner.value = "تم إضافة الصورة للمشهد \"${scene.title}\"."
            } else {
                _statusBanner.value = "تعذر قراءة الصورة المختارة. جرّب صورة أخرى."
            }
        }
    }

    fun toggleSpeakScene(scene: SceneEntity) {
        if (voiceoverEngine.isSpeaking.value) {
            voiceoverEngine.stopSpeaking()
            return
        }
        val project = activeProjectFlow.value
        val text = scene.narration.ifBlank { scene.caption }
        if (text.isBlank()) {
            _statusBanner.value = "اكتب نص التعليق الصوتي أولاً للاستماع."
            return
        }
        viewModelScope.launch {
            voiceoverEngine.speakPreview(
                text = text,
                rate = project?.speechRate ?: 0.96f,
                pitch = project?.speechPitch ?: 0.95f
            )
        }
    }

    fun stopVoice() {
        voiceoverEngine.stopSpeaking()
    }

    fun toggleSlideshowPreview() {
        if (_isPreviewPlaying.value) {
            stopPreview()
            return
        }
        val scenes = activeScenesFlow.value
        val project = activeProjectFlow.value
        if (scenes.isEmpty() || project == null) return

        _isPreviewPlaying.value = true
        previewJob?.cancel()
        previewJob = viewModelScope.launch {
            try {
                for (scene in scenes) {
                    _selectedSceneId.value = scene.id
                    if (scene.narration.isNotBlank()) {
                        voiceoverEngine.speakPreview(
                            text = scene.narration,
                            rate = project.speechRate,
                            pitch = project.speechPitch
                        )
                    }
                    delay((scene.durationSeconds * 1000L).coerceIn(3_000L, 12_000L))
                }
            } finally {
                _isPreviewPlaying.value = false
                voiceoverEngine.stopSpeaking()
            }
        }
    }

    fun stopPreview() {
        previewJob?.cancel()
        previewJob = null
        _isPreviewPlaying.value = false
        voiceoverEngine.stopSpeaking()
    }

    fun exportCurrentVideo() {
        val project = activeProjectFlow.value ?: return
        val scenes = activeScenesFlow.value
        if (scenes.isEmpty()) {
            _statusBanner.value = "أضف مشهداً واحداً على الأقل قبل التصدير."
            return
        }
        stopPreview()
        val quality = settingsFlow.value.exportQuality

        exportJob?.cancel()
        exportJob = viewModelScope.launch {
            _exportState.value = ExportUiState.Running(
                ExportProgress("جاري التحضير للتصدير...", 0.02f)
            )
            val result = videoExporter.exportProject(
                project = project,
                scenes = scenes,
                quality = quality,
                onProgress = { progress ->
                    _exportState.value = ExportUiState.Running(progress)
                }
            )
            result.onSuccess { exported ->
                repository.updateProject(
                    project.copy(
                        exportedVideoPath = exported.outputFile.absolutePath,
                        exportedSizeBytes = exported.sizeBytes,
                        exportedDurationSec = exported.durationSec
                    )
                )
                _exportState.value = ExportUiState.Done(
                    videoPath = exported.outputFile.absolutePath,
                    sizeBytes = exported.sizeBytes,
                    durationSec = exported.durationSec,
                    gallerySaved = exported.gallerySaved,
                    projectTitle = project.title
                )
            }.onFailure { err ->
                if (err is CancellationException) {
                    _exportState.value = ExportUiState.Idle
                    throw err
                }
                _exportState.value = ExportUiState.Error(
                    err.localizedMessage ?: "تعذر تصدير الفيديو. جرّب جودة \"سريع (مثالي لـ Tab M8)\"."
                )
            }
        }
    }

    fun cancelExport() {
        exportJob?.cancel()
        exportJob = null
        _exportState.value = ExportUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        previewJob?.cancel()
        exportJob?.cancel()
        voiceoverEngine.release()
    }
}
