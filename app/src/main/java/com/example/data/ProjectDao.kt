package com.example.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class ProjectSummaryRelation(
    val id: Long,
    val title: String,
    val topic: String,
    val category: String,
    val aspectMode: String,
    val exportedVideoPath: String?,
    val exportedSizeBytes: Long,
    val exportedDurationSec: Int,
    val updatedAt: Long,
    val sceneCount: Int,
    val coverImagePath: String?
)

@Dao
interface ProjectDao {
    @Query(
        """
        SELECT p.id, p.title, p.topic, p.category, p.aspectMode,
               p.exportedVideoPath, p.exportedSizeBytes, p.exportedDurationSec, p.updatedAt,
               (SELECT COUNT(*) FROM scenes s WHERE s.projectId = p.id) AS sceneCount,
               (SELECT s.imagePath FROM scenes s WHERE s.projectId = p.id AND s.imagePath IS NOT NULL ORDER BY s.orderIndex ASC LIMIT 1) AS coverImagePath
        FROM projects p
        ORDER BY p.updatedAt DESC
        """
    )
    fun observeProjectSummaries(): Flow<List<ProjectSummaryRelation>>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    fun observeProject(projectId: Long): Flow<ProjectEntity?>

    @Query("SELECT * FROM scenes WHERE projectId = :projectId ORDER BY orderIndex ASC")
    fun observeScenes(projectId: Long): Flow<List<SceneEntity>>

    @Query("SELECT * FROM projects WHERE id = :projectId")
    suspend fun getProjectById(projectId: Long): ProjectEntity?

    @Query("SELECT * FROM scenes WHERE projectId = :projectId ORDER BY orderIndex ASC")
    suspend fun getScenesByProjectId(projectId: Long): List<SceneEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProject(project: ProjectEntity): Long

    @Update
    suspend fun updateProject(project: ProjectEntity)

    @Delete
    suspend fun deleteProject(project: ProjectEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScene(scene: SceneEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertScenes(scenes: List<SceneEntity>)

    @Update
    suspend fun updateScene(scene: SceneEntity)

    @Query("DELETE FROM scenes WHERE id = :sceneId")
    suspend fun deleteSceneById(sceneId: Long)

    @Transaction
    suspend fun replaceProjectWithScenes(project: ProjectEntity, scenes: List<SceneEntity>): Long {
        val id = insertProject(project)
        val attached = scenes.mapIndexed { idx, s -> s.copy(projectId = id, orderIndex = idx) }
        insertScenes(attached)
        return id
    }
}
