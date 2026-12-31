package com.example.ui.screens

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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AspectMode
import com.example.data.ProjectSummaryRelation
import com.example.media.MediaStorageHelper
import com.example.ui.components.StudioBadgePill
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.DirectorCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.SuccessMint
import java.io.File

@Composable
fun LibraryScreen(
    projects: List<ProjectSummaryRelation>,
    onOpenProject: (Long) -> Unit,
    onDeleteProject: (Long) -> Unit,
    onPlayExportedVideo: (String) -> Unit,
    onShareExportedVideo: (String, String) -> Unit,
    onCreateNewClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var pendingDelete by remember { mutableStateOf<ProjectSummaryRelation?>(null) }

    if (pendingDelete != null) {
        val target = pendingDelete!!
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            containerColor = MaterialTheme.colorScheme.surface,
            title = { Text("حذف المشروع؟") },
            text = { Text("سيتم حذف \"${target.title}\" ومشاهده من هذا الجهاز نهائياً.") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProject(target.id)
                        pendingDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DirectorCrimson)
                ) {
                    Text("حذف")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) {
                    Text("إلغاء")
                }
            }
        )
    }

    if (projects.isEmpty()) {
        val previewEmpty = if (LocalInspectionMode.current) {
            painterResource(R.drawable.img_empty_reels_1798686613128)
        } else null

        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.widthIn(max = 400.dp)
            ) {
                AsyncImage(
                    model = R.drawable.img_empty_reels_1798686613128,
                    contentDescription = "مكتبة خلف مشهد فارغة",
                    placeholder = previewEmpty,
                    error = previewEmpty,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(4f / 3f)
                        .clip(RoundedCornerShape(22.dp))
                )
                Spacer(modifier = Modifier.height(18.dp))
                Text(
                    text = "مكتبتك جاهزة لأول إنتاج",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "أنشئ فكرة جديدة بالذكاء الاصطناعي أو حوّل صورك إلى فيديو احترافي مع تعليق صوتي.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(18.dp))
                Button(
                    onClick = onCreateNewClick,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CinemaGold,
                        contentColor = ObsidianVoid
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("library_create_button")
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("إنشاء أول فيديو لقناة خلف مشهد")
                }
            }
        }
        return
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val columns = if (maxWidth >= 600.dp) 2 else 1

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "مكتبة مشاريع خلف مشهد",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                StudioBadgePill(text = "${projects.size} مشاريع", accent = CinemaGold)
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(projects, key = { it.id }) { item ->
                    LibraryProjectCard(
                        summary = item,
                        onOpen = { onOpenProject(item.id) },
                        onPlay = {
                            item.exportedVideoPath?.let { path -> onPlayExportedVideo(path) }
                        },
                        onShare = {
                            item.exportedVideoPath?.let { path ->
                                onShareExportedVideo(path, item.title)
                            }
                        },
                        onDelete = { pendingDelete = item }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibraryProjectCard(
    summary: ProjectSummaryRelation,
    onOpen: () -> Unit,
    onPlay: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val exportedExists = !summary.exportedVideoPath.isNullOrBlank() &&
        File(summary.exportedVideoPath).exists()
    val aspectLabel = AspectMode.entries.firstOrNull { it.name == summary.aspectMode }?.ratioLabel
        ?: "9:16"

    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .testTag("library_card_${summary.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(SlateElevated),
                contentAlignment = Alignment.Center
            ) {
                val cover = summary.coverImagePath
                if (!cover.isNullOrBlank() && File(cover).exists()) {
                    AsyncImage(
                        model = File(cover),
                        contentDescription = summary.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = CinemaGold.copy(alpha = 0.5f),
                        modifier = Modifier.size(38.dp)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                ) {
                    StudioBadgePill(text = aspectLabel, accent = CinemaGold)
                    if (exportedExists) {
                        StudioBadgePill(text = "MP4 جاهز", accent = SuccessMint)
                    }
                }
            }

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = summary.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val meta = buildString {
                    append("${summary.sceneCount} مشاهد • ${summary.category}")
                    if (exportedExists) {
                        append(" • ${summary.exportedDurationSec}ث • ${MediaStorageHelper.formatFileSizeMb(summary.exportedSizeBytes)}")
                    }
                }
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        IconButton(onClick = onOpen) {
                            Icon(Icons.Filled.Edit, contentDescription = "تعديل المشروع", tint = CinemaGold)
                        }
                        if (exportedExists) {
                            IconButton(onClick = onPlay) {
                                Icon(Icons.Filled.PlayArrow, contentDescription = "تشغيل الفيديو", tint = SuccessMint)
                            }
                            IconButton(onClick = onShare) {
                                Icon(Icons.Filled.Share, contentDescription = "مشاركة الفيديو", tint = StudioTeal)
                            }
                        }
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.DeleteOutline, contentDescription = "حذف المشروع", tint = DirectorCrimson)
                    }
                }
            }
        }
    }
}
