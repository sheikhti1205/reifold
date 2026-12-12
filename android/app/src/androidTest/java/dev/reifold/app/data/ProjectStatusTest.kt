package dev.reifold.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.ProjectColour
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.ReiFoldDatabase
import dev.reifold.app.data.local.RoomTransactor
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.model.StatusPosition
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A project shapes the columns its work moves through. Each status keeps its place,
 * its label and its category, and only a status with no tasks can be removed.
 */
@RunWith(AndroidJUnit4::class)
class ProjectStatusTest {

    private lateinit var database: ReiFoldDatabase
    private lateinit var projectRepository: ProjectRepository
    private lateinit var workspaceId: String

    private val clock = Clock.fixed(Instant.parse("2026-12-11T02:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            ReiFoldDatabase::class.java,
        ).build()

        val workspaceRepository = WorkspaceRepository(
            workspaceDao = database.workspaceDao(),
            personalWorkspaceName = "Personal",
            clock = clock,
        )
        projectRepository = ProjectRepository(
            projectDao = database.projectDao(),
            taskDao = database.taskDao(),
            activity = ActivityRecorder(
                activityDao = database.activityDao(),
                transactor = RoomTransactor(database),
                clock = clock,
            ),
            defaultStatuses = listOf(
                DefaultStatus("Backlog", StatusCategory.NOT_STARTED),
                DefaultStatus("Doing", StatusCategory.ACTIVE),
                DefaultStatus("Done", StatusCategory.DONE),
            ),
            transactor = RoomTransactor(database),
            clock = clock,
        )
        workspaceId = workspaceRepository.ensurePersonalWorkspace().id
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun aStatusKeepsItsCategoryWhenItIsRenamed() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val done = projectRepository.observeStatuses(project.id).first()
            .last { it.category == StatusCategory.DONE }

        projectRepository.updateStatus(done.id, "  Shipped  ", ProjectColour.MOSS)

        val stored = projectRepository.observeStatuses(project.id).first()
            .single { it.id == done.id }
        assertEquals("Shipped", stored.name)
        assertEquals("MOSS", stored.colour)
        assertEquals(StatusCategory.DONE, stored.category)
    }

    @Test
    fun movingAStatusRewritesTheOrderWithoutGaps() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val doing = projectRepository.observeStatuses(project.id).first()
            .single { it.name == "Doing" }

        projectRepository.moveStatus(doing.id, up = true)

