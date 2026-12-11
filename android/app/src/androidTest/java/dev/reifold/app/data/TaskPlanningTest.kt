package dev.reifold.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.ReiFoldDatabase
import dev.reifold.app.data.local.RoomTransactor
import dev.reifold.app.data.repository.ActivityRecorder
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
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
 * Planning is two separate facts on one task: the day it is meant for, and the
 * deadline with its own day and optional time. A time is never allowed to exist
 * without the zone it was chosen in, and clearing a deadline clears its time.
 */
@RunWith(AndroidJUnit4::class)
class TaskPlanningTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-11T02:00:00Z"), ZoneOffset.UTC)
    private val today: LocalDate = LocalDate.of(2026, 12, 11)

    private lateinit var database: ReiFoldDatabase
    private lateinit var tasks: TaskRepository
    private lateinit var projectId: String
    private lateinit var statusId: String
    private lateinit var taskId: String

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
        tasks = TaskRepository(
            taskDao = database.taskDao(),
            projectDao = database.projectDao(),
            activity = activity,
            clock = clock,
        )
        val workspaceId = workspaces.ensurePersonalWorkspace().id
        projectId = projects.createProject(workspaceId, "Launch").id
        statusId = projects.observeStatuses(projectId).first().first().id
        taskId = tasks.createTask(projectId, statusId, "Write the brief").id
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun planningADatePutsTheTaskInTheDay() = runBlocking {
        tasks.setPlannedDate(taskId, today)

        assertEquals(listOf(taskId), tasks.observeForDay(today).first().map { it.task.id })
        assertEquals(today, database.taskDao().find(taskId)?.plannedDate)
    }

    @Test
    fun aTimedDeadlineKeepsItsZone() = runBlocking {
        tasks.setDueDate(taskId, today)
        tasks.setDueTime(taskId, LocalTime.of(9, 30), "Asia/Dhaka")

        val task = database.taskDao().find(taskId)
        assertEquals(LocalTime.of(9, 30), task?.dueTime)
        assertEquals("Asia/Dhaka", task?.timeZoneId)
    }

    @Test
    fun aTimeWithoutAZoneIsRefused() = runBlocking {
        val refused = runCatching {
            tasks.setDueTime(taskId, LocalTime.of(9, 30), null)
        }.isFailure

        assertTrue(refused)
        assertNull(database.taskDao().find(taskId)?.dueTime)
    }

    @Test
    fun clearingTheDeadlineClearsItsTime() = runBlocking {
        tasks.setDueDate(taskId, today)
        tasks.setDueTime(taskId, LocalTime.of(9, 30), "Asia/Dhaka")

        tasks.clearDueDate(taskId)

        val task = database.taskDao().find(taskId)
        assertNull(task?.dueDate)
        assertNull(task?.dueTime)
        assertNull(task?.timeZoneId)
    }

    @Test
    fun aStartDateStaysOnTheTaskAndIsNotADeadline() = runBlocking {
        tasks.setStartDate(taskId, today)

        assertEquals(today, database.taskDao().find(taskId)?.startDate)
        // A start date says when work may begin, so it never enters a day's list.
        assertTrue(tasks.observeForDay(today).first().isEmpty())

        tasks.setStartDate(taskId, null)
        assertNull(database.taskDao().find(taskId)?.startDate)
    }

    @Test
    fun planningTwiceWritesOneLineAndKeepsTheLastDay() = runBlocking {
        tasks.setPlannedDate(taskId, today)
        tasks.setPlannedDate(taskId, today.plusDays(1))
        tasks.setPlannedDate(taskId, today.plusDays(1))

        assertEquals(today.plusDays(1), database.taskDao().find(taskId)?.plannedDate)
        val planned = database.activityDao()
            .observeRecent(database.workspaceDao().personalWorkspace()!!.id)
            .first()
            .count { it.type == dev.reifold.app.core.model.ActivityEventType.UPDATED }
        assertEquals(2, planned)
    }
}
