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
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Deleting has to be the reversible step it says it is. A deleted task leaves
 * every list, keeps its row, comes back where it was, and only a second,
 * explicit action removes it for good.
 */
@RunWith(AndroidJUnit4::class)
class TaskTrashTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-11T02:00:00Z"), ZoneOffset.UTC)

    private lateinit var database: ReiFoldDatabase
    private lateinit var projects: ProjectRepository
    private lateinit var tasks: TaskRepository
    private var workspaceId: String = ""
    private var projectId: String = ""
    private var statusId: String = ""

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
        projects = ProjectRepository(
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
        workspaceId = workspaces.ensurePersonalWorkspace().id
        projectId = projects.createProject(workspaceId, "Launch").id
        statusId = projects.observeStatuses(projectId).first().first().id
    }

    @After
    fun tearDown() {
        database.close()
    }

    private suspend fun addTask(title: String): String = tasks.createTask(
        projectId = projectId,
        statusId = statusId,
        title = title,
    ).id

    @Test
    fun deletingMovesTheTaskOutOfEveryListAndIntoTheTrash() = runBlocking {
        val id = addTask("Write the brief")

        tasks.deleteTask(id)

        assertTrue(tasks.observeTasks(projectId).first().isEmpty())
        assertTrue(tasks.observeActiveTasks().first().isEmpty())
        assertTrue(tasks.observeOpenTasks().first().isEmpty())
        assertEquals(0, tasks.observeProjectCount(projectId).first())
        assertNotNull(database.taskDao().find(id)?.deletedAt)
        assertEquals(listOf(id), tasks.observeDeletedTasks(projectId).first().map { it.id })
    }

    @Test
    fun restoringPutsTheTaskBackInItsList() = runBlocking {
        val id = addTask("Write the brief")
        tasks.deleteTask(id)

        tasks.restoreDeletedTask(id)

        assertNull(database.taskDao().find(id)?.deletedAt)
        assertEquals(listOf(id), tasks.observeTasks(projectId).first().map { it.id })
        assertTrue(tasks.observeDeletedTasks(projectId).first().isEmpty())
    }

    @Test
    fun aDeletedArchivedTaskReturnsToTheArchive() = runBlocking {
        val id = addTask("Old idea")
        tasks.archiveTask(id)

        tasks.deleteTask(id)
        assertTrue(tasks.observeArchivedTasks(projectId).first().isEmpty())

        tasks.restoreDeletedTask(id)

        assertEquals(listOf(id), tasks.observeArchivedTasks(projectId).first().map { it.id })
        assertTrue(tasks.observeTasks(projectId).first().isEmpty())
    }

    @Test
    fun purgingRemovesTheRowForGood() = runBlocking {
        val id = addTask("Write the brief")
        tasks.deleteTask(id)

        tasks.purgeTask(id)

        assertNull(database.taskDao().find(id))
        assertTrue(tasks.observeDeletedTasks(projectId).first().isEmpty())
    }

    @Test
    fun purgingRefusesATaskThatIsNotDeleted() = runBlocking {
        val id = addTask("Write the brief")

        val refused = runCatching { tasks.purgeTask(id) }.isFailure

        assertTrue(refused)
        assertNotNull(database.taskDao().find(id))
    }

    @Test
    fun deletingTwiceWritesOneLineAndKeepsTheFirstDeletion() = runBlocking {
        val id = addTask("Write the brief")
        tasks.deleteTask(id)
        val first = database.taskDao().find(id)?.deletedAt

        tasks.deleteTask(id)

        assertEquals(first, database.taskDao().find(id)?.deletedAt)
        val deleted = database.activityDao()
            .observeRecent(workspaceId)
            .first()
            .count { it.type == dev.reifold.app.core.model.ActivityEventType.DELETED }
        assertEquals(1, deleted)
    }
}
