package com.example.data

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "projects")
data class ProjectEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val topic: String,
    val category: String,
    val hook: String = "",
    val researchSummary: String = "",
    val hashtags: String = "#خلف_مشهد",
    val aspectMode: String = AspectMode.PORTRAIT_9_16.name,
    val showWatermark: Boolean = true,
    val showCaptions: Boolean = true,
    val speechRate: Float = 0.96f,
    val speechPitch: Float = 0.95f,
    val exportedVideoPath: String? = null,
    val exportedSizeBytes: Long = 0L,
    val exportedDurationSec: Int = 0,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "scenes",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("projectId")]
)
data class SceneEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val orderIndex: Int,
    val title: String,
    val narration: String,
    val caption: String,
    val imagePrompt: String,
    val imagePath: String? = null,
    val motionStyle: String = MotionStyle.ZOOM_IN.name,
    val durationSeconds: Int = 6
)
