package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Crop169
import androidx.compose.material.icons.filled.CropPortrait
import androidx.compose.material.icons.filled.MovieFilter
import androidx.compose.material.icons.filled.PlayCircleFilled
import androidx.compose.material.icons.filled.RemoveCircleOutline
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.KeyOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.AspectMode
import com.example.data.ChannelCategory
import com.example.data.ProjectSummaryRelation
import com.example.ui.GenerationStatus
import com.example.ui.StudioUiState
import com.example.ui.components.StudioBadgePill
import com.example.ui.theme.CinemaGold
import com.example.ui.theme.DirectorCrimson
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SlateElevated
import com.example.ui.theme.StudioTeal
import com.example.ui.theme.SuccessMint
import java.io.File

@Composable
fun HomeScreen(
    state: StudioUiState,
    onTopicChange: (String) -> Unit,
    onSelectCategory: (ChannelCategory) -> Unit,
    onApplySampleIdea: (ChannelCategory) -> Unit,
    onSelectAspectMode: (AspectMode) -> Unit,
    onChangeSceneCount: (Int) -> Unit,
    onGenerateClick: () -> Unit,
    onManualCreateClick: () -> Unit,
    onOpenProject: (Long) -> Unit,
    onGoLibrary: () -> Unit,
    modifier: Modifier = Modifier
) {
    val previewHeroPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_hero_studio_1798686610431)
    } else null

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 820.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Cinematic Hero Banner for خلف مشهد
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(198.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    AsyncImage(
                        model = R.drawable.img_hero_studio_1798686610431,
                        contentDescription = "استوديو قناة خلف مشهد",
                        placeholder = previewHeroPainter,
                        error = previewHeroPainter,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0f to ObsidianVoid.copy(alpha = 0.92f),
                                    0.55f to ObsidianVoid.copy(alpha = 0.62f),
                                    1f to ObsidianVoid.copy(alpha = 0.25f)
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StudioBadgePill(text = "بدون مفتاح API", accent = SuccessMint)
                            StudioBadgePill(text = "سريع على Tab M8", accent = StudioTeal)
                        }
                        Column {
                            Text(
                                text = "قناة خلف مشهد",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "استوديو الفيديو الذكي • ابحث عن الفكرة، اكتب المشاهد، ولّد الصور وأضف الصوت في فيديو MP4 جاهز للنشر.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFFE1E5F0),
                                maxLines = 2
                            )
                        }
                    }
                }
            }

            // AI Video Creation Card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = CinemaGold
                            )
                            Text(
                                text = "إنشاء فيديو جديد بالبحث والذكاء الاصطناعي",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        OutlinedTextField(
                            value = state.topicInput,
                            onValueChange = onTopicChange,
                            placeholder = {
                                Text("مثال: القصة الحقيقية خلف اختفاء مثلث برمودا...")
                            },
                            label = { Text("موضوع الفيديو") },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(16.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CinemaGold,
                                unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                                focusedLabelColor = CinemaGold,
                                cursorColor = CinemaGold
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("topic_input")
                        )

                        // Quick channel categories & ideas
                        Text(
                            text = "أفكار سريعة لقناة خلف مشهد:",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(ChannelCategory.entries) { cat ->
                                val selected = state.selectedCategory == cat
                                FilterChip(
                                    selected = selected,
                                    onClick = {
                                        onSelectCategory(cat)
                                        onApplySampleIdea(cat)
                                    },
                                    label = { Text(cat.labelAr) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = CinemaGold.copy(alpha = 0.2f),
                                        selectedLabelColor = CinemaGold
                                    ),
                                    modifier = Modifier.testTag("category_chip_${cat.name.lowercase()}")
                                )
                            }
                        }

                        // Aspect Ratio & Scene Count row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AspectMode.entries.forEach { mode ->
                                val selected = state.selectedAspectMode == mode
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (selected) CinemaGold.copy(alpha = 0.16f) else SlateElevated,
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) CinemaGold else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable { onSelectAspectMode(mode) }
                                        .testTag("aspect_${mode.name.lowercase()}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(
                                            imageVector = if (mode == AspectMode.PORTRAIT_9_16) {
                                                Icons.Filled.CropPortrait
                                            } else {
                                                Icons.Filled.Crop169
                                            },
                                            contentDescription = null,
                                            tint = if (selected) CinemaGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Column {
                                            Text(
                                                text = mode.labelAr,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) CinemaGold else MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = mode.ratioLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Scene count stepper (48dp touch targets)
                        Surface(
                            color = SlateElevated,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "عدد المشاهد في الفيديو",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onChangeSceneCount(state.desiredSceneCount - 1) },
                                        enabled = state.desiredSceneCount > 3
                                    ) {
                                        Icon(
                                            Icons.Filled.RemoveCircleOutline,
                                            contentDescription = "إنقاص المشاهد",
                                            tint = CinemaGold
                                        )
                                    }
                                    Text(
                                        text = "${state.desiredSceneCount}",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = CinemaGold,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                    IconButton(
                                        onClick = { onChangeSceneCount(state.desiredSceneCount + 1) },
                                        enabled = state.desiredSceneCount < 6
                                    ) {
                                        Icon(
                                            Icons.Filled.AddCircleOutline,
                                            contentDescription = "زيادة المشاهد",
                                            tint = CinemaGold
                                        )
                                    }
                                }
                            }
                        }

                        // Error display if AI plan failed
                        if (state.planGeneration is GenerationStatus.Error) {
                            Surface(
                                color = DirectorCrimson.copy(alpha = 0.14f),
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, DirectorCrimson.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.planGeneration.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = DirectorCrimson,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // Primary Generate Button
                        val isLoading = state.planGeneration is GenerationStatus.Loading
                        Button(
                            onClick = onGenerateClick,
                            enabled = !isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CinemaGold,
                                contentColor = ObsidianVoid
                            ),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                                .testTag("generate_plan_button")
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    color = ObsidianVoid,
                                    strokeWidth = 2.5.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = (state.planGeneration as GenerationStatus.Loading).label,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Icon(Icons.Filled.AutoAwesome, contentDescription = null)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "بحث وكتابة المشاهد بالذكاء الاصطناعي",
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }

                        // Secondary Photo-to-Video Button
                        OutlinedButton(
                            onClick = onManualCreateClick,
                            shape = RoundedCornerShape(16.dp),
                            border = BorderStroke(1.dp, StudioTeal.copy(alpha = 0.55f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("manual_photo_video_button")
                        ) {
                            Icon(
                                Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                tint = StudioTeal
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "إنشاء فيديو من صوري مباشرة مع الصوت",
                                style = MaterialTheme.typography.labelLarge,
                                color = StudioTeal
                            )
                        }
                    }
                }
            }

            // Highlight benefits strip (compact & reassuring for Lenovo Tab M8)
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HighlightMiniCard(
                        icon = Icons.Filled.KeyOff,
                        title = "بدون مفتاح",
                        subtitle = "جاهز للعمل فوراً",
                        accent = SuccessMint,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightMiniCard(
                        icon = Icons.Filled.Bolt,
                        title = "أداء خفيف",
                        subtitle = "مصمم لـ Tab M8",
                        accent = StudioTeal,
                        modifier = Modifier.weight(1f)
                    )
                    HighlightMiniCard(
                        icon = Icons.Filled.MovieFilter,
                        title = "تصدير MP4",
                        subtitle = "بالصوت والترجمة",
                        accent = CinemaGold,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Recent projects strip
            if (state.projects.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "آخر مشاريعك",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "عرض الكل",
                            style = MaterialTheme.typography.labelLarge,
                            color = CinemaGold,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onGoLibrary() }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                        )
                    }
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.projects.take(6), key = { it.id }) { proj ->
                            RecentProjectCard(
                                summary = proj,
                                onClick = { onOpenProject(proj.id) }
                            )
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(12.dp)) }
        }
    }
}

@Composable
private fun HighlightMiniCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RecentProjectCard(
    summary: ProjectSummaryRelation,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier
            .width(172.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 10f)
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
                        imageVector = Icons.Filled.PlayCircleFilled,
                        contentDescription = null,
                        tint = CinemaGold.copy(alpha = 0.7f),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }
            Column(modifier = Modifier.padding(10.dp)) {
                Text(
                    text = summary.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${summary.sceneCount} مشاهد • ${summary.category}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}
