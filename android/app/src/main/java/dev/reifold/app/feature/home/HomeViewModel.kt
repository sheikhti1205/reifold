package dev.reifold.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.data.model.ProjectSummary
import dev.reifold.app.data.model.TaskSummary
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

/**
 * What today asks of the personal workspace: work that is already late, work due
 * or planned for this day, the week that follows, and the projects the work
 * belongs to with how much of each is finished. The day is the frame, so it is
 * resolved again when the screen is resumed instead of being fixed when the app
 * started.
 */
class HomeViewModel(
    private val workspaceRepository: WorkspaceRepository,
    private val taskRepository: TaskRepository,
    private val projectRepository: ProjectRepository,
    private val today: () -> LocalDate = { LocalDate.now() },
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val day: LocalDate = LocalDate.now(),
        val overdue: List<TaskSummary> = emptyList(),
        val today: List<TaskSummary> = emptyList(),
        val upcoming: List<TaskSummary> = emptyList(),
        val recentProjects: List<ProjectSummary> = emptyList(),
        val projectCount: Int = 0,
    )

    private val day = MutableStateFlow(today())
    private val firstState = UiState(day = day.value)

    /** Re-reads the date, so a screen left open overnight shows the current day. */
    fun refreshDay() {
        day.value = today()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<UiState> = combine(
        workspaceRepository.observePersonalWorkspace(),
        day,
    ) { workspace, date ->
        workspace to date
    }.flatMapLatest { (workspace, date) ->
        if (workspace == null) {
            flowOf(UiState(day = date))
        } else {
            combine(
                taskRepository.observeOverdue(date),
                taskRepository.observeForDay(date),
                taskRepository.observeUpcoming(date, date.plusDays(UPCOMING_DAYS)),
                projectRepository.observeActiveSummaries(),
            ) { overdue, todayTasks, upcoming, projects ->
                // Recent means most recently changed, so the projects a person
                // just worked in come first.
                val recent = projects.sortedByDescending { it.project.updatedAt }
                UiState(
                    loading = false,
                    day = date,
                    overdue = overdue,
                    today = todayTasks,
                    upcoming = upcoming,
                    recentProjects = recent.take(RECENT_PROJECTS),
                    projectCount = projects.size,
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = firstState,
    )

    companion object {
        /** How far the week module looks ahead, in days. */
        const val UPCOMING_DAYS = 7L

        /** How many projects the home summary lists. */
        const val RECENT_PROJECTS = 3

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val application = this[APPLICATION_KEY] as ReiFoldApplication
                HomeViewModel(
                    workspaceRepository = application.container.workspaceRepository,
                    taskRepository = application.container.taskRepository,
                    projectRepository = application.container.projectRepository,
                )
            }
        }
    }
}
