package com.example.ui.components

import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.MovieCreation
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.AspectMode
import com.example.data.MotionStyle
import com.example.data.SceneEntity
import com.example.media.MediaStorageHelper
import com.example.ui.ExportUiState
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.DirectorCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.SuccessMint
import java.io.File

@Composable
fun StudioBadgePill(
    text: String,
    accent: Color = CinemaGold,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = accent.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = accent,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun KenBurnsScenePreview(
    scene: SceneEntity?,
    aspectMode: AspectMode,
    showWatermark: Boolean,
    showCaptions: Boolean,
    isPlaying: Boolean,
    isGeneratingImage: Boolean,
    modifier: Modifier = Modifier
) {
    val ratio = if (aspectMode == AspectMode.PORTRAIT_9_16) 9f / 16f else 16f / 9f
    val infiniteTransition = rememberInfiniteTransition(label = "ken_burns")
    val animProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = ((scene?.durationSeconds ?: 6) * 1000).coerceIn(3000, 10000),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Reverse
        ),
        label = "kb_progress"
    )

    val motion = scene?.let { MotionStyle.fromKey(it.motionStyle) } ?: MotionStyle.ZOOM_IN
    val activeT = if (isPlaying) animProgress else 0f
    val scale = when (motion) {
        MotionStyle.ZOOM_IN -> 1.0f + 0.12f * activeT
        MotionStyle.ZOOM_OUT -> 1.12f - 0.12f * activeT
        MotionStyle.PAN_LEFT, MotionStyle.PAN_RIGHT -> if (isPlaying) 1.10f else 1.0f
    }
    val translateFactor = when (motion) {
        MotionStyle.PAN_LEFT -> (0.04f - 0.08f * activeT)
        MotionStyle.PAN_RIGHT -> (-0.04f + 0.08f * activeT)
        else -> 0f
    }

    Box(
        modifier = modifier
            .aspectRatio(ratio)
            .clip(RoundedCornerShape(18.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(SlateElevated, Color(0xFF211A14), ObsidianVoid)
                )
            )
            .border(
                width = 1.dp,
                color = if (isPlaying) CinemaGold.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline,
                shape = RoundedCornerShape(18.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        val imagePath = scene?.imagePath
        if (!imagePath.isNullOrBlank() && File(imagePath).exists()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(File(imagePath))
                    .crossfade(true)
                    .build(),
                contentDescription = scene.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = size.width * translateFactor
                    }
            )
        } else {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.MovieCreation,
                    contentDescription = null,
                    tint = CinemaGold.copy(alpha = 0.65f),
                    modifier = Modifier.size(40.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "أضف صورة من الجهاز أو ولّد صورة بالذكاء الاصطناعي",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Gradient readability scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.35f),
                        0.3f to Color.Transparent,
                        0.65f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.75f)
                    )
                )
        )

        // Shimmer / loading overlay during AI image generation
        if (isGeneratingImage) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianVoid.copy(alpha = 0.78f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(16.dp)
                ) {
                    CircularProgressIndicator(color = CinemaGold, strokeWidth = 3.dp)
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "جاري توليد المشهد بالذكاء الاصطناعي...",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "قد يستغرق ٣٠ - ٦٠ ثانية",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Watermark badge
        if (showWatermark) {
            Surface(
                color = ObsidianVoid.copy(alpha = 0.72f),
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.45f)),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(10.dp)
            ) {
                Text(
                    text = "قناة خلف مشهد",
                    style = MaterialTheme.typography.labelSmall,
                    color = CinemaGold,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        // Live indicator dot when playing
        if (isPlaying) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(10.dp)
                    .clip(RoundedCornerShape(50))
                    .background(ObsidianVoid.copy(alpha = 0.72f))
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(DirectorCrimson)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "معاينة",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }

        // Burned-in RTL Caption preview
        val caption = scene?.caption.orEmpty()
        if (showCaptions && caption.isNotBlank()) {
            Surface(
                color = ObsidianVoid.copy(alpha = 0.78f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, CinemaGold.copy(alpha = 0.5f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 14.dp, vertical = 14.dp)
            ) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }
        }
    }
}

@Composable
fun ExportStatusDialog(
    state: ExportUiState,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onPlayVideo: (String) -> Unit,
    onShareVideo: (String, String) -> Unit
) {
    if (state is ExportUiState.Idle) return

    Dialog(
        onDismissRequest = { if (state !is ExportUiState.Running) onDismiss() },
        properties = DialogProperties(dismissOnBackPress = state !is ExportUiState.Running)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (state) {
                    is ExportUiState.Running -> {
                        CircularProgressIndicator(
                            color = CinemaGold,
                            strokeWidth = 4.dp,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = "جاري تصدير الفيديو MP4",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.progress.stageLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StudioTeal,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        LinearProgressIndicator(
                            progress = { state.progress.progress.coerceIn(0f, 1f) },
                            color = CinemaGold,
                            trackColor = SlateElevated,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "${(state.progress.progress * 100).toInt()}%",
                            style = MaterialTheme.typography.labelLarge,
                            color = CinemaGold
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = onCancel,
                            modifier = Modifier.testTag("cancel_export_button")
                        ) {
                            Text("إلغاء التصدير")
                        }
                    }

                    is ExportUiState.Done -> {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "نجح التصدير",
                            tint = SuccessMint,
                            modifier = Modifier.size(52.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "الفيديو جاهز للنشر!",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        val galleryNote = if (state.gallerySaved) {
                            "تم الحفظ في المعرض (Movies/KhalfMashhad)"
                        } else {
                            "تم الحفظ داخل مكتبة التطبيق"
                        }
                        Text(
                            text = "$galleryNote\nالمدة: ${state.durationSec} ثانية • الحجم: ${MediaStorageHelper.formatFileSizeMb(state.sizeBytes)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = { onPlayVideo(state.videoPath) },
                                colors = ButtonDefaults.buttonColors(containerColor = CinemaGold),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("play_exported_button")
                            ) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("تشغيل")
                            }
                            Button(
                                onClick = { onShareVideo(state.videoPath, state.projectTitle) },
                                colors = ButtonDefaults.buttonColors(containerColor = StudioTeal),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("share_exported_button")
                            ) {
                                Icon(Icons.Filled.Share, contentDescription = null)
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("مشاركة")
                            }
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("إغلاق")
                        }
                    }

                    is ExportUiState.Error -> {
                        Icon(
                            imageVector = Icons.Filled.ErrorOutline,
                            contentDescription = "خطأ في التصدير",
                            tint = DirectorCrimson,
                            modifier = Modifier.size(48.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "تعذر تصدير الفيديو",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Button(onClick = onDismiss) {
                            Text("حسناً")
                        }
                    }

                    is ExportUiState.Idle -> Unit
                }
            }
        }
    }
}

@Composable
fun VideoPlayerDialog(
    videoPath: String,
    onDismiss: () -> Unit
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            color = ObsidianVoid,
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .fillMaxWidth(0.94f)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(20.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "معاينة الفيديو المصدّر",
                        style = MaterialTheme.typography.titleMedium,
                        color = CinemaGold,
                        modifier = Modifier.padding(start = 8.dp)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "إغلاق المشغل",
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
                AndroidView(
                    factory = { ctx ->
                        VideoView(ctx).apply {
                            val controller = MediaController(ctx)
                            controller.setAnchorView(this)
                            setMediaController(controller)
                            setVideoPath(videoPath)
                            setOnPreparedListener { mp ->
                                mp.isLooping = true
                                start()
                            }
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(360.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }
        }
    }
}
