package dev.reifold.app.feature.task

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.ActionRow
import dev.reifold.app.core.design.components.Choice
import dev.reifold.app.core.design.components.ChoiceRow
import dev.reifold.app.core.design.components.ConfirmDialog
import dev.reifold.app.core.design.components.DueDateDialog
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.MessageBanner
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.NameDialog
import dev.reifold.app.core.design.components.NoteRow
import dev.reifold.app.core.design.components.PropertyRow
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.TextDialog
import dev.reifold.app.core.design.components.TimeOfDayDialog
import dev.reifold.app.core.design.components.priorityLabel
import dev.reifold.app.core.design.formatDate
import dev.reifold.app.core.design.formatDateTime
import dev.reifold.app.core.design.formatTime
import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.repository.TaskRepository
import java.time.LocalDate
import java.time.LocalTime

/**
 * One task: its status, its priority, its deadline and its note. Every control
 * writes through the one task record, so the change shows in the project, on
 * Home and in My Tasks before the screen is left.
 */
@Composable
fun TaskDetailScreen(
    taskId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TaskViewModel = viewModel(
        key = taskId,
        factory = TaskViewModel.factory(taskId),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val deleted by viewModel.isDeleted.collectAsStateWithLifecycle()
    var renaming by rememberSaveable { mutableStateOf(false) }
    var noting by rememberSaveable { mutableStateOf(false) }
    var pickingDate by rememberSaveable { mutableStateOf(false) }
    var pickingPlan by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var confirmingArchive by rememberSaveable { mutableStateOf(false) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(deleted) {
        if (deleted) onBack()
    }

    val task = state.task
    val archived = task?.archivedAt != null
    val priorityLabels = Priority.entries.zip(
        listOf(
            priorityLabel(Priority.NONE),
            priorityLabel(Priority.LOW),
            priorityLabel(Priority.MEDIUM),
            priorityLabel(Priority.HIGH),
            priorityLabel(Priority.URGENT),
        ),
    ).toMap()

    ScreenColumn(
        title = when {
            task != null -> task.title
            state.missing -> stringResource(R.string.task_missing_title)
            else -> stringResource(R.string.task_loading)
        },
        supporting = when {
            state.projectName.isEmpty() -> null
            archived -> stringResource(R.string.task_supporting_archived, state.projectName)
            else -> state.projectName
        },
        onBack = onBack,
        modifier = modifier,
    ) {
        message?.let {
            MessageBanner(
                text = stringResource(
                    when (it) {
                        TaskViewModel.Message.UpdateFailed -> R.string.task_error_update
                        TaskViewModel.Message.ArchiveFailed -> R.string.task_error_archive
                        TaskViewModel.Message.RestoreFailed -> R.string.task_error_restore
                        TaskViewModel.Message.DeleteFailed -> R.string.task_error_delete
                    },
                ),
                onDismiss = viewModel::messageShown,
            )
        }

        when {
            state.loading -> Module(title = stringResource(R.string.task_detail_details)) {
                LoadingRow(stringResource(R.string.task_loading))
            }
            task == null -> Module(title = stringResource(R.string.task_detail_details)) {
                ModuleMessage(
                    title = stringResource(R.string.task_missing_title),
                    body = stringResource(R.string.task_missing_body),
                )
            }
            else -> {
                Module(
                    title = stringResource(R.string.task_detail_details),
                    action = {
                        TextButton(onClick = { renaming = true }) {
                            Text(stringResource(R.string.task_detail_rename))
                        }
                    },
                ) {
                    ChoiceRow(
                        label = stringResource(R.string.task_detail_status),
                        value = state.statusName,
                        options = state.statuses.map { status ->
                            Choice(
                                id = status.id,
                                label = status.name,
                                selected = status.id == task.statusId,
                            )
                        },
                        onSelect = viewModel::setStatus,
                    )
                    RowSeparator()
                    ChoiceRow(
                        label = stringResource(R.string.task_detail_priority),
                        value = priorityLabels.getValue(task.priority),
                        options = Priority.entries.map { priority ->
                            Choice(
                                id = priority.name,
                                label = priorityLabels.getValue(priority),
                                selected = priority == task.priority,
                            )
                        },
                        onSelect = { viewModel.setPriority(Priority.valueOf(it)) },
                    )
                    RowSeparator()
                    PropertyRow(
                        label = stringResource(R.string.task_detail_plan),
                        value = task.plannedDate?.let { formatDate(it) }
                            ?: stringResource(R.string.task_detail_plan_none),
                        onClick = { pickingPlan = true },
                    )
                    RowSeparator()
                    PropertyRow(
                        label = stringResource(R.string.task_detail_due),
                        value = task.dueDate?.let { formatDateTime(it, task.dueTime) }
                            ?: stringResource(R.string.task_detail_none),
                        onClick = { pickingDate = true },
                    )
                    if (task.dueDate != null) {
                        RowSeparator()
                        PropertyRow(
                            label = stringResource(R.string.task_detail_due_time),
                            value = task.dueTime?.let { formatTime(it) }
                                ?: stringResource(R.string.task_detail_none),
                            onClick = { pickingTime = true },
                        )
                    }
                }

                Module(title = stringResource(R.string.task_detail_notes)) {
                    NoteRow(
                        text = task.description ?: stringResource(R.string.task_detail_note_empty),
                        empty = task.description == null,
                        onClick = { noting = true },
                    )
                }

                Module(title = stringResource(R.string.task_manage)) {
                    if (archived) {
                        ModuleMessage(
                            title = stringResource(R.string.task_archived_title),
                            body = stringResource(R.string.task_archived_body),
                        )
                        RowSeparator()
                        ActionRow(
                            label = stringResource(R.string.task_restore),
                            onClick = { viewModel.setArchived(false) },
                        )
                    } else {
                        ActionRow(
                            label = stringResource(R.string.task_archive),
                            onClick = { confirmingArchive = true },
                        )
                    }
                    RowSeparator()
                    ActionRow(
                        label = stringResource(R.string.task_delete),
                        onClick = { confirmingDelete = true },
                    )
                }
            }
        }
    }

    if (renaming && task != null) {
        NameDialog(
            title = stringResource(R.string.task_detail_rename_title),
            label = stringResource(R.string.project_task_title),
            confirmLabel = stringResource(R.string.action_save),
            maxLength = TaskRepository.MAX_TITLE_LENGTH,
            onDismiss = { renaming = false },
            onConfirm = { title ->
                renaming = false
                viewModel.rename(title)
            },
            initialValue = task.title,
        )
    }

    if (noting && task != null) {
        TextDialog(
            title = stringResource(R.string.task_detail_note_title),
            label = stringResource(R.string.task_detail_note_label),
            confirmLabel = stringResource(R.string.action_save),
            initialValue = task.description.orEmpty(),
            maxLength = TaskRepository.MAX_DESCRIPTION_LENGTH,
            onDismiss = { noting = false },
            onConfirm = { note ->
                noting = false
                viewModel.setNote(note)
            },
        )
    }

    if (pickingDate && task != null) {
        DueDateDialog(
            initialDate = task.dueDate,
            onDismiss = { pickingDate = false },
            onConfirm = { date: LocalDate ->
                pickingDate = false
                viewModel.setDueDate(date)
            },
            onClear = {
                pickingDate = false
                viewModel.clearDueDate()
            },
        )
    }

    if (pickingPlan && task != null) {
        DueDateDialog(
            initialDate = task.plannedDate,
            onDismiss = { pickingPlan = false },
            onConfirm = { date: LocalDate ->
                pickingPlan = false
                viewModel.setPlannedDate(date)
            },
            onClear = {
                pickingPlan = false
                viewModel.setPlannedDate(null)
            },
        )
    }

    if (pickingTime && task != null) {
        TimeOfDayDialog(
            initialTime = task.dueTime,
            onDismiss = { pickingTime = false },
            onConfirm = { time: LocalTime ->
                pickingTime = false
                viewModel.setDueTime(time)
            },
            onClear = {
                pickingTime = false
                viewModel.setDueTime(null)
            },
        )
    }

    if (confirmingArchive) {
        ConfirmDialog(
            title = stringResource(R.string.task_archive_title),
            body = stringResource(R.string.task_archive_body),
            confirmLabel = stringResource(R.string.action_archive),
            onDismiss = { confirmingArchive = false },
            onConfirm = {
                confirmingArchive = false
                viewModel.setArchived(true)
            },
        )
    }

    if (confirmingDelete) {
        ConfirmDialog(
            title = stringResource(R.string.task_delete_title),
            body = stringResource(R.string.task_delete_body),
            confirmLabel = stringResource(R.string.task_delete),
            onDismiss = { confirmingDelete = false },
            onConfirm = {
                confirmingDelete = false
                viewModel.delete()
            },
        )
    }
}
