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
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A project's own facts are edited in one place: its name, its description, the
 * marker in the directory and whether it sits above the rest. The screen is only
 * a view of that one record, so this proves the record, the order and the guards.
 */
@RunWith(AndroidJUnit4::class)
class ProjectEditTest {

    private lateinit var database: ReiFoldDatabase
    private lateinit var workspaceRepository: WorkspaceRepository
    private lateinit var projectRepository: ProjectRepository
    private lateinit var workspaceId: String

    private val clock = Clock.fixed(Instant.parse("2026-12-11T02:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            ReiFoldDatabase::class.java,
        ).build()

        workspaceRepository = WorkspaceRepository(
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
    fun theProjectsOwnFactsAreEditedTogether() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")

        projectRepository.updateProject(
            project = project,
            name = "  Launch plan  ",
            description = "  Ship the brief  ",
            colour = ProjectColour.MOSS,
            isStarred = true,
        )

        val stored = projectRepository.observeActiveSummaries().first().single().project
        assertEquals("Launch plan", stored.name)
        assertEquals("Ship the brief", stored.description)
        assertEquals("MOSS", stored.colour)
        assertTrue(stored.isStarred)
    }

    @Test
    fun aBlankDescriptionIsNoDescription() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")

        projectRepository.updateProject(
            project = project,
            name = "Launch",
            description = "   ",
            colour = null,
            isStarred = false,
        )

        val stored = projectRepository.observeActiveSummaries().first().single().project
        assertNull(stored.description)
        assertNull(stored.colour)
    }

    @Test
    fun aStarredProjectSortsAboveTheRest() = runBlocking {
        projectRepository.createProject(workspaceId, "Alpha")
        val beta = projectRepository.createProject(workspaceId, "Beta")

        projectRepository.updateProject(beta, "Beta", null, null, isStarred = true)

        val names = projectRepository.observeActiveSummaries().first().map { it.project.name }
        assertEquals(listOf("Beta", "Alpha"), names)
    }

    @Test
    fun aBlankNameIsRefused() {
        runBlocking {
            val project = projectRepository.createProject(workspaceId, "Launch")

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking {
                    projectRepository.updateProject(project, "   ", null, null, false)
                }
            }
        }
    }
}
