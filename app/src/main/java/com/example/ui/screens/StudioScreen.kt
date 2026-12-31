package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.AspectMode
import com.example.data.ExportQuality
import com.example.data.MotionStyle
import com.example.data.ProjectEntity
import com.example.data.SceneEntity
import com.example.ui.StudioUiState
import com.example.ui.components.KenBurnsScenePreview
import com.example.ui.components.StudioBadgePill
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.DirectorCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.SuccessMint
import java.io.File

@Composable
fun StudioScreen(
    state: StudioUiState,
    onSelectScene: (Long) -> Unit,
    onUpdateScene: (SceneEntity) -> Unit,
    onAddScene: () -> Unit,
    onDeleteScene: (SceneEntity) -> Unit,
    onGenerateSceneImage: (SceneEntity) -> Unit,
    onAttachPickedPhoto: (SceneEntity, android.net.Uri) -> Unit,
    onToggleSpeakScene: (SceneEntity) -> Unit,
    onTogglePreviewPlay: () -> Unit,
    onUpdateProject: ((ProjectEntity) -> ProjectEntity) -> Unit,
    onUpdateExportQuality: (ExportQuality) -> Unit,
    onExportClick: () -> Unit,
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    val project = state.activeProject
    if (project == null) {
        EmptyStudioPrompt(onGoHome = onGoHome, modifier = modifier)
        return
    }

    val activeScene = state.scenes.firstOrNull { it.id == state.selectedSceneId }
        ?: state.scenes.firstOrNull()
    val aspectMode = AspectMode.entries.firstOrNull { it.name == project.aspectMode }
        ?: AspectMode.PORTRAIT_9_16

    // Zero-permission Android Photo Picker
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null && activeScene != null) {
            onAttachPickedPhoto(activeScene, uri)
        }
    }

    val openPhotoPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val isWideTablet = maxWidth >= 600.dp

        if (isWideTablet) {
            // Lenovo Tab M8 landscape / Tablet Two-Pane Studio
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Pane 1: Preview Monitor + Voice & Export Controls
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PreviewMonitorCard(
                        project = project,
                        scene = activeScene,
                        aspectMode = aspectMode,
                        isPlaying = state.isPreviewPlaying,
                        isGeneratingImage = activeScene?.id in state.generatingImageSceneIds,
                        totalDurationSec = state.scenes.sumOf { it.durationSeconds },
                        onTogglePlay = onTogglePreviewPlay
                    )
                    ExportControlsCard(
                        project = project,
                        exportQuality = state.settings.exportQuality,
                        hasArabicVoice = state.hasArabicVoice,
                        onUpdateProject = onUpdateProject,
                        onUpdateExportQuality = onUpdateExportQuality,
                        onExportClick = onExportClick
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Pane 2: Scenes Strip + Editor + Research Box
                LazyColumn(
                    modifier = Modifier
                        .weight(0.54f)
                        .fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 18.dp)
                ) {
                    item {
                        ProjectHeaderBar(project = project, aspectMode = aspectMode, sceneCount = state.scenes.size)
                    }
                    item {
                        SceneTimelineStrip(
                            scenes = state.scenes,
                            selectedSceneId = activeScene?.id,
                            onSelectScene = onSelectScene,
                            onAddScene = onAddScene
                        )
                    }
                    if (activeScene != null) {
                        item(key = activeScene.id) {
                            SceneEditorCard(
                                scene = activeScene,
                                sceneIndex = state.scenes.indexOfFirst { it.id == activeScene.id }.coerceAtLeast(0),
                                canDelete = state.scenes.size > 1,
                                isSpeaking = state.isSpeaking,
                                isGeneratingImage = activeScene.id in state.generatingImageSceneIds,
                                imageError = state.sceneImageErrors[activeScene.id],
                                onUpdateScene = onUpdateScene,
                                onGenerateImage = { onGenerateSceneImage(activeScene) },
                                onPickPhoto = openPhotoPicker,
                                onToggleSpeak = { onToggleSpeakScene(activeScene) },
                                onDelete = { onDeleteScene(activeScene) }
                            )
                        }
                    }
                    item {
                        ResearchSummaryCard(project = project)
                    }
                }
            }
        } else {
            // Compact Phone Single-Column Studio
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                item {
                    ProjectHeaderBar(project = project, aspectMode = aspectMode, sceneCount = state.scenes.size)
                }
                item {
                    PreviewMonitorCard(
                        project = project,
                        scene = activeScene,
                        aspectMode = aspectMode,
                        isPlaying = state.isPreviewPlaying,
                        isGeneratingImage = activeScene?.id in state.generatingImageSceneIds,
                        totalDurationSec = state.scenes.sumOf { it.durationSeconds },
                        onTogglePlay = onTogglePreviewPlay
                    )
                }
                item {
                    SceneTimelineStrip(
                        scenes = state.scenes,
                        selectedSceneId = activeScene?.id,
                        onSelectScene = onSelectScene,
                        onAddScene = onAddScene
                    )
                }
                if (activeScene != null) {
                    item(key = activeScene.id) {
                        SceneEditorCard(
                            scene = activeScene,
                            sceneIndex = state.scenes.indexOfFirst { it.id == activeScene.id }.coerceAtLeast(0),
                            canDelete = state.scenes.size > 1,
                            isSpeaking = state.isSpeaking,
                            isGeneratingImage = activeScene.id in state.generatingImageSceneIds,
                            imageError = state.sceneImageErrors[activeScene.id],
                            onUpdateScene = onUpdateScene,
                            onGenerateImage = { onGenerateSceneImage(activeScene) },
                            onPickPhoto = openPhotoPicker,
                            onToggleSpeak = { onToggleSpeakScene(activeScene) },
                            onDelete = { onDeleteScene(activeScene) }
                        )
                    }
                }
                item {
                    ResearchSummaryCard(project = project)
                }
                item {
                    ExportControlsCard(
                        project = project,
                        exportQuality = state.settings.exportQuality,
                        hasArabicVoice = state.hasArabicVoice,
                        onUpdateProject = onUpdateProject,
                        onUpdateExportQuality = onUpdateExportQuality,
                        onExportClick = onExportClick
                    )
                }
                item { Spacer(modifier = Modifier.height(14.dp)) }
            }
        }
    }
}

