package dev.reifold.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.ReiFoldDatabase
import dev.reifold.app.data.local.RoomTransactor
import dev.reifold.app.data.repository.ActivityRecorder
import dev.reifold.app.data.repository.ChecklistRepository
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A step belongs to one task. These tests hold that down: it keeps the order it
 * was added in, ticking it changes only its own state, and purging the task takes
 * every step with it.
 */
@RunWith(AndroidJUnit4::class)
class ChecklistRepositoryTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-11T02:00:00Z"), ZoneOffset.UTC)

    private lateinit var database: ReiFoldDatabase
    private lateinit var checklist: ChecklistRepository
    private lateinit var tasks: TaskRepository
    private lateinit var taskId: String
    private lateinit var workspaceId: String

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
        checklist = ChecklistRepository(
            checklistDao = database.checklistDao(),
            taskDao = database.taskDao(),
            activity = activity,
            clock = clock,
        )
        workspaceId = workspaces.ensurePersonalWorkspace().id
        val projectId = projects.createProject(workspaceId, "Launch").id
        val statusId = projects.observeStatuses(projectId).first().first().id
        taskId = tasks.createTask(projectId, statusId, "Write the brief").id
    }

    @After
    fun tearDown() {
        database.close()
    }

    private fun updates(): Int = runBlocking {
        database.activityDao()
            .observeRecent(workspaceId)
            .first()
            .count { it.type == ActivityEventType.UPDATED }
    }

    @Test
    fun stepsKeepTheOrderTheyWereAddedIn() = runBlocking {
        checklist.add(taskId, " Draft the outline ")
        checklist.add(taskId, "Send it for review")

        assertEquals(
            listOf("Draft the outline", "Send it for review"),
            checklist.observe(taskId).first().map { it.title },
        )
    }

    @Test
    fun aBlankTitleIsRefused() = runBlocking {
        assertTrue(runCatching { checklist.add(taskId, "   ") }.isFailure)
        assertTrue(checklist.observe(taskId).first().isEmpty())
    }

    @Test
    fun aTitleLongerThanTheLimitIsRefused() = runBlocking {
        assertTrue(
            runCatching {
                checklist.add(taskId, "a".repeat(ChecklistRepository.TITLE_LIMIT + 1))
            }.isFailure,
        )
        assertTrue(checklist.observe(taskId).first().isEmpty())
    }

    @Test
    fun tickingAStepChangesOnlyThatStep() = runBlocking {
        checklist.add(taskId, "Draft the outline")
        checklist.add(taskId, "Send it for review")
        val steps = checklist.observe(taskId).first()

        checklist.setComplete(steps.first().id, true)

        val updated = checklist.observe(taskId).first()
        assertTrue(updated.first { it.id == steps.first().id }.isComplete)
        assertFalse(updated.first { it.id == steps.last().id }.isComplete)
    }

    @Test
    fun askingForTheStateAStepAlreadyHasWritesNothing() = runBlocking {
        checklist.add(taskId, "Draft the outline")
        val step = checklist.observe(taskId).first().single()
        checklist.setComplete(step.id, true)

        val before = updates()
        checklist.setComplete(step.id, true)

        assertEquals(before, updates())
    }

    @Test
    fun removingAStepTakesItOffTheTask() = runBlocking {
        checklist.add(taskId, "Draft the outline")
        checklist.add(taskId, "Send it for review")
        val first = checklist.observe(taskId).first().first()

        checklist.delete(first.id)

        assertEquals(
            listOf("Send it for review"),
            checklist.observe(taskId).first().map { it.title },
        )
    }

    @Test
    fun purgingTheTaskTakesItsStepsWithIt() = runBlocking {
        checklist.add(taskId, "Draft the outline")

        tasks.deleteTask(taskId)
        tasks.purgeTask(taskId)

        assertTrue(checklist.observe(taskId).first().isEmpty())
    }
}
