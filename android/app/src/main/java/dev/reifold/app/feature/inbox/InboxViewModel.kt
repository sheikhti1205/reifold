package dev.reifold.app.feature.inbox

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.data.local.entity.ActivityEventEntity
import dev.reifold.app.data.repository.ActivityRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/**
 * What changed, newest first, split by the day it happened. The rows are the lines
 * the repositories wrote; nothing here reconstructs history from the current tasks.
 */
class InboxViewModel(
    private val workspaceRepository: WorkspaceRepository,
    private val activityRepository: ActivityRepository,
    private val zone: ZoneId = ZoneId.systemDefault(),
    private val today: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    data class Day(
        val date: LocalDate,
        val entries: List<ActivityEventEntity>,
    )

    data class UiState(
        val loading: Boolean = true,
        val days: List<Day> = emptyList(),
        val today: LocalDate = LocalDate.now(),
    )

    private val day = MutableStateFlow(today())

    /** Re-reads the date, so a screen left open overnight relabels its days. */
    fun refreshDay() {
        day.value = today()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<UiState> = workspaceRepository.observePersonalWorkspace()
        .flatMapLatest { workspace ->
            if (workspace == null) {
                flowOf(UiState())
            } else {
                val events = activityRepository.observeRecent(workspace.id)
                    .map { entries ->
                        entries
                            .groupBy { it.createdAt.atZone(zone).toLocalDate() }
                            .map { (date, dayEntries) -> Day(date, dayEntries) }
                    }
                combine(events, day) { days, currentDay ->
                    UiState(loading = false, days = days, today = currentDay)
                }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UiState(today = day.value),
        )

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                InboxViewModel(
                    workspaceRepository = application.container.workspaceRepository,
                    activityRepository = application.container.activityRepository,
                )
            }
        }
    }
}