@Composable
private fun EmptyStudioPrompt(
    onGoHome: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 380.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.MovieCreation,
                contentDescription = null,
                tint = CinemaGold,
                modifier = Modifier.size(56.dp)
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "لا يوجد مشروع مفتوح حالياً",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "ابدأ بفكرة جديدة بالذكاء الاصطناعي من الرئيسية أو افتح مشروعاً من المكتبة.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onGoHome,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CinemaGold,
                    contentColor = ObsidianVoid
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("studio_go_home_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                Spacer(modifier = Modifier.width(6.dp))
                Text("إنشاء فيديو جديد")
            }
        }
    }
}

@Composable
private fun ProjectHeaderBar(
    project: ProjectEntity,
    aspectMode: AspectMode,
    sceneCount: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = project.title,
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StudioBadgePill(text = aspectMode.ratioLabel, accent = CinemaGold)
            StudioBadgePill(text = "$sceneCount مشاهد", accent = StudioTeal)
            StudioBadgePill(text = project.category, accent = SuccessMint)
        }
    }
}

@Composable
private fun PreviewMonitorCard(
    project: ProjectEntity,
    scene: SceneEntity?,
    aspectMode: AspectMode,
    isPlaying: Boolean,
    isGeneratingImage: Boolean,
    totalDurationSec: Int,
    onTogglePlay: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val widthConstraint = if (aspectMode == AspectMode.PORTRAIT_9_16) 240.dp else 520.dp
                KenBurnsScenePreview(
                    scene = scene,
                    aspectMode = aspectMode,
                    showWatermark = project.showWatermark,
                    showCaptions = project.showCaptions,
                    isPlaying = isPlaying,
                    isGeneratingImage = isGeneratingImage,
                    modifier = Modifier.widthIn(max = widthConstraint).fillMaxWidth()
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = onTogglePlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isPlaying) DirectorCrimson else CinemaGold,
                        contentColor = if (isPlaying) MaterialTheme.colorScheme.onSecondary else ObsidianVoid
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.testTag("toggle_preview_play_button")
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                        contentDescription = null
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isPlaying) "إيقاف المعاينة" else "تشغيل المعاينة بالصوت")
                }

                Text(
                    text = "المدة: ~${totalDurationSec} ثانية",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun SceneTimelineStrip(
    scenes: List<SceneEntity>,
    selectedSceneId: Long?,
    onSelectScene: (Long) -> Unit,
    onAddScene: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "شريط المشاهد (${scenes.size})",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            OutlinedButton(
                onClick = onAddScene,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag("add_scene_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("إضافة مشهد")
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            itemsIndexed(scenes, key = { _, item -> item.id }) { idx, scene ->
                val isSelected = scene.id == selectedSceneId
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isSelected) CinemaGold.copy(alpha = 0.16f) else SlateElevated,
                    border = BorderStroke(
                        width = if (isSelected) 2.dp else 1.dp,
                        color = if (isSelected) CinemaGold else MaterialTheme.colorScheme.outline
                    ),
                    modifier = Modifier
                        .width(126.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onSelectScene(scene.id) }
                        .testTag("scene_thumb_${idx + 1}")
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 10f)
                                .background(ObsidianVoid),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!scene.imagePath.isNullOrBlank() && File(scene.imagePath).exists()) {
                                AsyncImage(
                                    model = File(scene.imagePath),
                                    contentDescription = scene.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Text(
                                    text = "${idx + 1}",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = CinemaGold.copy(alpha = 0.6f)
                                )
                            }
                            Surface(
                                color = ObsidianVoid.copy(alpha = 0.78f),
                                shape = RoundedCornerShape(6.dp),
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(4.dp)
                            ) {
                                Text(
                                    text = "${scene.durationSeconds}ث",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CinemaGold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "${idx + 1}. ${scene.title}",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isSelected) CinemaGold else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SceneEditorCard(
    scene: SceneEntity,
    sceneIndex: Int,
    canDelete: Boolean,
    isSpeaking: Boolean,
    isGeneratingImage: Boolean,
    imageError: String?,
    onUpdateScene: (SceneEntity) -> Unit,
    onGenerateImage: () -> Unit,
    onPickPhoto: () -> Unit,
    onToggleSpeak: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "تعديل المشهد ${sceneIndex + 1}",
                    style = MaterialTheme.typography.titleLarge,
                    color = CinemaGold
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onToggleSpeak,
                        modifier = Modifier.testTag("speak_scene_button")
                    ) {
                        Icon(
                            imageVector = if (isSpeaking) Icons.Filled.Stop else Icons.Filled.VolumeUp,
                            contentDescription = "استماع للتعليق الصوتي",
                            tint = if (isSpeaking) DirectorCrimson else StudioTeal
                        )
                    }
                    if (canDelete) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_scene_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteOutline,
                                contentDescription = "حذف المشهد",
                                tint = DirectorCrimson
                            )
                        }
                    }
                }
            }

            // Image action buttons (AI generation + zero-permission Photo Picker)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onGenerateImage,
                    enabled = !isGeneratingImage,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaGold,
                        contentColor = ObsidianVoid
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("generate_scene_image_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isGeneratingImage) "جاري التوليد..." else "توليد صورة AI",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onPickPhoto,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, StudioTeal.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("pick_scene_photo_button")
                ) {
                    Icon(
                        Icons.Filled.AddPhotoAlternate,
                        contentDescription = null,
                        tint = StudioTeal,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("صورة من الجهاز", color = StudioTeal, maxLines = 1)
                }
            }

            if (!imageError.isNullOrBlank()) {
                Surface(
                    color = DirectorCrimson.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, DirectorCrimson.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = imageError,
                        style = MaterialTheme.typography.bodySmall,
                        color = DirectorCrimson,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Local text buffers prevent Room write lag & cursor jumps during fast Arabic typing on Lenovo Tab M8
            var localNarration by remember(scene.id) { mutableStateOf(scene.narration) }
            var localCaption by remember(scene.id) { mutableStateOf(scene.caption) }
            var localPrompt by remember(scene.id) { mutableStateOf(scene.imagePrompt) }

            // Text editors
            OutlinedTextField(
                value = localNarration,
                onValueChange = {
                    localNarration = it
                    onUpdateScene(scene.copy(narration = it, caption = localCaption, imagePrompt = localPrompt))
                },
                label = { Text("نص التعليق الصوتي (يقرأه التطبيق بالعربية)") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaGold,
                    focusedLabelColor = CinemaGold
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scene_narration_input")
            )

            OutlinedTextField(
                value = localCaption,
                onValueChange = {
                    localCaption = it
                    onUpdateScene(scene.copy(narration = localNarration, caption = it, imagePrompt = localPrompt))
                },
                label = { Text("الترجمة الظاهرة على الفيديو") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = CinemaGold,
                    focusedLabelColor = CinemaGold
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scene_caption_input")
            )

            OutlinedTextField(
                value = localPrompt,
                onValueChange = {
                    localPrompt = it
                    onUpdateScene(scene.copy(narration = localNarration, caption = localCaption, imagePrompt = it))
                },
                label = { Text("وصف الصورة لتوليد AI (بالإنجليزية لأفضل دقة)") },
                minLines = 2,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = StudioTeal,
                    focusedLabelColor = StudioTeal
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scene_prompt_input")
            )

            // Motion Style Chips
            Text(
                text = "حركة الكاميرا على الصورة:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                itemsIndexed(MotionStyle.entries) { _, motion ->
                    val selected = scene.motionStyle == motion.name
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateScene(scene.copy(motionStyle = motion.name)) },
                        label = { Text(motion.labelAr) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CinemaGold.copy(alpha = 0.2f),
                            selectedLabelColor = CinemaGold
                        )
                    )
                }
            }

            // Duration slider
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "مدة المشهد الدنيا",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${scene.durationSeconds} ثوانٍ",
                        style = MaterialTheme.typography.labelLarge,
                        color = CinemaGold,
                        fontWeight = FontWeight.Bold
                    )
                }
                Slider(
                    value = scene.durationSeconds.toFloat(),
                    onValueChange = { onUpdateScene(scene.copy(durationSeconds = it.toInt())) },
                    valueRange = 3f..12f,
                    steps = 8,
                    colors = SliderDefaults.colors(
                        thumbColor = CinemaGold,
                        activeTrackColor = CinemaGold
                    )
                )
            }
        }
    }
}

