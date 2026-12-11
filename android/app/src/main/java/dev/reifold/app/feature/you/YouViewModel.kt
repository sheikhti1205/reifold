package dev.reifold.app.feature.you

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.data.repository.WorkspaceRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * The local profile is the workspace itself. There is no account, so the one
 * fact it can state is the name the workspace carries, which every screen's bar
 * reads from the same place.
 */
class YouViewModel(
    workspaceRepository: WorkspaceRepository,
) : ViewModel() {

    val workspaceName: StateFlow<String?> = workspaceRepository.observePersonalWorkspace()
        .map { it?.name }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null,
        )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                YouViewModel(
                    workspaceRepository = application.container.workspaceRepository,
                )
            }
        }
    }
}
