package dev.reifold.app.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.core.model.Priority
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.ReiFoldDatabase
import dev.reifold.app.data.local.RoomTransactor
import dev.reifold.app.data.repository.ActivityRecorder
import dev.reifold.app.data.repository.ActivityRepository
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.SavedViewRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import dev.reifold.app.data.view.DueFilter
import dev.reifold.app.data.view.GroupBy
import dev.reifold.app.data.view.SortKey
import dev.reifold.app.data.view.TaskFilter
import dev.reifold.app.data.view.TaskProperty
import dev.reifold.app.data.view.TaskSort
import dev.reifold.app.data.view.ViewConfig
import dev.reifold.app.data.view.ViewConfigCodec
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Proves the storage contract on a device: one source of truth, project statuses
 * owned by their project, archiving that is reversible, and deadlines that do not
 * move with the time zone.
 */
@RunWith(AndroidJUnit4::class)
class ReiFoldDataTest {

    private lateinit var database: ReiFoldDatabase
    private lateinit var workspaceRepository: WorkspaceRepository
    private lateinit var projectRepository: ProjectRepository
    private lateinit var taskRepository: TaskRepository
    private lateinit var savedViewRepository: SavedViewRepository
    private lateinit var activityRepository: ActivityRepository
    private lateinit var workspaceId: String

    private val fixedInstant = Instant.parse("2026-12-01T09:00:00Z")
    private val clock = Clock.fixed(fixedInstant, ZoneOffset.UTC)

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
        val activityRecorder = ActivityRecorder(
            activityDao = database.activityDao(),
            transactor = RoomTransactor(database),
            clock = clock,
        )
        projectRepository = ProjectRepository(
            projectDao = database.projectDao(),
            taskDao = database.taskDao(),
            activity = activityRecorder,
            defaultStatuses = DEFAULT_STATUSES,
            transactor = RoomTransactor(database),
            clock = clock,
        )
        taskRepository = TaskRepository(
            taskDao = database.taskDao(),
            projectDao = database.projectDao(),
            activity = activityRecorder,
            clock = clock,
        )
        savedViewRepository = SavedViewRepository(
            savedViewDao = database.savedViewDao(),
            projectDao = database.projectDao(),
            transactor = RoomTransactor(database),
            defaultViewName = "Tasks",
            workspaceViewName = "All tasks",
            clock = clock,
        )
        activityRepository = ActivityRepository(database.activityDao())
        workspaceId = workspaceRepository.ensurePersonalWorkspace().id
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun thePersonalWorkspaceIsCreatedOnce() = runBlocking {
        workspaceRepository.ensurePersonalWorkspace()
        workspaceRepository.ensurePersonalWorkspace()

        assertEquals(1, database.workspaceDao().count())
    }

    @Test
    fun aNewProjectStartsWithItsDefaultStatuses() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")

