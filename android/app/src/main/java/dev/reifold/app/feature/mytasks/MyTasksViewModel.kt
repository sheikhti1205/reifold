package dev.reifold.app.feature.mytasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.data.local.entity.SavedViewEntity
import dev.reifold.app.data.model.TaskSummary
import dev.reifold.app.data.repository.SavedViewRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import dev.reifold.app.data.view.GroupBy
import dev.reifold.app.data.view.TaskFilter
import dev.reifold.app.data.view.TaskOrdering
import dev.reifold.app.data.view.TaskProperty
import dev.reifold.app.data.view.TaskSearch
import dev.reifold.app.data.view.TaskSort
import dev.reifold.app.data.view.ViewConfig
import dev.reifold.app.data.view.ViewConfigCodec
import java.time.LocalDate
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Every personal task in one list, read through the workspace's own saved view.
 * The view holds the filter, the order and the row details, so the list a person
 * leaves is the list they come back to, and a second view is the same tasks with
 * a different question asked.
 */
class MyTasksViewModel(
    private val workspaceRepository: WorkspaceRepository,
    private val taskRepository: TaskRepository,
    private val savedViewRepository: SavedViewRepository,
) : ViewModel() {

    /** A saved view the list can open with. */
    data class ViewChoice(val id: String, val name: String)

    data class UiState(
        val loading: Boolean = true,
        val query: String = "",
        val tasks: List<TaskSummary> = emptyList(),
        val totalCount: Int = 0,
        val filter: TaskFilter = TaskFilter(),
        val sort: TaskSort = TaskSort.DEFAULT,
        val visible: Set<TaskProperty> = ViewConfig.DEFAULT_VISIBLE,
        val viewId: String = "",
        val viewName: String = "",
        val views: List<ViewChoice> = emptyList(),
    ) {
        val searching: Boolean get() = query.isNotBlank()
        val filtered: Boolean get() = filter.isActive
    }

    enum class Message {
        ViewFailed,
        FilterFailed,
        PresentationFailed,
        ViewCreateFailed,
        ViewRenameFailed,
        ViewResetFailed,
        ViewDeleteFailed,
    }

    private val query = MutableStateFlow("")
    private val messages = MutableStateFlow<Message?>(null)

    val message: StateFlow<Message?> = messages.asStateFlow()

    init {
        // The first look creates the workspace's view, so the screen has a layout
        // to draw instead of inventing one.
        viewModelScope.launch {
            try {
                ensureView()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.ViewFailed
            }
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<UiState> = combine(
        workspaceRepository.observePersonalWorkspace(),
        query,
    ) { workspace, text ->
        workspace to text
    }.flatMapLatest { (workspace, text) ->
        if (workspace == null) {
            flowOf(UiState(query = text))
        } else {
            combine(
                taskRepository.observeOpenTasks(),
                savedViewRepository.observeWorkspaceViews(workspace.id),
            ) { tasks, views ->
                val view = views.firstOrNull { it.isDefault } ?: views.firstOrNull()
                val config = view?.let { ViewConfigCodec.decode(it.configJson) } ?: ViewConfig()
                val today = LocalDate.now()
                val matching = tasks.filter { config.filter.matches(it.task, today) }
                UiState(
                    loading = false,
                    query = text,
                    tasks = TaskOrdering.sort(TaskSearch.filter(matching, text), config.sort) {
                        it.task
                    },
                    totalCount = tasks.size,
                    filter = config.filter,
                    sort = config.sort,
                    visible = config.visible,
                    viewId = view?.id.orEmpty(),
                    viewName = view?.name.orEmpty(),
                    views = views.map { ViewChoice(id = it.id, name = it.name) },
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(),
    )

    fun search(text: String) {
        query.value = text
    }

    fun setFilter(filter: TaskFilter) = changeView(Message.FilterFailed) { view ->
        savedViewRepository.setFilter(view.id, filter)
    }

    /**
     * Sort, row details and grouping are written together, because the sheet
     * chooses them together and a half-saved view would redraw twice.
     */
    fun setPresentation(sort: TaskSort, group: GroupBy, visible: Set<TaskProperty>) =
        changeView(Message.PresentationFailed) { view ->
            savedViewRepository.setPresentation(
                viewId = view.id,
                sort = sort,
                group = group,
                visible = visible,
            )
        }

    /** A new view copies the one in use and becomes the one the list opens with. */
    fun createView(name: String) {
        viewModelScope.launch {
            try {
                val workspace = workspaceRepository.observePersonalWorkspace().first()
                    ?: return@launch
                savedViewRepository.createWorkspaceView(workspace.id, name)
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
                val workspace = workspaceRepository.observePersonalWorkspace().first()
                    ?: return@launch
                savedViewRepository.selectWorkspaceView(workspace.id, viewId)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.ViewFailed
            }
        }
    }

    fun renameView(name: String) = changeView(Message.ViewRenameFailed) { view ->
        savedViewRepository.renameView(view.id, name)
    }

    fun resetView() = changeView(Message.ViewResetFailed) { view ->
        savedViewRepository.resetView(view.id)
    }

    fun deleteView() = changeView(Message.ViewDeleteFailed) { view ->
        savedViewRepository.deleteView(view.id)
    }

    fun messageShown() {
        messages.value = null
    }

    private fun changeView(failure: Message, action: suspend (SavedViewEntity) -> Unit) {
        viewModelScope.launch {
            try {
                val view = ensureView() ?: return@launch
                action(view)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = failure
            }
        }
    }

    private suspend fun ensureView(): SavedViewEntity? {
        val workspace = workspaceRepository.observePersonalWorkspace().first() ?: return null
        return savedViewRepository.ensureWorkspaceView(workspace.id)
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                MyTasksViewModel(
                    workspaceRepository = application.container.workspaceRepository,
                    taskRepository = application.container.taskRepository,
                    savedViewRepository = application.container.savedViewRepository,
                )
            }
        }
    }
}
