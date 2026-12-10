package dev.reifold.app.data.repository

import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.dao.ProjectDao
import dev.reifold.app.data.local.dao.TaskDao
import dev.reifold.app.data.local.entity.ProjectEntity
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.model.ProjectSummary
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/**
 * Projects own their statuses. Archiving keeps every task and can be undone; only
 * an explicit delete removes a project with its tasks and statuses.
 */
class ProjectRepository(
    private val projectDao: ProjectDao,
    private val taskDao: TaskDao,
    private val activity: ActivityRecorder,
    private val defaultStatuses: List<DefaultStatus>,
    private val clock: Clock = Clock.systemUTC(),
) {

    fun observeActiveProjects(): Flow<List<ProjectEntity>> = projectDao.observeActive()

    fun observeArchivedProjects(): Flow<List<ProjectEntity>> = projectDao.observeArchived()

    fun observeActiveSummaries(): Flow<List<ProjectSummary>> = projectDao.observeActiveSummaries()

    fun observeArchivedSummaries(): Flow<List<ProjectSummary>> = projectDao.observeArchivedSummaries()

    fun observeProject(projectId: String): Flow<ProjectEntity?> = projectDao.observeProject(projectId)

    fun observeStatuses(projectId: String): Flow<List<ProjectStatusEntity>> =
        projectDao.observeStatuses(projectId)

    /** The status a quick capture lands in, before any task exists to choose one. */
    suspend fun firstStatus(projectId: String): ProjectStatusEntity? =
        projectDao.firstStatus(projectId)

    suspend fun createProject(workspaceId: String, name: String): ProjectEntity {
        val cleanName = validateName(name)
        val now = clock.instant()
        val projectId = UUID.randomUUID().toString()
        val project = ProjectEntity(
            id = projectId,
            workspaceId = workspaceId,
            name = cleanName,
            sortKey = projectDao.maxSortKey() + 1.0,
            createdAt = now,
            updatedAt = now,
        )
        val statuses = defaultStatuses.mapIndexed { index, status ->
            ProjectStatusEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                name = status.name,
                category = status.category,
                sortOrder = index,
            )
        }
        activity.record(
            type = ActivityEventType.CREATED,
            entityType = ActivityRecorder.ENTITY_PROJECT,
            entityId = projectId,
            workspaceId = workspaceId,
            subject = cleanName,
        ) {
            projectDao.create(project, statuses)
        }
        return project
    }

    suspend fun renameProject(project: ProjectEntity, name: String) {
        val cleanName = validateName(name)
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_PROJECT,
            entityId = project.id,
            workspaceId = project.workspaceId,
            subject = cleanName,
        ) {
            projectDao.upsert(project.copy(name = cleanName, updatedAt = clock.instant()))
        }
    }

    suspend fun archiveProject(projectId: String) {
        val project = requireProject(projectId)
        activity.record(
            type = ActivityEventType.ARCHIVED,
            entityType = ActivityRecorder.ENTITY_PROJECT,
            entityId = project.id,
            workspaceId = project.workspaceId,
            subject = project.name,
        ) {
            projectDao.archive(projectId, clock.instant())
        }
    }

    suspend fun restoreProject(projectId: String) {
        val project = requireProject(projectId)
        activity.record(
            type = ActivityEventType.RESTORED,
            entityType = ActivityRecorder.ENTITY_PROJECT,
            entityId = project.id,
            workspaceId = project.workspaceId,
            subject = project.name,
        ) {
            projectDao.restore(projectId, clock.instant())
        }
    }

    suspend fun deleteProject(projectId: String) {
        val project = requireProject(projectId)
        activity.record(
            type = ActivityEventType.DELETED,
            entityType = ActivityRecorder.ENTITY_PROJECT,
            entityId = project.id,
            workspaceId = project.workspaceId,
            subject = project.name,
        ) {
            projectDao.delete(projectId)
        }
    }

    /**
     * A status that still holds tasks is refused. Moving those tasks is the user's
     * decision, never a silent cascade.
     */
    suspend fun deleteStatus(statusId: String) {
        if (taskDao.countForStatus(statusId) > 0) {
            throw IllegalStateException("Move the tasks in this status before deleting it")
        }
        projectDao.deleteStatus(statusId)
    }

    suspend fun addStatus(projectId: String, name: String, category: StatusCategory) {
        projectDao.upsertStatus(
            ProjectStatusEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                name = validateName(name),
                category = category,
                sortOrder = projectDao.maxStatusOrder(projectId) + 1,
            ),
        )
    }

    private suspend fun requireProject(projectId: String): ProjectEntity =
        projectDao.find(projectId) ?: throw IllegalArgumentException("Unknown project")

    private fun validateName(name: String): String {
        val cleanName = name.trim().takeIf { it.isNotEmpty() }
            ?: throw IllegalArgumentException("A name is required")
        require(cleanName.length <= MAX_NAME_LENGTH) {
            "A name is limited to $MAX_NAME_LENGTH characters"
        }
        return cleanName
    }

    companion object {
        const val MAX_NAME_LENGTH = 120
    }
}
