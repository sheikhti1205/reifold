package dev.reifold.app.data.repository

import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.Priority
import dev.reifold.app.core.model.StatusCategory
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

    /** Tasks taken out of the project's list, newest archive first. */
    fun observeArchivedTasks(projectId: String): Flow<List<TaskEntity>> =
        taskDao.observeArchivedByProject(projectId)

    /** Tasks deleted from the project, newest deletion first, waiting to be restored or purged. */
    fun observeDeletedTasks(projectId: String): Flow<List<TaskEntity>> =
        taskDao.observeDeletedByProject(projectId)

    fun observeTask(taskId: String): Flow<TaskEntity?> = taskDao.observeTask(taskId)

    /** One read for the reminder receiver, which must not trust a stale copy. */
    suspend fun findTask(taskId: String): TaskEntity? = taskDao.find(taskId)

    fun observeOpenTasks(): Flow<List<TaskSummary>> = taskDao.observeOpenTasks()

    fun observeOverdue(today: LocalDate): Flow<List<TaskSummary>> = taskDao.observeOverdue(today)

    fun observeForDay(day: LocalDate): Flow<List<TaskSummary>> = taskDao.observeForDay(day)

    /** Due or planned after today, up to the last day of the window. */
    fun observeUpcoming(day: LocalDate, until: LocalDate): Flow<List<TaskSummary>> =
        taskDao.observeUpcoming(day, until)

    fun observeProjectCount(projectId: String): Flow<Int> = taskDao.observeProjectCount(projectId)

    suspend fun createTask(
        projectId: String,
        statusId: String,
        title: String,
        description: String? = null,
        priority: Priority = Priority.NONE,
        dueDate: LocalDate? = null,
        dueTime: LocalTime? = null,
        timeZoneId: String? = null,
    ): TaskEntity {
        val cleanTitle = validateTitle(title)
        val cleanDescription = description?.trim()?.takeIf { it.isNotEmpty() }
        require(cleanDescription == null || cleanDescription.length <= MAX_DESCRIPTION_LENGTH) {
            "A task description is limited to $MAX_DESCRIPTION_LENGTH characters"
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
            description = cleanDescription,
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
        require(status.category == StatusCategory.DONE) { "A task finishes in a done status" }
        // Moving a finished task between finished columns keeps the column it
        // came from open, so reopening cannot land in a column that finishes work.
        val cameFromOpen = projectDao.findStatus(task.statusId)
            ?.category != StatusCategory.DONE
        activity.record(
            type = ActivityEventType.COMPLETED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            val position = nextPosition(task.projectId)
            taskDao.completeInStatus(
                id = taskId,
                statusId = status.id,
                sortKey = position,
                at = clock.instant(),
                rememberPrevious = cameFromOpen,
            )
        }
    }

    /**
     * Reopening lands in the status the task came from while that status still
     * takes work. A remembered finished column is ignored, so a task never reopens
     * into a column that would immediately mark it done again.
     */
    suspend fun reopenTask(taskId: String, startStatusId: String) {
        val task = requireTask(taskId)
        val statuses = projectDao.statuses(task.projectId)
        require(statuses.any { it.id == startStatusId }) { "Unknown status" }
        val remembered = statuses
            .firstOrNull { it.id == task.previousStatusId }
            ?.takeIf { it.category != StatusCategory.DONE }
        val chosen = statuses
            .firstOrNull { it.id == startStatusId && it.category != StatusCategory.DONE }
        val target = remembered ?: chosen
            ?: statuses.firstOrNull { it.category != StatusCategory.DONE }
            ?: throw IllegalStateException("The project has no status for new work")
        activity.record(
            type = ActivityEventType.REOPENED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.reopenInStatus(taskId, target.id, clock.instant())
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

    /**
     * Deleting moves the task to the trash instead of dropping the row, so the
     * work can be recovered. The activity line is written now, because the trash
     * holds no history of its own.
     */
    suspend fun deleteTask(taskId: String) {
        val task = requireTask(taskId)
        if (task.deletedAt != null) return
        activity.record(
            type = ActivityEventType.DELETED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.moveToTrash(taskId, clock.instant())
        }
    }

    /** Returns a deleted task to wherever it was: the archive, or its open list. */
    suspend fun restoreDeletedTask(taskId: String) {
        val task = requireTask(taskId)
        if (task.deletedAt == null) return
        activity.record(
            type = ActivityEventType.RESTORED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.restoreFromTrash(taskId, clock.instant())
        }
    }

    /**
     * Removes a deleted task for good. It only runs on a task that is already in
     * the trash, so a stray call cannot skip the step that makes it reversible,
     * and it writes no second activity line: the deletion was recorded when the
     * task left the list.
     */
    suspend fun purgeTask(taskId: String) {
        val task = requireTask(taskId)
        require(task.deletedAt != null) { "Only a deleted task can be purged" }
        taskDao.delete(taskId)
    }

    suspend fun renameTask(taskId: String, title: String) {
        val cleanTitle = validateTitle(title)
        val task = requireTask(taskId)
        if (cleanTitle == task.title) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = cleanTitle,
        ) {
            taskDao.rename(taskId, cleanTitle, clock.instant())
        }
    }

    suspend fun setDescription(taskId: String, description: String?) {
        val clean = description?.trim()?.takeIf { it.isNotEmpty() }
        require(clean == null || clean.length <= MAX_DESCRIPTION_LENGTH) {
            "A task description is limited to $MAX_DESCRIPTION_LENGTH characters"
        }
        val task = requireTask(taskId)
        if (clean == task.description) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.setDescription(taskId, clean, clock.instant())
        }
    }

    suspend fun setPriority(taskId: String, priority: Priority) {
        val task = requireTask(taskId)
        if (priority == task.priority) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.setPriority(taskId, priority, clock.instant())
        }
    }

    suspend fun setDueDate(taskId: String, dueDate: LocalDate?) {
        val task = requireTask(taskId)
        if (dueDate == task.dueDate) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.setDueDate(taskId, dueDate, clock.instant())
        }
    }

    /**
     * The time and the zone are written together, because a time without a zone
     * means different moments in different places and the reminder has to know
     * which one the person chose.
     */
    suspend fun setDueTime(taskId: String, dueTime: LocalTime?, timeZoneId: String?) {
        require((dueTime == null) == (timeZoneId == null)) {
            "A timed deadline needs both a time and a time zone"
        }
        val task = requireTask(taskId)
        if (dueTime == task.dueTime && timeZoneId == task.timeZoneId) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.setDueTime(taskId, dueTime, timeZoneId, clock.instant())
        }
    }

    /** My Day is a planned date, stored on the one task record and read by Home. */
    suspend fun setPlannedDate(taskId: String, plannedDate: LocalDate?) {
        val task = requireTask(taskId)
        if (plannedDate == task.plannedDate) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.setPlannedDate(taskId, plannedDate, clock.instant())
        }
    }

    /**
     * A start date says when work may begin. Nothing reads it for a deadline or a
     * sort, so setting it never moves a task between Home's modules.
     */
    suspend fun setStartDate(taskId: String, startDate: LocalDate?) {
        val task = requireTask(taskId)
        if (startDate == task.startDate) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            taskDao.setStartDate(taskId, startDate, clock.instant())
        }
    }

    /** Clearing a deadline clears its time too, because a time cannot outlive its day. */
    suspend fun clearDueDate(taskId: String) {
        val task = requireTask(taskId)
        if (task.dueDate == null && task.dueTime == null) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            val now = clock.instant()
            taskDao.setDueDate(taskId, null, now)
            taskDao.setDueTime(taskId, null, null, now)
        }
    }

    /**
     * Moving a task into a done status completes it, and moving it out clears the
     * completion. Status and completion time therefore never disagree, whichever
     * control the user reached for.
     */
    suspend fun moveToStatus(taskId: String, statusId: String) {
        val task = requireTask(taskId)
        val status = requireStatus(task.projectId, statusId)
        if (status.category == StatusCategory.DONE) {
            completeTask(taskId, statusId)
        } else {
            activity.record(
                type = ActivityEventType.UPDATED,
                entityType = ActivityRecorder.ENTITY_TASK,
                entityId = task.id,
                workspaceId = task.workspaceId,
                subject = task.title,
            ) {
                val position = nextPosition(task.projectId)
                taskDao.moveToOpenStatus(taskId, status.id, position, clock.instant())
            }
        }
    }

    /**
     * A moved task takes the last position in the project, so a manual sort keeps
     * a stable order instead of leaving the row where its old neighbour was.
     */
    private suspend fun nextPosition(projectId: String): Double =
        taskDao.maxSortKey(projectId) + 1.0

    private fun validateTitle(title: String): String {
        val cleanTitle = title.trim().takeIf { it.isNotEmpty() }
            ?: throw IllegalArgumentException("A task needs a title")
        require(cleanTitle.length <= MAX_TITLE_LENGTH) {
            "A task title is limited to $MAX_TITLE_LENGTH characters"
        }
        return cleanTitle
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
        const val MAX_DESCRIPTION_LENGTH = 2000
    }
}