        val statuses = projectRepository.observeStatuses(project.id).first()
        assertEquals(DEFAULT_STATUSES.map { it.name }, statuses.map { it.name })
        assertEquals(StatusCategory.DONE, statuses.last().category)
    }

    @Test
    fun archivingAProjectIsReversible() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")

        projectRepository.archiveProject(project.id)
        assertTrue(projectRepository.observeActiveProjects().first().isEmpty())
        assertEquals(listOf(project.id), projectRepository.observeArchivedProjects().first().map { it.id })

        projectRepository.restoreProject(project.id)
        assertEquals(listOf(project.id), projectRepository.observeActiveProjects().first().map { it.id })
    }

    @Test
    fun deletingAProjectDeletesItsTasks() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val status = projectRepository.observeStatuses(project.id).first().first()
        val task = taskRepository.createTask(project.id, status.id, "Write the brief")

        projectRepository.deleteProject(project.id)

        assertNull(taskRepository.observeTask(task.id).first())
    }

    @Test
    fun aTaskCannotUseAStatusFromAnotherProject() {
        runBlocking {
            val first = projectRepository.createProject(workspaceId, "First")
            val second = projectRepository.createProject(workspaceId, "Second")
            val foreignStatus = projectRepository.observeStatuses(second.id).first().first()

            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { taskRepository.createTask(first.id, foreignStatus.id, "Wrong home") }
            }
        }
    }

    @Test
    fun progressComesFromTheStatusCategoryAndTheTaskRecords() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val open = statuses.first()
        val done = statuses.last { it.category == StatusCategory.DONE }
        val first = taskRepository.createTask(project.id, open.id, "One")
        taskRepository.createTask(project.id, open.id, "Two")

        val before = projectRepository.observeActiveSummaries().first().single()
        assertEquals(2, before.activeTaskCount)
        assertEquals(0, before.doneTaskCount)

        taskRepository.completeTask(first.id, done.id)

        val after = projectRepository.observeActiveSummaries().first().single()
        assertEquals(2, after.activeTaskCount)
        assertEquals(1, after.doneTaskCount)
    }

    @Test
    fun aProjectCountsOnlyWorkThatIsNotInTheTrash() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val status = projectRepository.observeStatuses(project.id).first().first()
        val task = taskRepository.createTask(project.id, status.id, "Write the brief")

        assertEquals(
            1,
            projectRepository.observeActiveSummaries().first().single().activeTaskCount,
        )

        taskRepository.deleteTask(task.id)

        assertEquals(
            0,
            projectRepository.observeActiveSummaries().first().single().activeTaskCount,
        )
        assertEquals(
            listOf("Write the brief"),
            taskRepository.observeDeletedTasks(project.id).first().map { it.title },
        )
    }

    @Test
    fun aStatusHoldingTasksCannotBeDeleted() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val status = projectRepository.observeStatuses(project.id).first().first()
        taskRepository.createTask(project.id, status.id, "Keep me")

        assertThrows(IllegalStateException::class.java) {
            runBlocking { projectRepository.deleteStatus(status.id) }
        }
        assertEquals(
            DEFAULT_STATUSES.size,
            projectRepository.observeStatuses(project.id).first().size,
        )
    }

    @Test
    fun aDateOnlyDeadlineDoesNotMove() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val status = projectRepository.observeStatuses(project.id).first().first()
        val dueDate = LocalDate.of(2027, 3, 28)

        val task = taskRepository.createTask(project.id, status.id, "File the return", dueDate = dueDate)

        val stored = taskRepository.observeTask(task.id).first()
        assertEquals(dueDate, stored?.dueDate)
        assertNull(stored?.dueTime)
    }

    @Test
    fun overdueWorkKeepsItsProjectNameAndLeavesWithTheProject() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val status = projectRepository.observeStatuses(project.id).first().first()
        val today = LocalDate.of(2026, 12, 1)
        taskRepository.createTask(
            projectId = project.id,
            statusId = status.id,
            title = "File the brief",
            dueDate = today.minusDays(1),
        )

        val overdue = taskRepository.observeOverdue(today).first()
        assertEquals(listOf("File the brief"), overdue.map { it.task.title })
        assertEquals(listOf("Launch"), overdue.map { it.projectName })
        assertTrue(taskRepository.observeForDay(today).first().isEmpty())
        assertEquals(listOf("File the brief"), taskRepository.observeOpenTasks().first().map { it.task.title })

        projectRepository.archiveProject(project.id)

        assertTrue(taskRepository.observeOverdue(today).first().isEmpty())
        assertTrue(taskRepository.observeOpenTasks().first().isEmpty())
    }

    @Test
    fun theComingWeekListsWorkAheadOnce() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val today = LocalDate.of(2026, 12, 1)
        val until = today.plusDays(7)

        taskRepository.createTask(
            project.id, statuses.first().id, "Due tomorrow", dueDate = today.plusDays(1),
        )
        val planned = taskRepository.createTask(
            project.id, statuses.first().id, "Planned on Thursday",
        )
        taskRepository.setPlannedDate(planned.id, today.plusDays(3))
        taskRepository.createTask(
            project.id, statuses.first().id, "Due beyond the week", dueDate = today.plusDays(8),
        )
        taskRepository.createTask(
            project.id, statuses.first().id, "Late work", dueDate = today.minusDays(1),
        )
        taskRepository.createTask(
            project.id, statuses.first().id, "Due today", dueDate = today,
        )
        val plannedToday = taskRepository.createTask(
            project.id, statuses.first().id, "Planned today", dueDate = today.plusDays(2),
        )
        taskRepository.setPlannedDate(plannedToday.id, today)
        val finished = taskRepository.createTask(
            project.id, statuses.first().id, "Finished already", dueDate = today.plusDays(2),
        )
        taskRepository.completeTask(finished.id, statuses.last().id)

        val upcoming = taskRepository.observeUpcoming(today, until).first()
        assertEquals(
            listOf("Due tomorrow", "Planned on Thursday"),
            upcoming.map { it.task.title },
        )
        assertEquals(listOf("Launch", "Launch"), upcoming.map { it.projectName })

        // A task planned for today is already in My Day, whichever day it is due.
        assertTrue(
            taskRepository.observeForDay(today).first().any { it.task.id == plannedToday.id },
        )
        assertTrue(upcoming.none { it.task.id == plannedToday.id })
        assertTrue(upcoming.none { it.task.id == finished.id })

        projectRepository.archiveProject(project.id)

        assertTrue(taskRepository.observeUpcoming(today, until).first().isEmpty())
    }

    @Test
    fun completedTasksLeaveTodayAndKeepTheirCompletionTime() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val today = LocalDate.of(2026, 12, 1)
        val task = taskRepository.createTask(
            projectId = project.id,
            statusId = statuses.first().id,
            title = "Review the draft",
            priority = Priority.HIGH,
            dueDate = today,
        )
        assertEquals(listOf(task.id), taskRepository.observeForDay(today).first().map { it.task.id })
        assertEquals(listOf(task.id), taskRepository.observeOpenTasks().first().map { it.task.id })

        taskRepository.completeTask(task.id, statuses.last().id)

        assertTrue(taskRepository.observeForDay(today).first().isEmpty())
        assertTrue(taskRepository.observeOpenTasks().first().isEmpty())
        val completed = taskRepository.observeTask(task.id).first()
        assertEquals(fixedInstant, completed?.completedAt)
        assertEquals(statuses.last().id, completed?.statusId)
        assertEquals(statuses.first().id, completed?.previousStatusId)

        taskRepository.reopenTask(task.id, statuses.first().id)

        val reopened = taskRepository.observeTask(task.id).first()
        assertNull(reopened?.completedAt)
        assertNull(reopened?.previousStatusId)
        assertEquals(statuses.first().id, reopened?.statusId)
        assertEquals(listOf(task.id), taskRepository.observeOpenTasks().first().map { it.task.id })
    }

    @Test
    fun aTaskKeepsEveryDetailChange() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val task = taskRepository.createTask(project.id, statuses.first().id, "Draft the brief")
        val due = LocalDate.of(2026, 12, 4)

        taskRepository.renameTask(task.id, "Draft the outline")
        taskRepository.setPriority(task.id, Priority.HIGH)
        taskRepository.setDueDate(task.id, due)
        taskRepository.setDescription(task.id, "Two pages, one reader")
        taskRepository.moveToStatus(task.id, statuses[2].id)

        val stored = taskRepository.observeTask(task.id).first()
        assertEquals("Draft the outline", stored?.title)
        assertEquals(Priority.HIGH, stored?.priority)
        assertEquals(due, stored?.dueDate)
        assertEquals("Two pages, one reader", stored?.description)
        assertEquals(statuses[2].id, stored?.statusId)

        taskRepository.moveToStatus(task.id, statuses.last().id)
        assertEquals(fixedInstant, taskRepository.observeTask(task.id).first()?.completedAt)

        val events = activityRepository.observeRecent(workspaceId).first()
        assertEquals(ActivityEventType.COMPLETED, events.first().type)
        assertEquals("Draft the outline", events.first().subject)
        assertEquals(
            List(5) { ActivityEventType.UPDATED },
            events.drop(1).take(5).map { it.type },
        )
        assertEquals(
            List(5) { "Draft the outline" },
            events.drop(1).take(5).map { it.subject },
        )

        taskRepository.setDescription(task.id, "   ")
        assertNull(taskRepository.observeTask(task.id).first()?.description)
    }

    @Test
    fun movingATaskGivesItAStablePositionAtTheEnd() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val first = taskRepository.createTask(project.id, statuses.first().id, "First")
        taskRepository.createTask(project.id, statuses.first().id, "Second")
        taskRepository.createTask(project.id, statuses.first().id, "Third")

        taskRepository.moveToStatus(first.id, statuses[1].id)

        val rows = taskRepository.observeTasks(project.id).first()
        assertEquals(listOf("Second", "Third", "First"), rows.map { it.title })
        assertEquals(statuses[1].id, rows.last().statusId)
    }

    @Test
    fun archivingATaskIsReversible() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val status = projectRepository.observeStatuses(project.id).first().first()
        val today = LocalDate.of(2026, 12, 1)
        val task = taskRepository.createTask(
            projectId = project.id,
            statusId = status.id,
            title = "File the brief",
            dueDate = today,
        )

        taskRepository.archiveTask(task.id)

        assertTrue(taskRepository.observeTasks(project.id).first().isEmpty())
        assertTrue(taskRepository.observeOpenTasks().first().isEmpty())
        assertTrue(taskRepository.observeForDay(today).first().isEmpty())
        assertEquals(
            listOf(task.id),
            taskRepository.observeArchivedTasks(project.id).first().map { it.id },
        )

        taskRepository.restoreTask(task.id)

        assertEquals(
            listOf(task.id),
            taskRepository.observeTasks(project.id).first().map { it.id },
        )
        assertTrue(taskRepository.observeArchivedTasks(project.id).first().isEmpty())

        val events = activityRepository.observeRecent(workspaceId).first()
        assertEquals(
            listOf(ActivityEventType.RESTORED, ActivityEventType.ARCHIVED),
            events.take(2).map { it.type },
        )
        assertEquals(
            listOf("File the brief", "File the brief"),
            events.take(2).map { it.subject },
        )
    }

    @Test
    fun aProjectKeepsItsViewAndItsLayout() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val status = projectRepository.observeStatuses(project.id).first().first()
        val task = taskRepository.createTask(
            projectId = project.id,
            statusId = status.id,
            title = "Write the brief",
        )

        val first = savedViewRepository.ensureView(project.id)
        val second = savedViewRepository.ensureView(project.id)

        assertEquals(first.id, second.id)
        assertEquals(LayoutType.LIST, second.layoutType)
        assertEquals("Tasks", second.name)
        assertEquals(
            listOf(first.id),
            savedViewRepository.observeViews(project.id).first().map { it.id },
        )

        savedViewRepository.setLayout(first.id, LayoutType.BOARD)

        val reopened = savedViewRepository.ensureView(project.id)
        assertEquals(LayoutType.BOARD, reopened.layoutType)
        assertEquals(
            LayoutType.BOARD,
            LayoutType.valueOf(JSONObject(reopened.configJson).getString("layout")),
        )

        val view = savedViewRepository.observeViews(project.id).first().single()
        assertEquals(LayoutType.BOARD, view.layoutType)

        assertEquals(
            listOf(task.id),
            taskRepository.observeTasks(project.id).first().map { it.id },
        )
    }

    @Test
    fun aProjectKeepsItsFilterWithoutLosingItsLayout() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val view = savedViewRepository.ensureView(project.id)
        val filter = TaskFilter(
            statusIds = setOf(statuses.first().id),
            priorities = setOf(Priority.HIGH, Priority.URGENT),
            due = DueFilter.TODAY,
        )

        savedViewRepository.setLayout(view.id, LayoutType.BOARD)
        savedViewRepository.setFilter(view.id, filter)

        val stored = savedViewRepository.ensureView(project.id)
        assertEquals(LayoutType.BOARD, stored.layoutType)
        val config = ViewConfigCodec.decode(stored.configJson)
        assertEquals(LayoutType.BOARD, config.layout)
        assertEquals(filter, config.filter)

        savedViewRepository.setLayout(view.id, LayoutType.LIST)
        val relaid = ViewConfigCodec.decode(savedViewRepository.ensureView(project.id).configJson)
        assertEquals(LayoutType.LIST, relaid.layout)
        assertEquals(filter, relaid.filter)

        savedViewRepository.setFilter(view.id, TaskFilter())
        val cleared = ViewConfigCodec.decode(savedViewRepository.ensureView(project.id).configJson)
        assertEquals(LayoutType.LIST, cleared.layout)
        assertFalse(cleared.filter.isActive)

        val older = ViewConfigCodec.decode("""{"version":1,"layout":"BOARD"}""")
        assertEquals(LayoutType.BOARD, older.layout)
        assertFalse(older.filter.isActive)
    }

    @Test
    fun aNewViewStartsFromTheOneInUseAndBecomesCurrent() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val original = savedViewRepository.ensureView(project.id)
        savedViewRepository.setLayout(original.id, LayoutType.BOARD)
        savedViewRepository.setFilter(
            original.id,
            TaskFilter(priorities = setOf(Priority.HIGH)),
        )

        val variation = savedViewRepository.createView(project.id, "  Review board  ")

        assertEquals("Review board", variation.name)
        assertEquals(LayoutType.BOARD, variation.layoutType)
        assertEquals(
            TaskFilter(priorities = setOf(Priority.HIGH)),
            ViewConfigCodec.decode(variation.configJson).filter,
        )
        assertEquals(variation.id, savedViewRepository.ensureView(project.id).id)
        assertEquals(
            listOf(variation.id),
            savedViewRepository.observeViews(project.id).first()
                .filter { it.isDefault }
                .map { it.id },
        )
        assertEquals(2, savedViewRepository.observeViews(project.id).first().size)
    }

    @Test
    fun switchingViewsLeavesOneCurrentView() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val first = savedViewRepository.ensureView(project.id)
        val second = savedViewRepository.createView(project.id, "Next")

        savedViewRepository.selectView(project.id, first.id)

        assertEquals(first.id, savedViewRepository.ensureView(project.id).id)
        assertEquals(
            listOf(first.id),
            savedViewRepository.observeViews(project.id).first()
                .filter { it.isDefault }
                .map { it.id },
        )

        savedViewRepository.selectView(project.id, second.id)
        assertEquals(second.id, savedViewRepository.ensureView(project.id).id)
    }

    @Test
    fun aViewCanBeRenamedAndResetWithoutLosingItsLayout() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val view = savedViewRepository.ensureView(project.id)
        savedViewRepository.setLayout(view.id, LayoutType.BOARD)
        savedViewRepository.setFilter(
            view.id,
            TaskFilter(priorities = setOf(Priority.URGENT)),
        )
        savedViewRepository.setPresentation(
            viewId = view.id,
            sort = TaskSort(key = SortKey.TITLE),
            group = GroupBy.PRIORITY,
            visible = setOf(TaskProperty.PRIORITY),
        )

        savedViewRepository.renameView(view.id, "  Board  ")
        val renamed = savedViewRepository.ensureView(project.id)
        assertEquals("Board", renamed.name)
        assertEquals(LayoutType.BOARD, renamed.layoutType)

        savedViewRepository.resetView(view.id)

        val reset = savedViewRepository.ensureView(project.id)
        assertEquals("Board", reset.name)
        assertEquals(LayoutType.BOARD, reset.layoutType)
        val config = ViewConfigCodec.decode(reset.configJson)
        assertEquals(LayoutType.BOARD, config.layout)
        assertFalse(config.filter.isActive)
        assertEquals(TaskSort.DEFAULT, config.sort)
        assertEquals(GroupBy.NONE, config.group)
        assertEquals(ViewConfig.DEFAULT_VISIBLE, config.visible)
    }

    @Test
    fun aProjectKeepsAtLeastOneView() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val only = savedViewRepository.ensureView(project.id)

        assertTrue(runCatching { savedViewRepository.deleteView(only.id) }.isFailure)
        assertEquals(1, savedViewRepository.observeViews(project.id).first().size)

        val second = savedViewRepository.createView(project.id, "Second")
        savedViewRepository.deleteView(second.id)

        assertEquals(
            listOf(only.id),
            savedViewRepository.observeViews(project.id).first().map { it.id },
        )
        assertEquals(only.id, savedViewRepository.ensureView(project.id).id)
    }

    @Test
    fun theWorkspaceKeepsItsOwnViewsBesideProjectViews() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val projectView = savedViewRepository.ensureView(project.id)

        val first = savedViewRepository.ensureWorkspaceView(workspaceId)
        val again = savedViewRepository.ensureWorkspaceView(workspaceId)

        assertEquals(first.id, again.id)
        assertNull(again.projectId)
        // The flat list names its own view, so its heading reads "All tasks"
        // rather than borrowing the name a project's task list uses.
        assertEquals("All tasks", first.name)
        assertEquals("Tasks", projectView.name)
        assertEquals(
            listOf(first.id),
            savedViewRepository.observeWorkspaceViews(workspaceId).first().map { it.id },
        )
        assertEquals(projectView.id, savedViewRepository.ensureView(project.id).id)

        savedViewRepository.setFilter(
            first.id,
            TaskFilter(priorities = setOf(Priority.HIGH), due = DueFilter.OVERDUE),
        )
        val variation = savedViewRepository.createWorkspaceView(workspaceId, "  Late work  ")
        assertEquals("Late work", variation.name)
        assertEquals(variation.id, savedViewRepository.ensureWorkspaceView(workspaceId).id)
        assertEquals(
            TaskFilter(priorities = setOf(Priority.HIGH), due = DueFilter.OVERDUE),
            ViewConfigCodec.decode(variation.configJson).filter,
        )

        savedViewRepository.selectWorkspaceView(workspaceId, first.id)
        assertEquals(first.id, savedViewRepository.ensureWorkspaceView(workspaceId).id)

        assertTrue(runCatching { savedViewRepository.deleteView(first.id) }.isSuccess)
        assertEquals(
            listOf(variation.id),
            savedViewRepository.observeWorkspaceViews(workspaceId).first().map { it.id },
        )
        assertEquals(variation.id, savedViewRepository.ensureWorkspaceView(workspaceId).id)
        assertEquals(projectView.id, savedViewRepository.ensureView(project.id).id)
    }

    @Test
    fun theInboxKeepsTheSubjectOfEachChange() = runBlocking {
        val project = projectRepository.createProject(workspaceId, "Launch")
        val statuses = projectRepository.observeStatuses(project.id).first()
        val task = taskRepository.createTask(project.id, statuses.first().id, "Write the brief")
        taskRepository.completeTask(task.id, statuses.last().id)
        projectRepository.archiveProject(project.id)

        val events = activityRepository.observeRecent(workspaceId).first()

        assertEquals(
            listOf(
                ActivityEventType.ARCHIVED,
                ActivityEventType.COMPLETED,
                ActivityEventType.CREATED,
                ActivityEventType.CREATED,
            ),
            events.map { it.type },
        )
        assertEquals(
            listOf("Launch", "Write the brief", "Write the brief", "Launch"),
            events.map { it.subject },
        )
        assertEquals(
            listOf(
                ActivityRecorder.ENTITY_PROJECT,
                ActivityRecorder.ENTITY_TASK,
                ActivityRecorder.ENTITY_TASK,
                ActivityRecorder.ENTITY_PROJECT,
            ),
            events.map { it.entityType },
        )
    }

    private companion object {
        val DEFAULT_STATUSES = listOf(
            DefaultStatus("Backlog", StatusCategory.NOT_STARTED),
            DefaultStatus("To do", StatusCategory.NOT_STARTED),
            DefaultStatus("In progress", StatusCategory.ACTIVE),
            DefaultStatus("Blocked", StatusCategory.ACTIVE),
            DefaultStatus("In review", StatusCategory.ACTIVE),
            DefaultStatus("Done", StatusCategory.DONE),
        )
    }
}
