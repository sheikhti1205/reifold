package dev.reifold.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.ReminderState
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.ReiFoldDatabase
import dev.reifold.app.data.local.RoomTransactor
import dev.reifold.app.data.local.entity.ReminderEntity
import dev.reifold.app.data.reminder.ReminderScheduler
import dev.reifold.app.data.repository.ActivityRecorder
import dev.reifold.app.data.repository.ActivityRepository
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.ReminderRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A reminder is one row per task, and the alarm is an arrangement made from that
 * row. These tests hold the repository to that: one reminder at a time, replaced
 * exactly, cancelled exactly, and put back after a restart.
 */
@RunWith(AndroidJUnit4::class)
class ReminderRepositoryTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-11T02:00:00Z"), ZoneOffset.UTC)

    private class RecordingScheduler : ReminderScheduler {
        val scheduled = mutableListOf<ReminderEntity>()
        val cancelled = mutableListOf<Int>()

        override fun schedule(reminder: ReminderEntity) {
            scheduled += reminder
        }

        override fun cancel(notificationId: Int) {
            cancelled += notificationId
        }
    }

    private lateinit var database: ReiFoldDatabase
    private lateinit var reminders: ReminderRepository
    private lateinit var scheduler: RecordingScheduler
    private lateinit var taskId: String
    private lateinit var workspaceId: String
    private lateinit var activityRepository: ActivityRepository

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            ReiFoldDatabase::class.java,
        ).build()
        val transactor = RoomTransactor(database)
        val activity = ActivityRecorder(
            activityDao = database.activityDao(),
            transactor = transactor,
            clock = clock,
        )
        val workspaces = WorkspaceRepository(
            workspaceDao = database.workspaceDao(),
            personalWorkspaceName = "Personal",
            clock = clock,
        )
        val projects = ProjectRepository(
            projectDao = database.projectDao(),
            taskDao = database.taskDao(),
            activity = activity,
            defaultStatuses = listOf(
                DefaultStatus("To do", StatusCategory.NOT_STARTED),
                DefaultStatus("Done", StatusCategory.DONE),
            ),
            transactor = RoomTransactor(database),
            clock = clock,
        )
        val tasks = TaskRepository(
            taskDao = database.taskDao(),
            projectDao = database.projectDao(),
            activity = activity,
            clock = clock,
        )
        scheduler = RecordingScheduler()
        reminders = ReminderRepository(database.reminderDao(), scheduler, activity, clock)

        workspaceId = workspaces.ensurePersonalWorkspace().id
        val projectId = projects.createProject(workspaceId, "Launch").id
        val statusId = projects.observeStatuses(projectId).first().first().id
        taskId = tasks.createTask(projectId, statusId, "Write the brief").id
        activityRepository = ActivityRepository(database.activityDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    private val later: Instant = Instant.parse("2026-12-11T09:30:00Z")

    @Test
    fun aReminderIsStoredAndHandedToTheSystem() = runBlocking {
        reminders.schedule(taskId, later, "Write the brief", workspaceId)

        val stored = reminders.observePending(taskId).first()
        assertEquals(later, stored?.triggerAt)
        assertEquals(ReminderState.PENDING, stored?.state)
        assertEquals(1, scheduler.scheduled.size)
        assertEquals(stored?.notificationId, scheduler.scheduled.single().notificationId)
    }

    @Test
    fun schedulingAgainReplacesTheOldReminderAndItsAlarm() = runBlocking {
        val first = reminders.schedule(taskId, later, "Write the brief", workspaceId)
        val second = reminders.schedule(taskId, later.plusSeconds(3_600), "Write the brief", workspaceId)

        assertNull(database.reminderDao().find(first.id))
        assertEquals(listOf(first.notificationId), scheduler.cancelled)
        assertEquals(1, database.reminderDao().forTask(taskId).size)
        assertEquals(second.triggerAt, reminders.observePending(taskId).first()?.triggerAt)
    }

    @Test
    fun aMomentInThePastIsRefusedRatherThanStored() = runBlocking {
        val refused = runCatching {
            reminders.schedule(taskId, Instant.parse("2026-12-10T09:00:00Z"), "Write the brief", workspaceId)
        }.isFailure

        assertTrue(refused)
        assertNull(reminders.observePending(taskId).first())
        assertTrue(scheduler.scheduled.isEmpty())
    }

    @Test
    fun cancellingTakesTheAlarmBack() = runBlocking {
        val reminder = reminders.schedule(taskId, later, "Write the brief", workspaceId)

        reminders.cancel(taskId, "Write the brief", workspaceId)

        assertNull(reminders.observePending(taskId).first())
        assertEquals(listOf(reminder.notificationId), scheduler.cancelled)
        assertTrue(database.reminderDao().forTask(taskId).isEmpty())
    }

    @Test
    fun aDeliveredReminderStopsCountingAsPending() = runBlocking {
        val reminder = reminders.schedule(taskId, later, "Write the brief", workspaceId)

        reminders.delivered(reminder.id)

        assertNull(reminders.observePending(taskId).first())
        assertEquals(ReminderState.DELIVERED, database.reminderDao().find(reminder.id)?.state)
    }

    @Test
    fun aReminderWritesWhatTheInboxShows() = runBlocking {
        reminders.schedule(taskId, later, "Write the brief", workspaceId)

        val set = activityRepository.observeRecent(workspaceId).first().first()
        assertEquals(ActivityEventType.REMINDER_SET, set.type)
        assertEquals("Write the brief", set.subject)

        reminders.cancel(taskId, "Write the brief", workspaceId)

        val cleared = activityRepository.observeRecent(workspaceId).first().first()
        assertEquals(ActivityEventType.REMINDER_CLEARED, cleared.type)
    }

    @Test
    fun pendingRemindersArePutBackAfterARestart() = runBlocking {
        reminders.schedule(taskId, later, "Write the brief", workspaceId)
        scheduler.scheduled.clear()

        reminders.reschedulePending()

        assertEquals(listOf(later), scheduler.scheduled.map { it.triggerAt })
    }
}
