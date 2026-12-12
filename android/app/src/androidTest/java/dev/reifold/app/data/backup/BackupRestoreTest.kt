package dev.reifold.app.data.backup

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.ReiFoldDatabase
import dev.reifold.app.data.local.RoomTransactor
import dev.reifold.app.data.repository.ActivityRecorder
import dev.reifold.app.data.repository.BackupRepository
import dev.reifold.app.data.repository.FolderRepository
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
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
 * The gate asks for a backup made on one install to come back on a clean one, so
 * this builds two separate databases and moves a real export between them.
 */
@RunWith(AndroidJUnit4::class)
class BackupRestoreTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-01T09:00:00Z"), ZoneOffset.UTC)
    private val statuses = listOf(
        DefaultStatus("To do", StatusCategory.NOT_STARTED),
        DefaultStatus("Done", StatusCategory.DONE),
    )

    private lateinit var source: ReiFoldDatabase
    private lateinit var clean: ReiFoldDatabase

    @Before
    fun setUp() {
        source = open()
        clean = open()
    }

    @After
    fun tearDown() {
        source.close()
        clean.close()
    }

    private fun open(): ReiFoldDatabase = Room.inMemoryDatabaseBuilder(
        ApplicationProvider.getApplicationContext<Context>(),
        ReiFoldDatabase::class.java,
    ).build()

    private fun workspace(database: ReiFoldDatabase): WorkspaceRepository =
        WorkspaceRepository(
            workspaceDao = database.workspaceDao(),
            personalWorkspaceName = "Personal",
            clock = clock,
        )

    private fun projects(database: ReiFoldDatabase): ProjectRepository {
        val transactor = RoomTransactor(database)
        return ProjectRepository(
            projectDao = database.projectDao(),
            taskDao = database.taskDao(),
            activity = ActivityRecorder(activityDao = database.activityDao(), transactor = transactor, clock = clock),
            defaultStatuses = statuses,
            transactor = transactor,
            clock = clock,
        )
    }

    private fun tasks(database: ReiFoldDatabase): TaskRepository {
        val transactor = RoomTransactor(database)
        return TaskRepository(
            taskDao = database.taskDao(),
            projectDao = database.projectDao(),
            activity = ActivityRecorder(activityDao = database.activityDao(), transactor = transactor, clock = clock),
            clock = clock,
        )
    }

    private fun backups(database: ReiFoldDatabase): BackupRepository =
        BackupRepository(database.backupDao(), RoomTransactor(database), clock)

    private fun folders(database: ReiFoldDatabase): FolderRepository =
        FolderRepository(
            folderDao = database.folderDao(),
            transactor = RoomTransactor(database),
            clock = clock,
        )

    @Test
    fun aBackupRestoresOnACleanDevice() = runBlocking {
        val workspace = workspace(source).ensurePersonalWorkspace()
        val project = projects(source).createProject(workspace.id, "Launch")
        // A folder is a promise to the user that the group they made comes back
        // with the projects inside it.
        val folder = folders(source).createFolder(workspace.id, "This quarter")
        projects(source).updateProject(
            project = project,
            name = project.name,
            description = null,
            colour = null,
            isStarred = false,
            folderId = folder.id,
        )
        val status = projects(source).observeStatuses(project.id).first().first()
        tasks(source).createTask(
            projectId = project.id,
            statusId = status.id,
            title = "Write the brief",
            dueDate = LocalDate.of(2026, 12, 12),
        )

        val text = BackupCodec.encode(backups(source).snapshot())
        val decoded = BackupCodec.decode(text)
        assertTrue(decoded is BackupDecode.Valid)

        backups(clean).replaceWith((decoded as BackupDecode.Valid).data)

        assertEquals(1, clean.workspaceDao().count())
        val restoredProjects = clean.projectDao().observeActive().first()
        assertEquals(listOf("Launch"), restoredProjects.map { it.name })
        assertEquals(folder.id, restoredProjects.single().folderId)
        assertEquals(
            listOf("This quarter"),
            folders(clean).observeFolders(workspace.id).first().map { it.name },
        )
        val restoredTasks = clean.taskDao().observeActive().first()
        assertEquals(listOf("Write the brief"), restoredTasks.map { it.title })
        assertEquals(project.id, restoredTasks.first().projectId)
        assertEquals(
            LocalDate.of(2026, 12, 12),
            restoredTasks.first().dueDate,
        )
        val restoredActivity = clean.activityDao().observeRecent(workspace.id).first()
        assertTrue(
            restoredActivity.any {
                it.entityType == "task" && it.subject == "Write the brief"
            },
        )
    }

    @Test
    fun aRestoreReplacesWhatWasAlreadyThere() = runBlocking {
        val sourceWorkspace = workspace(source).ensurePersonalWorkspace()
        val sourceProject = projects(source).createProject(sourceWorkspace.id, "Launch")
        val sourceStatus = projects(source).observeStatuses(sourceProject.id).first().first()
        tasks(source).createTask(sourceProject.id, sourceStatus.id, "From the backup")

        val cleanWorkspace = workspace(clean).ensurePersonalWorkspace()
        val cleanProject = projects(clean).createProject(cleanWorkspace.id, "Local only")
        val cleanStatus = projects(clean).observeStatuses(cleanProject.id).first().first()
        tasks(clean).createTask(cleanProject.id, cleanStatus.id, "Stays behind")

        val decoded = BackupCodec.decode(BackupCodec.encode(backups(source).snapshot()))
        assertTrue(decoded is BackupDecode.Valid)
        backups(clean).replaceWith((decoded as BackupDecode.Valid).data)

        val restored = clean.taskDao().observeActive().first().map { it.title }
        assertEquals(listOf("From the backup"), restored)
        assertEquals(
            listOf("Launch"),
            clean.projectDao().observeActive().first().map { it.name },
        )
    }

    @Test
    fun aTaskWhosePreviousStatusWasDeletedStillRestores() = runBlocking {
        val sourceWorkspace = workspace(source).ensurePersonalWorkspace()
        val sourceProject = projects(source).createProject(sourceWorkspace.id, "Launch")
        projects(source).addStatus(sourceProject.id, "Waiting", StatusCategory.ACTIVE)
        val sourceStatuses = projects(source).observeStatuses(sourceProject.id).first()
        val waiting = sourceStatuses.single { it.name == "Waiting" }
        val done = sourceStatuses.single { it.category == StatusCategory.DONE }
        val task = tasks(source).createTask(sourceProject.id, waiting.id, "From the backup")
        tasks(source).completeTask(task.id, done.id)

        projects(source).deleteStatus(waiting.id)
        assertNull(checkNotNull(source.taskDao().find(task.id)).previousStatusId)

        val decoded = BackupCodec.decode(BackupCodec.encode(backups(source).snapshot()))
        assertTrue(decoded is BackupDecode.Valid)
        backups(clean).replaceWith((decoded as BackupDecode.Valid).data)

        assertEquals(
            listOf("From the backup"),
            clean.taskDao().observeActive().first().map { it.title },
        )
    }

    @Test
    fun aRestoreThatWouldLeaveAProjectWithoutItsFinishedColumnIsRefused() = runBlocking {
        val workspace = workspace(clean).ensurePersonalWorkspace()
        val project = projects(clean).createProject(workspace.id, "Launch")
        val before = projects(clean).observeStatuses(project.id).first()
        val text = BackupCodec.encode(backups(clean).snapshot())
        val valid = (BackupCodec.decode(text) as BackupDecode.Valid).data
        val invalid = valid.copy(
            statuses = valid.statuses.filterNot { it.category == StatusCategory.DONE },
        )

        val thrown = runCatching { backups(clean).replaceWith(invalid) }.exceptionOrNull()

        assertTrue(thrown is IllegalArgumentException)
        assertEquals(
            before.map { it.id },
            projects(clean).observeStatuses(project.id).first().map { it.id },
        )
        assertEquals(1, clean.projectDao().observeActive().first().size)
    }
}
