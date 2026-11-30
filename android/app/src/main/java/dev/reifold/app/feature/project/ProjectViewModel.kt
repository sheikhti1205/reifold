package dev.reifold.app.feature.project

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.TaskRepository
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
 * One project: its name and its tasks. Completion moves a task to the project's
 * done status and remembers where it came from, so reopening puts it back there
 * instead of guessing.
 */
class ProjectViewModel(
    private val projectId: String,
    private val projectRepository: ProjectRepository,
    private val taskRepository: TaskRepository,
) : ViewModel() {

    data class TaskRow(
        val task: TaskEntity,
        val statusName: String,
    )

    data class UiState(
        val loading: Boolean = true,
        val name: String = "",
        val tasks: List<TaskRow> = emptyList(),
        val archived: List<TaskRow> = emptyList(),
        val canAddTask: Boolean = false,
    )

    enum class Message { CreateFailed, UpdateFailed }

    private val messages = MutableStateFlow<Message?>(null)
    private val statuses: StateFlow<List<ProjectStatusEntity>> = projectRepository
        .observeStatuses(projectId)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val message: StateFlow<Message?> = messages.asStateFlow()

    val state: StateFlow<UiState> = combine(
        projectRepository.observeProject(projectId),
        taskRepository.observeTasks(projectId),
        taskRepository.observeArchivedTasks(projectId),
        statuses,
    ) { project, tasks, archivedTasks, statusList ->
        val names = statusList.associate { it.id to it.name }
        UiState(
            loading = false,
            name = project?.name.orEmpty(),
            tasks = tasks.map { task ->
                TaskRow(task = task, statusName = names[task.statusId].orEmpty())
            },
            archived = archivedTasks.map { task ->
                TaskRow(task = task, statusName = names[task.statusId].orEmpty())
            },
            canAddTask = statusList.isNotEmpty(),
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(),
    )

    fun addTask(title: String, dueDate: LocalDate?) {
        val statusId = statuses.value.firstOrNull()?.id ?: return
        viewModelScope.launch {
            try {
                taskRepository.createTask(
                    projectId = projectId,
                    statusId = statusId,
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
                    val fallback = statusList.firstOrNull { it.category == StatusCategory.NOT_STARTED }
                        ?: statusList.first()
                    taskRepository.reopenTask(task.id, fallback.id)
                }
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.UpdateFailed
            }
        }
    }

    fun messageShown() {
        messages.value = null
    }

    companion object {
        fun factory(projectId: String): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                ProjectViewModel(
                    projectId = projectId,
                    projectRepository = application.container.projectRepository,
                    taskRepository = application.container.taskRepository,
                )
            }
        }
    }
}
