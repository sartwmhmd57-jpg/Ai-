package com.example

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.MovieCreation
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.configureAppCheck
import com.example.media.MediaStorageHelper
import com.example.ui.AppTab
import com.example.ui.StudioViewModel
import com.example.ui.components.ExportStatusDialog
import com.example.ui.components.VideoPlayerDialog
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.KhalfMashhadTheme
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateSurface

private data class NavItem(
    val tab: AppTab,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val NAV_ITEMS = listOf(
    NavItem(AppTab.HOME, "الرئيسية", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavItem(AppTab.STUDIO, "الاستوديو", Icons.Filled.MovieCreation, Icons.Outlined.MovieCreation),
    NavItem(AppTab.LIBRARY, "المكتبة", Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent BEFORE any UI, ViewModel, or AI call
        configureAppCheck(this, intent)

        // STEP 2: Enable Edge-to-Edge display
        enableEdgeToEdge()

        // STEP 3: Render Compose UI
        setContent {
            KhalfMashhadTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    KhalfMashhadApp()
                }
            }
        }
    }
}

@Composable
private fun KhalfMashhadApp(viewModel: StudioViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var playingVideoPath by remember { mutableStateOf<String?>(null) }

    // Return to Home on Back press from secondary tabs
    BackHandler(enabled = state.currentTab != AppTab.HOME) {
        viewModel.selectTab(AppTab.HOME)
    }

    LaunchedEffect(state.statusBanner) {
        val msg = state.statusBanner
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusBanner()
        }
    }

    val shareVideo: (String, String) -> Unit = { path, title ->
        val shareIntent = MediaStorageHelper.createShareVideoIntent(context, path, title)
        if (shareIntent != null) {
            context.startActivity(Intent.createChooser(shareIntent, "مشاركة فيديو خلف مشهد"))
        } else {
            Toast.makeText(context, "تعذر العثور على ملف الفيديو للمشاركة.", Toast.LENGTH_SHORT).show()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        if (useRail) {
            // Adaptive Tablet / Lenovo Tab M8 landscape layout with NavigationRail
            Scaffold(
                containerColor = ObsidianVoid,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail(
                        containerColor = SlateSurface,
                        modifier = Modifier.fillMaxHeight(),
                        header = {
                            Spacer(modifier = Modifier.size(6.dp))
                            Text(
                                text = "قناة\nخلف مشهد",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = CinemaGold,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    ) {
                        Spacer(modifier = Modifier.weight(1f))
                        NAV_ITEMS.forEach { item ->
                            val selected = state.currentTab == item.tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ObsidianVoid,
                                    selectedTextColor = CinemaGold,
                                    indicatorColor = CinemaGold,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }

                    AppContentHost(
                        state = state,
                        viewModel = viewModel,
                        onPlayVideo = { playingVideoPath = it },
                        onShareVideo = shareVideo,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            // Compact Phone layout with Bottom NavigationBar
            Scaffold(
                containerColor = ObsidianVoid,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    NavigationBar(containerColor = SlateSurface) {
                        NAV_ITEMS.forEach { item ->
                            val selected = state.currentTab == item.tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectTab(item.tab) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.label
                                    )
                                },
                                label = { Text(item.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ObsidianVoid,
                                    selectedTextColor = CinemaGold,
                                    indicatorColor = CinemaGold,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            )
                        }
                    }
                }
            ) { innerPadding ->
                AppContentHost(
                    state = state,
                    viewModel = viewModel,
                    onPlayVideo = { playingVideoPath = it },
                    onShareVideo = shareVideo,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                )
            }
        }
    }

    ExportStatusDialog(
        state = state.exportState,
        onCancel = { viewModel.cancelExport() },
        onDismiss = { viewModel.clearExportState() },
        onPlayVideo = { path -> playingVideoPath = path },
        onShareVideo = shareVideo
    )

    playingVideoPath?.let { path ->
        VideoPlayerDialog(
            videoPath = path,
            onDismiss = { playingVideoPath = null }
        )
    }
}

@Composable
private fun AppContentHost(
    state: com.example.ui.StudioUiState,
    viewModel: StudioViewModel,
    onPlayVideo: (String) -> Unit,
    onShareVideo: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (state.currentTab) {
        AppTab.HOME -> HomeScreen(
            state = state,
            onTopicChange = viewModel::onTopicChange,
            onSelectCategory = viewModel::selectCategory,
            onApplySampleIdea = viewModel::applySampleIdea,
            onSelectAspectMode = viewModel::selectAspectMode,
            onChangeSceneCount = viewModel::setDesiredSceneCount,
            onGenerateClick = viewModel::generateProjectFromTopic,
            onManualCreateClick = viewModel::createManualPhotoProject,
            onOpenProject = viewModel::openProject,
            onGoLibrary = { viewModel.selectTab(AppTab.LIBRARY) },
            modifier = modifier
        )

        AppTab.STUDIO -> StudioScreen(
            state = state,
            onSelectScene = viewModel::selectScene,
            onUpdateScene = viewModel::updateScene,
            onAddScene = viewModel::addBlankScene,
            onDeleteScene = viewModel::deleteScene,
            onGenerateSceneImage = viewModel::generateSceneImage,
            onAttachPickedPhoto = viewModel::attachPickedPhoto,
            onToggleSpeakScene = viewModel::toggleSpeakScene,
            onTogglePreviewPlay = viewModel::toggleSlideshowPreview,
            onUpdateProject = viewModel::updateActiveProject,
            onUpdateExportQuality = viewModel::updateExportQuality,
            onExportClick = viewModel::exportCurrentVideo,
            onGoHome = { viewModel.selectTab(AppTab.HOME) },
            modifier = modifier
        )

        AppTab.LIBRARY -> LibraryScreen(
            projects = state.projects,
            onOpenProject = viewModel::openProject,
            onDeleteProject = viewModel::deleteProject,
            onPlayExportedVideo = onPlayVideo,
            onShareExportedVideo = onShareVideo,
            onCreateNewClick = { viewModel.selectTab(AppTab.HOME) },
            modifier = modifier
        )
    }
}