        val statuses = projectRepository.observeStatuses(project.id).first()
        assertEquals(listOf("Doing", "Backlog", "Done"), statuses.map { it.name })
        assertEquals(listOf(0, 1, 2), statuses.map { it.sortOrder })
    }

    @Test
    fun aStatusHoldingTasksIsRefusedAndTheLastOneCannotGo() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val backlog = projectRepository.observeStatuses(project.id).first().first()
        database.taskDao().upsert(
            TaskEntity(
                id = "task-1",
                workspaceId = workspaceId,
                projectId = project.id,
                statusId = backlog.id,
                title = "Write the brief",
                sortKey = 1.0,
                createdAt = clock.instant(),
                updatedAt = clock.instant(),
            ),
        )

        assertThrows(IllegalStateException::class.java) {
            runBlocking { projectRepository.deleteStatus(backlog.id) }
        }

        val empty = projectRepository.observeStatuses(project.id).first()
            .single { it.name == "Doing" }
        projectRepository.deleteStatus(empty.id)
        assertEquals(2, projectRepository.observeStatuses(project.id).first().size)
    }

    @Test
    fun theLastStatusThatTakesWorkCannotBeDeleted() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val backlog = statuses.single { it.name == "Backlog" }

        projectRepository.deleteStatus(statuses.single { it.name == "Doing" }.id)

        assertThrows(IllegalStateException::class.java) {
            runBlocking { projectRepository.deleteStatus(backlog.id) }
        }
        assertEquals(2, projectRepository.observeStatuses(project.id).first().size)
    }

    @Test
    fun theOnlyFinishedStatusCannotBeDeleted() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val done = statuses.single { it.category == StatusCategory.DONE }

        assertThrows(IllegalStateException::class.java) {
            runBlocking { projectRepository.deleteStatus(done.id) }
        }
        assertEquals(
            listOf("Backlog", "Doing", "Done"),
            projectRepository.observeStatuses(project.id).first().map { it.name },
        )
    }

    /**
     * A finished task remembers the status it came from. When that status is
     * deleted, reopening has to land in the fallback rather than in a column the
     * project no longer has.
     */
    @Test
    fun aDeletedStatusIsForgottenByTheTaskThatFinishedFromIt() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val backlog = statuses.single { it.name == "Backlog" }
        val done = statuses.single { it.category == StatusCategory.DONE }
        val tasks = taskRepository()
        val task = tasks.createTask(project.id, backlog.id, "Write the brief")
        tasks.completeTask(task.id, done.id)

        projectRepository.deleteStatus(backlog.id)

        val finished = checkNotNull(database.taskDao().find(task.id))
        assertEquals(done.id, finished.statusId)
        assertNull(finished.previousStatusId)

        val fallback = checkNotNull(projectRepository.firstOpenStatus(project.id))
        tasks.reopenTask(task.id, fallback.id)

        val reopened = checkNotNull(database.taskDao().find(task.id))
        assertEquals(fallback.id, reopened.statusId)
        assertNull(reopened.completedAt)
    }

    @Test
    fun finishingFromAFinishedColumnKeepsTheOpenColumnItCameFrom() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val backlog = statuses.single { it.name == "Backlog" }
        val done = statuses.single { it.category == StatusCategory.DONE }
        projectRepository.addStatus(project.id, "Shipped", StatusCategory.DONE)
        val shipped = projectRepository.observeStatuses(project.id).first()
            .single { it.name == "Shipped" }
        val tasks = taskRepository()
        val task = tasks.createTask(project.id, backlog.id, "Write the brief")

        tasks.completeTask(task.id, done.id)
        tasks.completeTask(task.id, shipped.id)

        val finished = checkNotNull(database.taskDao().find(task.id))
        assertEquals(shipped.id, finished.statusId)
        assertEquals(backlog.id, finished.previousStatusId)
    }

    /**
     * A finished column is never a place to reopen into, even when a database
     * written by an older build remembers one.
     */
    @Test
    fun reopeningIgnoresAFinishedColumnItRemembers() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val backlog = statuses.single { it.name == "Backlog" }
        val done = statuses.single { it.category == StatusCategory.DONE }
        val tasks = taskRepository()
        val task = tasks.createTask(project.id, backlog.id, "Write the brief")
        tasks.completeTask(task.id, done.id)
        database.taskDao().upsert(
            checkNotNull(database.taskDao().find(task.id)).copy(previousStatusId = done.id),
        )

        tasks.reopenTask(task.id, done.id)

        val reopened = checkNotNull(database.taskDao().find(task.id))
        assertEquals(backlog.id, reopened.statusId)
        assertNull(reopened.completedAt)
    }

    @Test
    fun aProjectWithOnlyFinishedStatusHasNoStatusForNewWork() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        projectRepository.observeStatuses(project.id).first()
            .filter { it.category != StatusCategory.DONE }
            .forEach { database.projectDao().deleteStatus(it.id) }

        assertNull(projectRepository.firstOpenStatus(project.id))
    }

    @Test
    fun aColumnAtTheTopOfTheRangeIsRenumberedBeforeAnotherIsAdded() = runBlocking<Unit> {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val done = statuses.single { it.category == StatusCategory.DONE }
        database.projectDao().upsertStatus(done.copy(sortOrder = StatusPosition.MAX))

        projectRepository.addStatus(project.id, "Waiting", StatusCategory.ACTIVE)

        val after = projectRepository.observeStatuses(project.id).first()
        val added = after.last()
        assertEquals(4, after.size)
        assertEquals("Waiting", added.name)
        assertEquals(listOf(0, 1, 2, 3), after.map { it.sortOrder })
        // Renumbering moves positions only: every column keeps its id, its label
        // and the kind of work it takes, so a task's statusId stays valid.
        statuses.forEach { before ->
            val now = after.single { it.id == before.id }
            assertEquals(before.name, now.name)
            assertEquals(before.category, now.category)
        }
    }

    @Test
    fun aRejectedNameLeavesThePositionsAlone() = runBlocking<Unit> {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val done = statuses.single { it.category == StatusCategory.DONE }
        database.projectDao().upsertStatus(done.copy(sortOrder = StatusPosition.MAX))
        val before = projectRepository.observeStatuses(project.id).first()

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking {
                projectRepository.addStatus(project.id, "   ", StatusCategory.ACTIVE)
            }
        }

        // The name is checked before anything is written, so a refused add leaves
        // the columns exactly where they were.
        assertEquals(before, projectRepository.observeStatuses(project.id).first())
    }

    @Test
    fun reopeningWithAStatusTheProjectDoesNotHaveIsRefused() = runBlocking<Unit> {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val other = projectRepository.createProject(workspaceId, "Other")
        val tasks = taskRepository()
        val task = tasks.createTask(
            project.id,
            projectRepository.observeStatuses(project.id).first().first().id,
            "Write the brief",
        )
        val foreign = projectRepository.observeStatuses(other.id).first().first().id

        assertThrows(IllegalArgumentException::class.java) {
            runBlocking { tasks.reopenTask(task.id, foreign) }
        }
    }

    @Test
    fun aNewStatusLandsLastWithNoMarker() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")

        projectRepository.addStatus(project.id, "  Waiting  ", StatusCategory.ACTIVE)

        val statuses = projectRepository.observeStatuses(project.id).first()
        assertEquals("Waiting", statuses.last().name)
        assertEquals(StatusCategory.ACTIVE, statuses.last().category)
        assertNull(statuses.last().colour)
        assertEquals(statuses.lastIndex, statuses.last().sortOrder)
    }

    private fun taskRepository() = TaskRepository(
        taskDao = database.taskDao(),
        projectDao = database.projectDao(),
        activity = ActivityRecorder(
            activityDao = database.activityDao(),
            transactor = RoomTransactor(database),
            clock = clock,
        ),
        clock = clock,
    )
}
