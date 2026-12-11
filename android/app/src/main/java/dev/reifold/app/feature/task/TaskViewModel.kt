package dev.reifold.app.feature.task

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.reifold.app.ReiFoldApplication
import dev.reifold.app.core.model.CustomFieldType
import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.local.entity.ChecklistItemEntity
import dev.reifold.app.data.local.entity.CustomFieldDefinitionEntity
import dev.reifold.app.data.local.entity.CustomFieldValueEntity
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.local.entity.TagEntity
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.repository.ChecklistRepository
import dev.reifold.app.data.repository.CustomFieldRepository
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.ReminderRepository
import dev.reifold.app.data.repository.TagRepository
import dev.reifold.app.data.repository.TaskRepository
import java.time.Instant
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
    private val reminders: ReminderRepository,
    private val tags: TagRepository,
    private val customFields: CustomFieldRepository,
    private val checklist: ChecklistRepository,
) : ViewModel() {

    data class UiState(
        val loading: Boolean = true,
        val missing: Boolean = false,
        val task: TaskEntity? = null,
        val projectName: String = "",
        val statuses: List<ProjectStatusEntity> = emptyList(),
        val reminder: Instant? = null,
        val tags: List<TagEntity> = emptyList(),
        val allTags: List<TagEntity> = emptyList(),
        val definitions: List<CustomFieldDefinitionEntity> = emptyList(),
        val values: List<CustomFieldValueEntity> = emptyList(),
        val checklist: List<ChecklistItemEntity> = emptyList(),
    ) {
        val statusName: String
            get() = statuses.firstOrNull { it.id == task?.statusId }?.name.orEmpty()

        /** The value a task holds for one property, or null when it holds none. */
        fun valueOf(definitionId: String): CustomFieldValueEntity? =
            values.firstOrNull { it.fieldDefinitionId == definitionId }
    }

    enum class Message {
        UpdateFailed,
        ArchiveFailed,
        RestoreFailed,
        DeleteFailed,
        ReminderFailed,
        ReminderBlocked,
        TagFailed,
        FieldFailed,
        ChecklistFailed,
    }

    /** Everything read once per task change, before the properties join in. */
    private data class TaskFacts(
        val projectName: String,
        val statuses: List<ProjectStatusEntity>,
        val reminder: Instant?,
        val tags: List<TagEntity>,
        val allTags: List<TagEntity>,
    )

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
                    combine(
                        projectRepository.observeProject(task.projectId),
                        projectRepository.observeStatuses(task.projectId),
                        reminders.observePending(task.id),
                        tags.observeTaskTags(task.id),
                        tags.observeTags(task.workspaceId),
                    ) { project, statuses, reminder, taskTags, allTags ->
                        TaskFacts(
                            projectName = project?.name.orEmpty(),
                            statuses = statuses,
                            reminder = reminder?.triggerAt,
                            tags = taskTags,
                            allTags = allTags,
                        )
                    },
                    customFields.observeDefinitions(task.projectId),
                    customFields.observeValues(task.id),
                    checklist.observe(task.id),
                ) { facts, definitions, values, steps ->
                    UiState(
                        loading = false,
                        task = task,
                        projectName = facts.projectName,
                        statuses = facts.statuses,
                        reminder = facts.reminder,
                        tags = facts.tags,
                        allTags = facts.allTags,
                        definitions = definitions,
                        values = values,
                        checklist = steps,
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

    fun setStartDate(date: LocalDate?) = update { taskRepository.setStartDate(taskId, date) }

    fun clearDueDate() = update { taskRepository.clearDueDate(taskId) }

    /**
     * One reminder per task. A moment in the future replaces the one already set;
     * clearing it takes the arrangement out of the system's hands too.
     */
    fun setReminder(at: Instant?) = update(failure = Message.ReminderFailed) {
        val task = taskRepository.findTask(taskId) ?: return@update
        if (at == null) {
            reminders.cancel(taskId, task.title, task.workspaceId)
        } else {
            reminders.schedule(taskId, at, task.title, task.workspaceId)
        }
    }

    fun reminderBlocked() {
        messages.value = Message.ReminderBlocked
    }

    fun attachTag(name: String) = update(failure = Message.TagFailed) {
        tags.attach(taskId, name)
    }

    fun detachTag(tagId: String) = update(failure = Message.TagFailed) {
        tags.detach(taskId, tagId)
    }

    fun setFieldText(definitionId: String, text: String?) = update(failure = Message.FieldFailed) {
        customFields.setText(taskId, definitionId, text)
    }

    fun setFieldNumber(definitionId: String, number: Double?) = update(failure = Message.FieldFailed) {
        customFields.setNumber(taskId, definitionId, number)
    }

    fun setFieldDate(definitionId: String, date: LocalDate?) = update(failure = Message.FieldFailed) {
        customFields.setDate(taskId, definitionId, date)
    }

    fun setFieldCheckbox(definitionId: String, checked: Boolean?) = update(failure = Message.FieldFailed) {
        customFields.setCheckbox(taskId, definitionId, checked)
    }

    fun setFieldUrl(definitionId: String, url: String?) = update(failure = Message.FieldFailed) {
        customFields.setUrl(taskId, definitionId, url)
    }

    fun setFieldSelection(definitionId: String, selected: Set<String>) = update(failure = Message.FieldFailed) {
        customFields.setSelection(taskId, definitionId, selected)
    }

    fun clearField(definitionId: String) = update(failure = Message.FieldFailed) {
        customFields.clear(taskId, definitionId)
    }

    /**
     * A property belongs to the project, not to the task that happened to name it,
     * so it is created against the project the task is in.
     */
    fun createField(name: String, type: CustomFieldType, options: List<String>) =
        update(failure = Message.FieldFailed) {
            val projectId = state.value.task?.projectId
                ?: throw IllegalStateException("The task is not loaded")
            customFields.createDefinition(projectId, name, type, options)
        }

    fun deleteField(definitionId: String) = update(failure = Message.FieldFailed) {
        customFields.deleteDefinition(definitionId)
    }

    fun addChecklistItem(title: String) = update(failure = Message.ChecklistFailed) {
        checklist.add(taskId, title)
    }

    fun setChecklistItemComplete(itemId: String, complete: Boolean) =
        update(failure = Message.ChecklistFailed) {
            checklist.setComplete(itemId, complete)
        }

    fun deleteChecklistItem(itemId: String) = update(failure = Message.ChecklistFailed) {
        checklist.delete(itemId)
    }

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
                    reminders = application.container.reminderRepository,
                    tags = application.container.tagRepository,
                    customFields = application.container.customFieldRepository,
                    checklist = application.container.checklistRepository,
                )
            }
        }
    }
}
