package dev.reifold.app.feature.capture

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.data.local.entity.ProjectEntity
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.TaskRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * Quick capture asks for a title first and stores the task immediately in the
 * project the person chooses. Nothing else is required, because anything else can
 * be added later from the task itself.
 */
class QuickCaptureViewModel(
    private val projectRepository: ProjectRepository,
    private val taskRepository: TaskRepository,
) : ViewModel() {

    data class UiState(
        val projects: List<ProjectEntity> = emptyList(),
        val selectedProjectId: String? = null,
        val saving: Boolean = false,
        val failed: Boolean = false,
    ) {
        val selectedProjectName: String?
            get() = projects.firstOrNull { it.id == selectedProjectId }?.name
    }

    private val selection = MutableStateFlow<String?>(null)
    private val saving = MutableStateFlow(false)
    private val failed = MutableStateFlow(false)

    val state: StateFlow<UiState> = combine(
        projectRepository.observeActiveProjects(),
        selection,
        saving,
        failed,
    ) { projects, chosen, isSaving, hasFailed ->
        UiState(
            projects = projects,
            selectedProjectId = chosen?.takeIf { id -> projects.any { it.id == id } }
                ?: projects.firstOrNull()?.id,
            saving = isSaving,
            failed = hasFailed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UiState(),
    )

    fun selectProject(projectId: String) {
        selection.value = projectId
        failed.value = false
    }

    fun capture(title: String, note: String?, onSaved: () -> Unit) {
        val projectId = state.value.selectedProjectId ?: return
        if (saving.value) return
        viewModelScope.launch {
            saving.value = true
            failed.value = false
            try {
                val status = projectRepository.firstOpenStatus(projectId)
                if (status == null) {
                    failed.value = true
                    return@launch
                }
                taskRepository.createTask(
                    projectId = projectId,
                    statusId = status.id,
                    title = title,
                    description = note,
                )
                onSaved()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                failed.value = true
            } finally {
                saving.value = false
            }
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                QuickCaptureViewModel(
                    projectRepository = application.container.projectRepository,
                    taskRepository = application.container.taskRepository,
                )
            }
        }
    }
}
