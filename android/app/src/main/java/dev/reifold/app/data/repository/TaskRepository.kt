package dev.reifold.app.data.repository

import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.local.dao.ProjectDao
import dev.reifold.app.data.local.dao.TaskDao
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.model.TaskSummary
import java.time.Clock
import java.time.LocalDate
import java.time.LocalTime
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/**
 * Every view reads tasks through this repository, so a change made in one place is
 * visible in the others from the same database stream.
 */
class TaskRepository(
    private val taskDao: TaskDao,
    private val projectDao: ProjectDao,
    private val activity: ActivityRecorder,
    private val clock: Clock = Clock.systemUTC(),
) {

    fun observeActiveTasks(): Flow<List<TaskEntity>> = taskDao.observeActive()

    fun observeTasks(projectId: String): Flow<List<TaskEntity>> = taskDao.observeByProject(projectId)

    fun observeTask(taskId: String): Flow<TaskEntity?> = taskDao.observeTask(taskId)

    fun observeOpenTasks(): Flow<List<TaskSummary>> = taskDao.observeOpenTasks()

    fun observeOverdue(today: LocalDate): Flow<List<TaskSummary>> = taskDao.observeOverdue(today)

    fun observeForDay(day: LocalDate): Flow<List<TaskSummary>> = taskDao.observeForDay(day)

    fun observeProjectCount(projectId: String): Flow<Int> = taskDao.observeProjectCount(projectId)

    suspend fun createTask(
        projectId: String,
        statusId: String,
        title: String,
        priority: Priority = Priority.NONE,
        dueDate: LocalDate? = null,
        dueTime: LocalTime? = null,
        timeZoneId: String? = null,
    ): TaskEntity {
        val cleanTitle = title.trim().takeIf { it.isNotEmpty() }
            ?: throw IllegalArgumentException("A task needs a title")
        require(cleanTitle.length <= MAX_TITLE_LENGTH) {
            "A task title is limited to $MAX_TITLE_LENGTH characters"
        }
        require((dueTime == null) == (timeZoneId == null)) {
            "A timed deadline needs both a time and a time zone"
        }

        val project = projectDao.find(projectId)
            ?: throw IllegalArgumentException("Unknown project")
        val status = projectDao.findStatus(statusId)
            ?: throw IllegalArgumentException("Unknown status")
        require(status.projectId == projectId) {
            "A task status must belong to the task's project"
        }

        val now = clock.instant()
        val task = TaskEntity(
            id = UUID.randomUUID().toString(),
            workspaceId = project.workspaceId,
            projectId = projectId,
            statusId = statusId,
            title = cleanTitle,
            priority = priority,
            dueDate = dueDate,
            dueTime = dueTime,
            timeZoneId = timeZoneId,
            sortKey = taskDao.maxSortKey(projectId) + 1.0,
            createdAt = now,
            updatedAt = now,
        )
        return activity.record(
            type = ActivityEventType.CREATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = project.workspaceId,
            subject = task.title,
        ) {
            taskDao.upsert(task)
            task
        }
    }

    /**
     * Completing a task also moves it to the project's done status, so a board or
     * list cannot show a finished task still sitting in an active status.
     */
    suspend fun completeTask(taskId: String, doneStatusId: String) {
        val task = requireTask(taskId)
        val status = requireStatus(task.projectId, doneStatusId)
        activity.record(
            type = ActivityEventType.COMPLETED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.completeInStatus(taskId, status.id, clock.instant())
        }
    }

    suspend fun reopenTask(taskId: String, startStatusId: String) {
        val task = requireTask(taskId)
        val status = requireStatus(task.projectId, startStatusId)
        activity.record(
            type = ActivityEventType.REOPENED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.reopenInStatus(taskId, status.id, clock.instant())
        }
    }

    suspend fun archiveTask(taskId: String) {
        val task = requireTask(taskId)
        activity.record(
            type = ActivityEventType.ARCHIVED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.archive(taskId, clock.instant())
        }
    }

    suspend fun restoreTask(taskId: String) {
        val task = requireTask(taskId)
        activity.record(
            type = ActivityEventType.RESTORED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.restore(taskId, clock.instant())
        }
    }

    suspend fun deleteTask(taskId: String) {
        val task = requireTask(taskId)
        activity.record(
            type = ActivityEventType.DELETED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.delete(taskId)
        }
    }

    private suspend fun requireTask(taskId: String): TaskEntity =
        taskDao.find(taskId) ?: throw IllegalArgumentException("Unknown task")

    private suspend fun requireStatus(projectId: String, statusId: String): ProjectStatusEntity {
        val status = projectDao.findStatus(statusId)
            ?: throw IllegalArgumentException("Unknown status")
        require(status.projectId == projectId) {
            "A task status must belong to the task's project"
        }
        return status
    }

    companion object {
        const val MAX_TITLE_LENGTH = 200
    }
}
