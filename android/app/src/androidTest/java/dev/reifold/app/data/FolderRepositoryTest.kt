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
import dev.reifold.app.data.repository.FolderRepository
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
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Folders group projects and nothing more: they can be named, renamed and removed,
 * and taking one away never takes work with it.
 */
@RunWith(AndroidJUnit4::class)
class FolderRepositoryTest {

    private lateinit var database: ReiFoldDatabase
    private lateinit var folders: FolderRepository
    private lateinit var projects: ProjectRepository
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
        projects = ProjectRepository(
            projectDao = database.projectDao(),
            taskDao = database.taskDao(),
            activity = ActivityRecorder(
                activityDao = database.activityDao(),
                transactor = RoomTransactor(database),
                clock = clock,
            ),
            defaultStatuses = listOf(
                DefaultStatus("To do", StatusCategory.NOT_STARTED),
                DefaultStatus("Done", StatusCategory.DONE),
            ),
            transactor = RoomTransactor(database),
            clock = clock,
        )
        folders = FolderRepository(
            folderDao = database.folderDao(),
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
    fun aNewFolderLandsAfterTheOnesAlreadyThere() = runBlocking {
        folders.createFolder(workspaceId, "This quarter")
        folders.createFolder(workspaceId, "Next quarter")

        assertEquals(
            listOf("This quarter", "Next quarter"),
            folders.observeFolders(workspaceId).first().map { it.name },
        )
    }

    @Test
    fun theSameNameTwiceIsRefused() = runBlocking {
        folders.createFolder(workspaceId, "This quarter")

        assertThrows(IllegalStateException::class.java) {
            runBlocking { folders.createFolder(workspaceId, "this QUARTER") }
        }
        assertEquals(1, folders.observeFolders(workspaceId).first().size)
    }

    @Test
    fun aFolderIsRenamedWithoutMovingTheProjects() = runBlocking {
        val project = projects.createProject(workspaceId, "Launch")
        val folder = folders.createFolder(workspaceId, "This quarter")
        projects.updateProject(
            project = project,
            name = project.name,
            description = null,
            colour = null,
            isStarred = false,
            folderId = folder.id,
        )

        folders.renameFolder(folder.id, "Now")

        assertEquals(
            listOf("Now"),
            folders.observeFolders(workspaceId).first().map { it.name },
        )
        assertEquals(folder.id, database.projectDao().find(project.id)?.folderId)
    }

    @Test
    fun deletingAFolderLeavesItsProjectsInTheDirectory() = runBlocking {
        val project = projects.createProject(workspaceId, "Launch")
        val folder = folders.createFolder(workspaceId, "This quarter")
        projects.updateProject(
            project = project,
            name = project.name,
            description = null,
            colour = null,
            isStarred = false,
            folderId = folder.id,
        )

        folders.deleteFolder(folder.id)

        assertEquals(emptyList<Any>(), folders.observeFolders(workspaceId).first())
        val kept = database.projectDao().find(project.id)
        assertEquals("Launch", kept?.name)
        assertNull(kept?.folderId)
    }
}
