package dev.reifold.app.feature.mytasks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.data.model.TaskSummary
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import dev.reifold.app.data.view.TaskSearch
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/**
 * Every open task across the personal workspace, soonest deadline first. The list
 * is a projection of the same stored tasks the projects read, so a task completed
 * here or there leaves and returns to both.
 *
 * The query filters in memory against the same stream, so typing narrows the list
 * without another database read and clearing it restores the full list.
 */
class MyTasksViewModel(
    private val workspaceRepository: WorkspaceRepository,
    private val taskRepository: TaskRepository,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val query: String = "",
        val tasks: List<TaskSummary> = emptyList(),
        val totalCount: Int = 0,
    ) {
        val searching: Boolean get() = query.isNotBlank()
    }

    private val query = MutableStateFlow("")

    @OptIn(ExperimentalCoroutinesApi::class)
    private val allTasks: Flow<List<TaskSummary>?> = workspaceRepository.observePersonalWorkspace()
        .flatMapLatest { workspace ->
            if (workspace == null) flowOf<List<TaskSummary>?>(null) else taskRepository.observeOpenTasks()
        }

    val state: StateFlow<UiState> = combine(allTasks, query) { tasks, text ->
        if (tasks == null) {
            UiState(query = text)
        } else {
            UiState(
                loading = false,
                query = text,
                tasks = TaskSearch.filter(tasks, text),
                totalCount = tasks.size,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(),
    )

    fun search(text: String) {
        query.value = text
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                MyTasksViewModel(
                    workspaceRepository = application.container.workspaceRepository,
                    taskRepository = application.container.taskRepository,
                )
            }
        }
    }
}
