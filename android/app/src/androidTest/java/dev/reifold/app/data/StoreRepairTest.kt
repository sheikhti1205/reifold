package dev.reifold.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.ReiFoldDatabase
import dev.reifold.app.data.local.RoomTransactor
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.model.StatusPosition
import dev.reifold.app.data.repository.ActivityRecorder
import dev.reifold.app.data.repository.ProjectRepository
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
 * An earlier build could remove a project's last column of a kind and leave a
 * finished task remembering a column that was gone. Opening the store adds what
 * is missing and forgets what points at nothing, without touching anything else.
 */
@RunWith(AndroidJUnit4::class)
class StoreRepairTest {

    private lateinit var database: ReiFoldDatabase
    private lateinit var projectRepository: ProjectRepository
    private lateinit var repair: StoreRepair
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
        repair = StoreRepair(
            projectDao = database.projectDao(),
            taskDao = database.taskDao(),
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
    fun aProjectThatLostItsFinishedColumnGainsOneAtTheEnd() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        database.projectDao().deleteStatus(
            projectRepository.observeStatuses(project.id).first()
                .single { it.category == StatusCategory.DONE }
                .id,
        )

        repair.repair(openName = "To do", doneName = "Done")

        val statuses = projectRepository.observeStatuses(project.id).first()
        val done = statuses.single { it.category == StatusCategory.DONE }
        assertEquals("Done", done.name)
        assertEquals(statuses.lastIndex, done.sortOrder)
        assertTrue(statuses.any { it.category != StatusCategory.DONE })
    }

    @Test
    fun aProjectThatLostItsOpenColumnGainsOneFirst() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        projectRepository.observeStatuses(project.id).first()
            .filter { it.category != StatusCategory.DONE }
            .forEach { database.projectDao().deleteStatus(it.id) }

        repair.repair(openName = "To do", doneName = "Done")

        val statuses = projectRepository.observeStatuses(project.id).first()
        val open = statuses.first()
        assertEquals("To do", open.name)
        assertEquals(StatusCategory.NOT_STARTED, open.category)
        assertTrue(open.sortOrder < statuses.last().sortOrder)
    }

    @Test
    fun aSoundStoreIsLeftExactlyAsItIs() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statusesBefore = projectRepository.observeStatuses(project.id).first()
        database.taskDao().upsert(
            TaskEntity(
                id = "task-1",
                workspaceId = workspaceId,
                projectId = project.id,
                statusId = statusesBefore.first().id,
                title = "Write the brief",
                sortKey = 1.0,
                createdAt = clock.instant(),
                updatedAt = clock.instant(),
            ),
        )
        val taskBefore = checkNotNull(database.taskDao().find("task-1"))

        repair.repair(openName = "To do", doneName = "Done")

        assertEquals(statusesBefore, projectRepository.observeStatuses(project.id).first())
        assertEquals(taskBefore, checkNotNull(database.taskDao().find("task-1")))
    }

    @Test
    fun aStoreAtTheTopOfTheRangeGainsAColumnAfterRenumbering() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val done = statuses.single { it.category == StatusCategory.DONE }
        val open = statuses.first { it.category != StatusCategory.DONE }
        database.projectDao().deleteStatus(done.id)
        database.projectDao().upsertStatus(open.copy(sortOrder = StatusPosition.MAX))

        repair.repair(openName = "To do", doneName = "Done")

        val repaired = projectRepository.observeStatuses(project.id).first()
        val added = repaired.single { it.category == StatusCategory.DONE }
        assertEquals(
            repaired.map { it.sortOrder }.distinct(),
            repaired.map { it.sortOrder },
        )
        assertTrue(added.sortOrder in -StatusPosition.MAX..StatusPosition.MAX)
        assertEquals(repaired.last().id, added.id)
    }

    @Test
    fun aStoreBelowTheBottomOfTheRangeIsNumberedInsideIt() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val open = statuses.first { it.category != StatusCategory.DONE }
        statuses.filter { it.id != open.id }
            .forEach { database.projectDao().deleteStatus(it.id) }
        database.projectDao().upsertStatus(open.copy(sortOrder = -StatusPosition.MAX * 2))

        repair.repair(openName = "To do", doneName = "Done")

        val repaired = projectRepository.observeStatuses(project.id).first()
        val added = repaired.single { it.category == StatusCategory.DONE }
        assertEquals(listOf(0, 1), repaired.map { it.sortOrder })
        assertEquals(repaired.last().id, added.id)
        assertTrue(repaired.all { it.sortOrder in -StatusPosition.MAX..StatusPosition.MAX })
    }

    @Test
    fun aStoreWithAColumnOutsideTheBandIsNumberedAgain() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val done = statuses.single { it.category == StatusCategory.DONE }
        database.projectDao().upsertStatus(done.copy(sortOrder = -StatusPosition.MAX * 2))
        database.taskDao().upsert(
            TaskEntity(
                id = "task-1",
                workspaceId = workspaceId,
                projectId = project.id,
                statusId = done.id,
                title = "Ship it",
                sortKey = 1.0,
                createdAt = clock.instant(),
                updatedAt = clock.instant(),
            ),
        )

        repair.repair(openName = "To do", doneName = "Done")

        val repaired = projectRepository.observeStatuses(project.id).first()
        assertEquals(statuses.size, repaired.size)
        assertEquals((0 until statuses.size).toList(), repaired.map { it.sortOrder })
        // Numbering moves positions only, so a task's statusId and the column's
        // label and kind stay as they were.
        statuses.forEach { before ->
            val now = repaired.single { it.id == before.id }
            assertEquals(before.name, now.name)
            assertEquals(before.category, now.category)
        }
        assertEquals(done.id, checkNotNull(database.taskDao().find("task-1")).statusId)
    }

    @Test
    fun twoColumnsOnOnePositionAreNumberedApart() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val doing = statuses.single { it.category == StatusCategory.ACTIVE }
        database.projectDao().upsertStatus(doing.copy(sortOrder = 0))

        repair.repair(openName = "To do", doneName = "Done")

        val repaired = projectRepository.observeStatuses(project.id).first()
        assertEquals(statuses.size, repaired.size)
        assertEquals(repaired.size, repaired.map { it.sortOrder }.distinct().size)
    }

    @Test
    fun aTaskThatRemembersAColumnThatIsGoneForgetsIt() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val backlog = statuses.single { it.name == "Backlog" }
        val done = statuses.single { it.category == StatusCategory.DONE }
        database.taskDao().upsert(
            TaskEntity(
                id = "task-1",
                workspaceId = workspaceId,
                projectId = project.id,
                statusId = backlog.id,
                previousStatusId = done.id,
                title = "Write the brief",
                sortKey = 1.0,
                createdAt = clock.instant(),
                updatedAt = clock.instant(),
            ),
        )
        database.taskDao().upsert(
            TaskEntity(
                id = "task-2",
                workspaceId = workspaceId,
                projectId = project.id,
                statusId = backlog.id,
                previousStatusId = backlog.id,
                title = "Review the brief",
                sortKey = 2.0,
                createdAt = clock.instant(),
                updatedAt = clock.instant(),
            ),
        )
        database.projectDao().deleteStatus(done.id)

        repair.repair(openName = "To do", doneName = "Done")

        assertNull(checkNotNull(database.taskDao().find("task-1")).previousStatusId)
        assertEquals(backlog.id, checkNotNull(database.taskDao().find("task-2")).previousStatusId)
    }
}
