package dev.reifold.app.feature.project

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.local.entity.SavedViewEntity
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.SavedViewRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.view.GroupBy
import dev.reifold.app.data.view.TaskFilter
import dev.reifold.app.data.view.TaskGroupKey
import dev.reifold.app.data.view.TaskOrdering
import dev.reifold.app.data.view.TaskProperty
import dev.reifold.app.data.view.TaskSort
import dev.reifold.app.data.view.ViewConfig
import dev.reifold.app.data.view.ViewConfigCodec
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * One project: its name, its tasks, and the layout its view is drawn in. Completion
 * moves a task to the project's done status and remembers where it came from, so
 * reopening puts it back there instead of guessing.
 */
class ProjectViewModel(
    private val projectId: String,
    private val projectRepository: ProjectRepository,
    private val taskRepository: TaskRepository,
    private val savedViewRepository: SavedViewRepository,
) : ViewModel() {

    data class TaskRow(
        val task: TaskEntity,
        val statusName: String,
    )

    /** One status the view can be limited to. */
    data class StatusOption(val id: String, val name: String)

    /** One status column of the board, in the order the project lists its statuses. */
    data class BoardColumn(
        val id: String,
        val name: String,
        val rows: List<TaskRow>,
        /** A finished column collects completed work; new work goes to an open one. */
        val canAdd: Boolean,
    )

    /** A section of the grouped list: what it is, and the rows inside it. */
    data class TaskGroup(
        val key: TaskGroupKey,
        val rows: List<TaskRow>,
    )

    /** A saved view the project can open with. */
    data class ViewChoice(val id: String, val name: String)

    data class UiState(
        val loading: Boolean = true,
        val name: String = "",
        val description: String? = null,
        val viewId: String = "",
        val viewName: String = "",
        val views: List<ViewChoice> = emptyList(),
        val layout: LayoutType = LayoutType.LIST,
        val tasks: List<TaskRow> = emptyList(),
        val totalTasks: Int = 0,
        val columns: List<BoardColumn> = emptyList(),
        val groups: List<TaskGroup> = emptyList(),
        val archived: List<TaskRow> = emptyList(),
        val deleted: List<TaskRow> = emptyList(),
        val filter: TaskFilter = TaskFilter(),
        val sort: TaskSort = TaskSort.DEFAULT,
        val groupBy: GroupBy = GroupBy.NONE,
        val visible: Set<TaskProperty> = ViewConfig.DEFAULT_VISIBLE,
        val statusOptions: List<StatusOption> = emptyList(),
        val canAddTask: Boolean = false,
    )

    enum class Message {
        CreateFailed,
        UpdateFailed,
        ViewFailed,
        FilterFailed,
        PresentationFailed,
        DeleteFailed,
        ViewCreateFailed,
        ViewRenameFailed,
        ViewResetFailed,
        ViewDeleteFailed,
        MoveFailed,
    }

    private val messages = MutableStateFlow<Message?>(null)
    private val statuses: StateFlow<List<ProjectStatusEntity>> = projectRepository
        .observeStatuses(projectId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    private val views: StateFlow<List<SavedViewEntity>> = savedViewRepository
        .observeViews(projectId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /**
     * The two lists that leave the project's active tasks. They arrive as one
     * flow so the state combine below stays under the typed overloads.
     */
    private val removed: StateFlow<Pair<List<TaskEntity>, List<TaskEntity>>> = combine(
        taskRepository.observeArchivedTasks(projectId),
        taskRepository.observeDeletedTasks(projectId),
    ) { archivedTasks, deletedTasks ->
        archivedTasks to deletedTasks
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.Eagerly,
        initialValue = emptyList<TaskEntity>() to emptyList(),
    )

    val message: StateFlow<Message?> = messages.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                savedViewRepository.ensureView(projectId)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.ViewFailed
            }
        }
    }

    val state: StateFlow<UiState> = combine(
        projectRepository.observeProject(projectId),
        taskRepository.observeTasks(projectId),
        removed,
        statuses,
        views,
    ) { project, tasks, removedTasks, statusList, viewList ->
        val (archivedTasks, deletedTasks) = removedTasks
        val names = statusList.associate { it.id to it.name }
        val view = viewList.firstOrNull { it.isDefault } ?: viewList.firstOrNull()
        val config = view?.let { ViewConfigCodec.decode(it.configJson) } ?: ViewConfig()
        // A status can be deleted after a view was filtered to it. The view keeps
        // its other conditions and stops naming a column the board no longer has.
        val filter = config.filter.keepingStatuses(names.keys)
        val today = LocalDate.now()
        val allRows = tasks.map { task ->
            TaskRow(task = task, statusName = names[task.statusId].orEmpty())
        }
        val rows = allRows.filter { filter.matches(it.task, today) }
        val ordered = TaskOrdering.sort(rows, config.sort) { it.task }
        val byStatus = ordered.groupBy { it.task.statusId }
        val visibleStatuses = if (filter.statusIds.isEmpty()) {
            statusList
        } else {
            statusList.filter { it.id in filter.statusIds }
        }
        val groups = TaskOrdering.group(
            items = ordered,
            groupBy = config.group,
            statusOrder = statusList.map { it.id },
            today = today,
        ) { it.task }
        UiState(
            loading = false,
            name = project?.name.orEmpty(),
            description = project?.description,
            viewId = view?.id.orEmpty(),
            viewName = view?.name.orEmpty(),
            views = viewList.map { ViewChoice(id = it.id, name = it.name) },
            layout = view?.layoutType ?: config.layout,
            tasks = ordered,
            totalTasks = allRows.size,
            columns = visibleStatuses.map { status ->
                BoardColumn(
                    id = status.id,
                    name = status.name,
                    rows = byStatus[status.id].orEmpty(),
                    canAdd = status.category != StatusCategory.DONE,
                )
            },
            groups = groups.map { (key, groupRows) -> TaskGroup(key = key, rows = groupRows) },
            archived = archivedTasks.map { task ->
                TaskRow(task = task, statusName = names[task.statusId].orEmpty())
            },
            deleted = deletedTasks.map { task ->
                TaskRow(task = task, statusName = names[task.statusId].orEmpty())
            },
            filter = filter,
            sort = config.sort,
            groupBy = config.group,
            visible = config.visible,
            statusOptions = statusList.map { StatusOption(id = it.id, name = it.name) },
            canAddTask = statusList.any { it.category != StatusCategory.DONE },
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(),
    )

    /**
     * Add a task, into [statusId] when the caller named one and into the project's
     * first open status otherwise. A finished status is never chosen for new work.
     */
    fun addTask(title: String, dueDate: LocalDate?, statusId: String? = null) {
        val statusList = statuses.value
        val open = statusList.firstOrNull { it.category != StatusCategory.DONE }
        val target = statusId?.let { id -> statusList.firstOrNull { it.id == id } } ?: open ?: return
        if (target.category == StatusCategory.DONE) return
        viewModelScope.launch {
            try {
                taskRepository.createTask(
                    projectId = projectId,
                    statusId = target.id,
                    title = title,
                    dueDate = dueDate,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.CreateFailed
            }
        }
    }

    fun toggle(task: TaskEntity) {
        viewModelScope.launch {
            try {
                val statusList = statuses.value
                if (task.completedAt == null) {
                    val done = statusList.lastOrNull { it.category == StatusCategory.DONE }
                        ?: throw IllegalStateException("The project has no done status")
                    taskRepository.completeTask(task.id, done.id)
                } else {
                    val fallback = statusList
                        .firstOrNull { it.category != StatusCategory.DONE }
                        ?: throw IllegalStateException("The project has no status for new work")
                    taskRepository.reopenTask(task.id, fallback.id)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.UpdateFailed
            }
        }
    }

    /**
     * A board card takes the status chosen in the move sheet. The repository
     * writes the status and the new manual position together, so the card lands
     * at the end of its new column instead of jumping next to an old neighbour.
     */
    fun moveTask(taskId: String, statusId: String) {
        viewModelScope.launch {
            try {
                taskRepository.moveToStatus(taskId, statusId)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.MoveFailed
            }
        }
    }

    fun setLayout(layout: LayoutType) {
        viewModelScope.launch {
            try {
                val view = savedViewRepository.ensureView(projectId)
                savedViewRepository.setLayout(view.id, layout)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.ViewFailed
            }
        }
    }

    fun setFilter(filter: TaskFilter) {
        viewModelScope.launch {
            try {
                val view = savedViewRepository.ensureView(projectId)
                savedViewRepository.setFilter(view.id, filter)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.FilterFailed
            }
        }
    }

    /**
     * Sort, grouping and visible properties are saved together, because they are
     * chosen together in one sheet and a half-saved view would redraw twice.
     */
    fun setPresentation(sort: TaskSort, group: GroupBy, visible: Set<TaskProperty>) {
        viewModelScope.launch {
            try {
                val view = savedViewRepository.ensureView(projectId)
                savedViewRepository.setPresentation(
                    viewId = view.id,
                    sort = sort,
                    group = group,
                    visible = visible,
                )
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.PresentationFailed
            }
        }
    }

    fun messageShown() {
        messages.value = null
    }

    /** A new view copies the one in use and becomes the one the project opens with. */
    fun createView(name: String) {
        viewModelScope.launch {
            try {
                savedViewRepository.createView(projectId, name)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.ViewCreateFailed
            }
        }
    }

    fun selectView(viewId: String) {
        viewModelScope.launch {
            try {
                savedViewRepository.selectView(projectId, viewId)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.ViewFailed
            }
        }
    }

    fun renameView(name: String) {
        viewModelScope.launch {
            try {
                val view = savedViewRepository.ensureView(projectId)
                savedViewRepository.renameView(view.id, name)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.ViewRenameFailed
            }
        }
    }

    fun resetView() {
        viewModelScope.launch {
            try {
                val view = savedViewRepository.ensureView(projectId)
                savedViewRepository.resetView(view.id)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.ViewResetFailed
            }
        }
    }

    fun deleteView() {
        viewModelScope.launch {
            try {
                val view = savedViewRepository.ensureView(projectId)
                savedViewRepository.deleteView(view.id)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.ViewDeleteFailed
            }
        }
    }

    /** Moves a task to the project's trash. It leaves every list until restored. */
    fun deleteTask(task: TaskEntity) = changeTask { taskRepository.deleteTask(task.id) }

    /** Returns a trashed task to where it was before it was deleted. */
    fun restoreDeleted(task: TaskEntity) = changeTask { taskRepository.restoreDeletedTask(task.id) }

    /** Removes a trashed task for good, after the screen confirmed it. */
    fun purgeDeleted(task: TaskEntity) = changeTask { taskRepository.purgeTask(task.id) }

    private fun changeTask(change: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                change()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.DeleteFailed
            }
        }
    }

    companion object {
        fun factory(projectId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                ProjectViewModel(
                    projectId = projectId,
                    projectRepository = application.container.projectRepository,
                    taskRepository = application.container.taskRepository,
                    savedViewRepository = application.container.savedViewRepository,
                )
            }
        }
    }
}
