package dev.reifold.app.feature.project

import android.content.Context
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.ReiFoldDatabase
import dev.reifold.app.data.local.RoomTransactor
import dev.reifold.app.data.repository.ActivityRecorder
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.SavedViewRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import dev.reifold.app.data.view.TaskFilter
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * A saved view is a filter over the one task record, and the board reads it
 * through the view model. A column that is deleted after the view was saved must
 * not leave the board empty or a condition with no chip.
 */
@RunWith(AndroidJUnit4::class)
class ProjectViewModelTest {

    private lateinit var database: ReiFoldDatabase
    private lateinit var projectRepository: ProjectRepository
    private lateinit var taskRepository: TaskRepository
    private lateinit var savedViewRepository: SavedViewRepository
    private lateinit var workspaceId: String

    private val clock = Clock.fixed(Instant.parse("2026-12-11T02:00:00Z"), ZoneOffset.UTC)

    @Before
    fun setUp() = runBlocking {
        database = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            ReiFoldDatabase::class.java,
        ).build()
        val transactor = RoomTransactor(database)
        val workspaceRepository = WorkspaceRepository(
            workspaceDao = database.workspaceDao(),
            personalWorkspaceName = "Personal",
            clock = clock,
        )
        val activity = ActivityRecorder(
            activityDao = database.activityDao(),
            transactor = transactor,
            clock = clock,
        )
        projectRepository = ProjectRepository(
            projectDao = database.projectDao(),
            taskDao = database.taskDao(),
            activity = activity,
            defaultStatuses = listOf(
                DefaultStatus("Backlog", StatusCategory.NOT_STARTED),
                DefaultStatus("Doing", StatusCategory.ACTIVE),
                DefaultStatus("Done", StatusCategory.DONE),
            ),
            transactor = transactor,
            clock = clock,
        )
        taskRepository = TaskRepository(
            taskDao = database.taskDao(),
            projectDao = database.projectDao(),
            activity = activity,
            clock = clock,
        )
        savedViewRepository = SavedViewRepository(
            savedViewDao = database.savedViewDao(),
            projectDao = database.projectDao(),
            transactor = transactor,
            defaultViewName = "All tasks",
            clock = clock,
        )
        workspaceId = workspaceRepository.ensurePersonalWorkspace().id
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun aDeletedStatusDropsOutOfTheSavedFilterAndTheBoardKeepsItsColumns() =
        runBlocking {
            val project = projectRepository.createProject(workspaceId, "Launch")
            val initial = projectRepository.observeStatuses(project.id).first()
            val doing = initial.single { it.name == "Doing" }
            val view = savedViewRepository.ensureView(project.id)
            savedViewRepository.setFilter(
                view.id,
                TaskFilter(statusIds = setOf(doing.id)),
            )

            projectRepository.deleteStatus(doing.id)
            val remaining = projectRepository.observeStatuses(project.id).first()
            val viewModel = ProjectViewModel(
                projectId = project.id,
                projectRepository = projectRepository,
                taskRepository = taskRepository,
                savedViewRepository = savedViewRepository,
            )

            val state = withTimeout(5_000) {
                // The flows start empty, so wait for both the statuses and the
                // saved view to arrive before reading the board.
                viewModel.state.first {
                    it.statusOptions.size == remaining.size && it.viewId.isNotEmpty()
                }
            }
            viewModel.viewModelScope.cancel()

            assertEquals(remaining.map { it.id }, state.columns.map { it.id })
            assertTrue(state.columns.isNotEmpty())
            assertTrue(state.filter.statusIds.isEmpty())
        }
}
