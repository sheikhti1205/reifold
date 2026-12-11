package dev.reifold.app.data.repository

import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.ReminderState
import dev.reifold.app.data.local.dao.ReminderDao
import dev.reifold.app.data.local.entity.ReminderEntity
import dev.reifold.app.data.reminder.ReminderScheduler
import java.time.Clock
import java.time.Instant
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/**
 * One reminder per task, at a moment the person chose.
 *
 * The stored row is the truth and the alarm is an arrangement made from it, which
 * is why the app can put the arrangements back after a restart and why replacing a
 * reminder cancels the old one first. A reminder in the past is refused rather
 * than stored, because one that can never fire would sit there looking set.
 */
class ReminderRepository(
    private val reminderDao: ReminderDao,
    private val scheduler: ReminderScheduler,
    private val activity: ActivityRecorder,
    private val clock: Clock = Clock.systemUTC(),
) {

    /** The reminder still waiting for a task, if it has one. */
    fun observePending(taskId: String): Flow<ReminderEntity?> =
        reminderDao.observeForTask(taskId).map { reminders ->
            reminders.firstOrNull { it.state == ReminderState.PENDING }
        }

    suspend fun find(reminderId: String): ReminderEntity? = reminderDao.find(reminderId)

    suspend fun schedule(
        taskId: String,
        triggerAt: Instant,
        subject: String,
        workspaceId: String,
    ): ReminderEntity {
        require(triggerAt.isAfter(clock.instant())) { "A reminder must be in the future" }
        clear(taskId)
        val now = clock.instant()
        val reminder = ReminderEntity(
            id = UUID.randomUUID().toString(),
            taskId = taskId,
            triggerAt = triggerAt,
            state = ReminderState.PENDING,
            notificationId = notificationId(taskId, triggerAt),
            createdAt = now,
            updatedAt = now,
        )
        // The Inbox lists reminders beside the other changes, so the line is
        // written with the row and reads the task as it was when it was set.
        activity.record(
            type = ActivityEventType.REMINDER_SET,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = taskId,
            workspaceId = workspaceId,
            subject = subject,
        ) {
            reminderDao.upsert(reminder)
        }
        scheduler.schedule(reminder)
        return reminder
    }

    /**
     * Takes the reminder off the task and out of the system's hands. A task with
     * no reminder is left alone, so asking twice writes no line.
     */
    suspend fun cancel(taskId: String, subject: String, workspaceId: String) {
        if (reminderDao.forTask(taskId).isEmpty()) return
        activity.record(
            type = ActivityEventType.REMINDER_CLEARED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = taskId,
            workspaceId = workspaceId,
            subject = subject,
        ) {
            clear(taskId)
        }
    }

    /** Records that the alarm fired, so the row stops counting as pending. */
    suspend fun delivered(reminderId: String) {
        reminderDao.setState(reminderId, ReminderState.DELIVERED, clock.instant())
    }

    /**
     * Puts every pending reminder back into the system. Alarms do not survive a
     * restart or an app update, so the app re-arms them when it starts.
     */
    suspend fun reschedulePending() {
        reminderDao.pending().forEach(scheduler::schedule)
    }

    private suspend fun clear(taskId: String) {
        reminderDao.forTask(taskId).forEach { existing ->
            existing.notificationId?.let(scheduler::cancel)
        }
        reminderDao.deleteForTask(taskId)
    }

    /**
     * Derived from the task and the moment, so scheduling the same reminder twice
     * replaces one notification instead of adding a second.
     */
    private fun notificationId(taskId: String, triggerAt: Instant): Int =
        (taskId.hashCode() * 31 + triggerAt.toEpochMilli().hashCode()) and 0x7FFFFFFF
}
