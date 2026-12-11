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
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.TagRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A tag is a workspace fact a task can point at, not a string copied onto the
 * task. These tests hold that down: one row per tag however it is spelled, one
 * link per task, and a deleted tag leaves no link behind.
 */
@RunWith(AndroidJUnit4::class)
class TagRepositoryTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-11T02:00:00Z"), ZoneOffset.UTC)

    private lateinit var database: ReiFoldDatabase
    private lateinit var tags: TagRepository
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
        val tasks = TaskRepository(
            taskDao = database.taskDao(),
            projectDao = database.projectDao(),
            activity = activity,
            clock = clock,
        )
        tags = TagRepository(
            tagDao = database.tagDao(),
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
    fun namingATagCreatesItAndPutsItOnTheTask() = runBlocking {
        tags.attach(taskId, "Design")

        val stored = tags.observeTags(workspaceId).first()
        assertEquals(listOf("Design"), stored.map { it.name })
        assertEquals(stored.map { it.id }, tags.observeTaskTags(taskId).first().map { it.id })
    }

    @Test
    fun caseAndSurroundingSpaceDoNotMakeASecondTag() = runBlocking {
        tags.attach(taskId, "Design")
        tags.attach(taskId, "  design  ")

        assertEquals(1, tags.observeTags(workspaceId).first().size)
        assertEquals(1, tags.observeTaskTags(taskId).first().size)
        assertEquals(1, updates())
    }

    @Test
    fun attachingTheSameTagTwiceWritesOneLine() = runBlocking {
        tags.attach(taskId, "Design")
        tags.attach(taskId, "Design")

        assertEquals(1, updates())
        assertEquals(1, tags.observeTaskTags(taskId).first().size)
    }

    @Test
    fun detachingLeavesTheTagForTheNextTask() = runBlocking {
        tags.attach(taskId, "Design")
        val tag = tags.observeTags(workspaceId).first().single()

        tags.detach(taskId, tag.id)

        assertTrue(tags.observeTaskTags(taskId).first().isEmpty())
        assertEquals(listOf("Design"), tags.observeTags(workspaceId).first().map { it.name })
    }

    @Test
    fun deletingATagTakesItOffEveryTask() = runBlocking {
        tags.attach(taskId, "Design")
        val tag = tags.observeTags(workspaceId).first().single()

        tags.deleteTag(tag.id)

        assertTrue(tags.observeTags(workspaceId).first().isEmpty())
        assertTrue(tags.observeTaskTags(taskId).first().isEmpty())
    }

    @Test
    fun aBlankNameIsRefused() = runBlocking {
        val refused = runCatching { tags.attach(taskId, "   ") }.isFailure

        assertTrue(refused)
        assertTrue(tags.observeTags(workspaceId).first().isEmpty())
    }

    @Test
    fun aNameLongerThanTheLimitIsRefused() = runBlocking {
        val refused = runCatching { tags.attach(taskId, "a".repeat(33)) }.isFailure

        assertTrue(refused)
        assertTrue(tags.observeTags(workspaceId).first().isEmpty())
    }
}
