package dev.reifold.app.feature.task

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.TaskRepository
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * One task and everything the detail screen can change about it. The task, its
 * project and the project's statuses are read from the store on every change, so
 * the screen never holds a copy that can drift from another view.
 */
class TaskViewModel(
    private val taskId: String,
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val missing: Boolean = false,
        val task: TaskEntity? = null,
        val projectName: String = "",
        val statuses: List<ProjectStatusEntity> = emptyList(),
    ) {
        val statusName: String
            get() = statuses.firstOrNull { it.id == task?.statusId }?.name.orEmpty()
    }

    enum class Message { UpdateFailed, ArchiveFailed, RestoreFailed, DeleteFailed }

    private val messages = MutableStateFlow<Message?>(null)

    /** Set once the task is in the trash, so the screen can leave before it empties. */
    private val deleted = MutableStateFlow(false)

    val message: StateFlow<Message?> = messages.asStateFlow()
    val isDeleted: StateFlow<Boolean> = deleted.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<UiState> = taskRepository.observeTask(taskId)
        .flatMapLatest { task ->
            if (task == null) {
                flowOf(UiState(loading = false, missing = true))
            } else {
                combine(
                    projectRepository.observeProject(task.projectId),
                    projectRepository.observeStatuses(task.projectId),
                ) { project, statuses ->
                    UiState(
                        loading = false,
                        task = task,
                        projectName = project?.name.orEmpty(),
                        statuses = statuses,
                    )
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState(),
        )

    fun rename(title: String) = update { taskRepository.renameTask(taskId, title) }

    fun setNote(note: String) = update { taskRepository.setDescription(taskId, note) }

    fun setStatus(statusId: String) = update { taskRepository.moveToStatus(taskId, statusId) }

    fun setPriority(priority: Priority) = update { taskRepository.setPriority(taskId, priority) }

    fun setDueDate(dueDate: LocalDate?) = update { taskRepository.setDueDate(taskId, dueDate) }

    fun setDueTime(time: LocalTime?) = update {
        taskRepository.setDueTime(
            taskId = taskId,
            dueTime = time,
            timeZoneId = time?.let { ZoneId.systemDefault().id },
        )
    }

    fun setPlannedDate(date: LocalDate?) = update { taskRepository.setPlannedDate(taskId, date) }

    fun clearDueDate() = update { taskRepository.clearDueDate(taskId) }

    fun setArchived(archived: Boolean) = update(
        failure = if (archived) Message.ArchiveFailed else Message.RestoreFailed,
    ) {
        if (archived) {
            taskRepository.archiveTask(taskId)
        } else {
            taskRepository.restoreTask(taskId)
        }
    }

    fun messageShown() {
        messages.value = null
    }

    /** Moves the task to its project's trash, then lets the screen close. */
    fun delete() {
        viewModelScope.launch {
            try {
                taskRepository.deleteTask(taskId)
                deleted.value = true
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.DeleteFailed
            }
        }
    }

    private fun update(
        failure: Message = Message.UpdateFailed,
        change: suspend () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                change()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = failure
            }
        }
    }

    companion object {
        fun factory(taskId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                TaskViewModel(
                    taskId = taskId,
                    taskRepository = application.container.taskRepository,
                    projectRepository = application.container.projectRepository,
                )
            }
        }
    }
}
