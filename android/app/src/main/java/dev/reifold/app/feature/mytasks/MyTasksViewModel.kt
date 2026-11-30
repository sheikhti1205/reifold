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
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * Every open task across the personal workspace, soonest deadline first. The list
 * is a projection of the same stored tasks the projects read, so a task completed
 * here or there leaves and returns to both.
 */
class MyTasksViewModel(
    private val workspaceRepository: WorkspaceRepository,
    private val taskRepository: TaskRepository,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val tasks: List<TaskSummary> = emptyList(),
    )

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<UiState> = workspaceRepository.observePersonalWorkspace()
        .flatMapLatest { workspace ->
            if (workspace == null) {
                flowOf(UiState())
            } else {
                taskRepository.observeOpenTasks().map { tasks ->
                    UiState(loading = false, tasks = tasks)
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState(),
        )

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