@Composable
private fun ResearchSummaryCard(project: ProjectEntity) {
    if (project.researchSummary.isBlank() && project.hashtags.isBlank()) return
    var expanded by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, StudioTeal.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { expanded = !expanded }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Filled.MenuBook, contentDescription = null, tint = StudioTeal)
                    Text(
                        text = "ملخص البحث والهاشتاقات",
                        style = MaterialTheme.typography.titleSmall,
                        color = StudioTeal
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = "عرض التفاصيل",
                    tint = StudioTeal
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier.padding(top = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (project.hook.isNotBlank()) {
                        Text(
                            text = "الخطاف: ${project.hook}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = CinemaGold
                        )
                    }
                    if (project.researchSummary.isNotBlank()) {
                        Text(
                            text = project.researchSummary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    if (project.hashtags.isNotBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = project.hashtags,
                                style = MaterialTheme.typography.bodySmall,
                                color = StudioTeal,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("hashtags", project.hashtags))
                                Toast.makeText(context, "تم نسخ الهاشتاقات", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(
                                    Icons.Filled.ContentCopy,
                                    contentDescription = "نسخ الهاشتاقات",
                                    tint = StudioTeal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ExportControlsCard(
    project: ProjectEntity,
    exportQuality: ExportQuality,
    hasArabicVoice: Boolean,
    onUpdateProject: ((ProjectEntity) -> ProjectEntity) -> Unit,
    onUpdateExportQuality: (ExportQuality) -> Unit,
    onExportClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.4f))
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = CinemaGold)
                Text(
                    text = "الصوت وإعدادات التصدير",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            if (!hasArabicVoice) {
                Surface(
                    color = CinemaGold.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "تنبيه: حمّل حزمة الصوت العربي من إعدادات Google TTS على جهازك للحصول على نطق عربي أوضح.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CinemaGold,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Quality Preset
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ExportQuality.entries.forEach { q ->
                    val selected = exportQuality == q
                    FilterChip(
                        selected = selected,
                        onClick = { onUpdateExportQuality(q) },
                        label = {
                            Text(q.labelAr, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = CinemaGold.copy(alpha = 0.22f),
                            selectedLabelColor = CinemaGold
                        ),
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Voice speed & pitch
            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("سرعة القراءة", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        String.format(java.util.Locale.US, "%.2fx", project.speechRate),
                        style = MaterialTheme.typography.labelMedium,
                        color = StudioTeal
                    )
                }
                Slider(
                    value = project.speechRate,
                    onValueChange = { r -> onUpdateProject { it.copy(speechRate = r) } },
                    valueRange = 0.7f..1.35f,
                    colors = SliderDefaults.colors(thumbColor = StudioTeal, activeTrackColor = StudioTeal)
                )
            }

            Column {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("نبرة الصوت (عمق الراوي)", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(
                        String.format(java.util.Locale.US, "%.2f", project.speechPitch),
                        style = MaterialTheme.typography.labelMedium,
                        color = CinemaGold
                    )
                }
                Slider(
                    value = project.speechPitch,
                    onValueChange = { p -> onUpdateProject { it.copy(speechPitch = p) } },
                    valueRange = 0.75f..1.25f,
                    colors = SliderDefaults.colors(thumbColor = CinemaGold, activeTrackColor = CinemaGold)
                )
            }

            // Toggles: Watermark & Captions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("شعار قناة \"خلف مشهد\" على الفيديو", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = project.showWatermark,
                    onCheckedChange = { checked -> onUpdateProject { it.copy(showWatermark = checked) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = CinemaGold)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("إظهار الترجمة العربية أسفل الفيديو", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = project.showCaptions,
                    onCheckedChange = { checked -> onUpdateProject { it.copy(showCaptions = checked) } },
                    colors = SwitchDefaults.colors(checkedThumbColor = ObsidianVoid, checkedTrackColor = CinemaGold)
                )
            }

            Button(
                onClick = onExportClick,
                colors = ButtonDefaults.buttonColors(
                    containerColor = CinemaGold,
                    contentColor = ObsidianVoid
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("export_mp4_button")
            ) {
                Icon(Icons.Filled.VideoFile, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "تصدير فيديو MP4 بالصوت",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
