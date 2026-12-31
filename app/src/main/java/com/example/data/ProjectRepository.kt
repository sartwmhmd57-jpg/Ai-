package com.example.data

import kotlinx.coroutines.flow.Flow

class ProjectRepository(private val dao: ProjectDao) {
    val projectSummaries: Flow<List<ProjectSummaryRelation>> = dao.observeProjectSummaries()

    fun observeProject(projectId: Long): Flow<ProjectEntity?> = dao.observeProject(projectId)

    fun observeScenes(projectId: Long): Flow<List<SceneEntity>> = dao.observeScenes(projectId)

    suspend fun getProjectById(projectId: Long): ProjectEntity? = dao.getProjectById(projectId)

    suspend fun getScenesByProjectId(projectId: Long): List<SceneEntity> =
        dao.getScenesByProjectId(projectId)

    suspend fun createProjectWithScenes(project: ProjectEntity, scenes: List<SceneEntity>): Long =
        dao.replaceProjectWithScenes(project, scenes)

    suspend fun updateProject(project: ProjectEntity) {
        dao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteProject(project: ProjectEntity) {
        dao.deleteProject(project)
    }

    suspend fun insertScene(scene: SceneEntity): Long = dao.insertScene(scene)

    suspend fun updateScene(scene: SceneEntity) {
        dao.updateScene(scene)
        dao.getProjectById(scene.projectId)?.let { project ->
            dao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
        }
    }

    suspend fun deleteSceneById(projectId: Long, sceneId: Long) {
        dao.deleteSceneById(sceneId)
        dao.getProjectById(projectId)?.let { project ->
            dao.updateProject(project.copy(updatedAt = System.currentTimeMillis()))
        }
    }
}
