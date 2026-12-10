package dev.reifold.app.feature.work

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.core.model.ProjectColour
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.entity.ProjectEntity
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.model.ProjectSummary
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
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
 * The projects of the personal workspace. The list is a projection of the stored
 * projects, so a project created or archived anywhere appears here without a
 * refresh.
 */
class WorkViewModel(
    private val workspaceRepository: WorkspaceRepository,
    private val projectRepository: ProjectRepository,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val projects: List<ProjectSummary> = emptyList(),
        val archived: List<ProjectSummary> = emptyList(),
    )

    /** Failures that need a message. The wording belongs to the screen. */
    enum class Message {
        CreateFailed,
        UpdateFailed,
        ArchiveFailed,
        RestoreFailed,
        StatusFailed,
        StatusDeleteFailed,
    }

    private val messages = MutableStateFlow<Message?>(null)

    val message: StateFlow<Message?> = messages.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<UiState> = workspaceRepository.observePersonalWorkspace()
        .flatMapLatest { workspace ->
            if (workspace == null) {
                flowOf(UiState())
            } else {
                combine(
                    projectRepository.observeActiveSummaries(),
                    projectRepository.observeArchivedSummaries(),
                ) { active, archived ->
                    UiState(loading = false, projects = active, archived = archived)
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState(),
        )

    fun createProject(name: String) {
        viewModelScope.launch {
            try {
                val workspace = workspaceRepository.ensurePersonalWorkspace()
                projectRepository.createProject(workspace.id, name)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.CreateFailed
            }
        }
    }

    fun update(
        project: ProjectEntity,
        name: String,
        description: String?,
        colour: ProjectColour?,
        isStarred: Boolean,
    ) {
        viewModelScope.launch {
            try {
                projectRepository.updateProject(project, name, description, colour, isStarred)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.UpdateFailed
            }
        }
    }

    fun archive(projectId: String) {
        viewModelScope.launch {
            try {
                projectRepository.archiveProject(projectId)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.ArchiveFailed
            }
        }
    }

    fun restore(projectId: String) {
        viewModelScope.launch {
            try {
                projectRepository.restoreProject(projectId)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.RestoreFailed
            }
        }
    }

    /** The statuses of one project, in the order its board draws them. */
    fun statuses(projectId: String): Flow<List<ProjectStatusEntity>> =
        projectRepository.observeStatuses(projectId)

    fun updateStatus(statusId: String, name: String, colour: ProjectColour?) = statusChange {
        projectRepository.updateStatus(statusId, name, colour)
    }

    fun moveStatus(statusId: String, up: Boolean) = statusChange {
        projectRepository.moveStatus(statusId, up)
    }

    fun addStatus(projectId: String, name: String, category: StatusCategory, colour: ProjectColour?) =
        statusChange {
            projectRepository.addStatus(projectId, name, category, colour)
        }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            try {
                projectRepository.deleteStatus(statusId)
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.StatusDeleteFailed
            }
        }
    }

    private fun statusChange(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                messages.value = Message.StatusFailed
            }
        }
    }

    fun messageShown() {
        messages.value = null
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                WorkViewModel(
                    workspaceRepository = application.container.workspaceRepository,
                    projectRepository = application.container.projectRepository,
                )
            }
        }
    }
}
