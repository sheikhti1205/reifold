package dev.reifold.app.feature.task

import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import dev.reifold.app.R
import dev.reifold.app.core.design.components.ActionRow
import dev.reifold.app.core.design.components.ChecklistRow
import dev.reifold.app.core.design.components.Choice
import dev.reifold.app.core.design.components.ChoiceRow
import dev.reifold.app.core.design.components.ConfirmDialog
import dev.reifold.app.core.design.components.DueDateDialog
import dev.reifold.app.core.design.components.FieldInput
import dev.reifold.app.core.design.components.FieldValueDialog
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.MessageBanner
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.MultiSelectFieldDialog
import dev.reifold.app.core.design.components.NameDialog
import dev.reifold.app.core.design.components.NewFieldDialog
import dev.reifold.app.core.design.components.NoteRow
import dev.reifold.app.core.design.components.PropertiesSheet
import dev.reifold.app.core.design.components.PropertyRow
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.TextDialog
import dev.reifold.app.core.design.components.TimeOfDayDialog
import dev.reifold.app.core.design.components.TagDialog
import dev.reifold.app.core.design.components.decodeFieldChoices
import dev.reifold.app.core.design.components.fieldNumberForEdit
import dev.reifold.app.core.design.components.fieldValueText
import dev.reifold.app.core.design.components.priorityLabel
import dev.reifold.app.core.design.formatDate
import dev.reifold.app.core.design.formatDateTime
import dev.reifold.app.core.design.formatTime
import dev.reifold.app.core.model.CustomFieldType
import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.model.CustomFieldOptions
import dev.reifold.app.data.repository.ChecklistRepository
import dev.reifold.app.data.repository.CustomFieldRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.reminder.Notifications
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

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
    var pickingStart by rememberSaveable { mutableStateOf(false) }
    var pickingTime by rememberSaveable { mutableStateOf(false) }
    var pickingReminderDate by rememberSaveable { mutableStateOf(false) }
    var pickingReminderTime by rememberSaveable { mutableStateOf(false) }
    var reminderDay by rememberSaveable { mutableStateOf<String?>(null) }
    var tagging by rememberSaveable { mutableStateOf(false) }
    var managingFields by rememberSaveable { mutableStateOf(false) }
    var addingField by rememberSaveable { mutableStateOf(false) }
    var deletingFieldId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingFieldId by rememberSaveable { mutableStateOf<String?>(null) }
    var addingChecklistItem by rememberSaveable { mutableStateOf(false) }

    val context = LocalContext.current
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) pickingReminderDate = true else viewModel.reminderBlocked()
    }

    /**
     * A reminder that cannot be posted is not saved either: the person is told
     * now, rather than trusting a reminder the system will never show.
     */
    val startReminder: () -> Unit = {
        val granted = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS,
            ) == PackageManager.PERMISSION_GRANTED
        when {
            Notifications.allowed(context) -> pickingReminderDate = true
            !granted -> notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> viewModel.reminderBlocked()
        }
    }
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
                        TaskViewModel.Message.ReminderFailed -> R.string.task_error_reminder
                        TaskViewModel.Message.ReminderBlocked -> R.string.task_reminder_blocked
                        TaskViewModel.Message.TagFailed -> R.string.task_error_tag
                        TaskViewModel.Message.FieldFailed -> R.string.task_error_field
                        TaskViewModel.Message.ChecklistFailed -> R.string.task_error_checklist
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
                        label = stringResource(R.string.task_detail_start),
                        value = task.startDate?.let { formatDate(it) }
                            ?: stringResource(R.string.task_detail_none),
                        onClick = { pickingStart = true },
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
                    RowSeparator()
                    PropertyRow(
                        label = stringResource(R.string.task_detail_reminder),
                        value = state.reminder?.let { moment ->
                            val local = moment.atZone(ZoneId.systemDefault())
                            formatDateTime(local.toLocalDate(), local.toLocalTime())
                        } ?: stringResource(R.string.task_detail_none),
                        onClick = startReminder,
                    )
                    RowSeparator()
                    PropertyRow(
                        label = stringResource(R.string.task_detail_tags),
                        value = if (state.tags.isEmpty()) {
                            stringResource(R.string.task_tags_none)
                        } else {
                            state.tags.joinToString(", ") { it.name }
                        },
                        onClick = { tagging = true },
                    )
                }

                Module(title = stringResource(R.string.task_detail_notes)) {
                    NoteRow(
                        text = task.description ?: stringResource(R.string.task_detail_note_empty),
                        empty = task.description == null,
                        onClick = { noting = true },
                    )
                }

                Module(
                    title = stringResource(R.string.task_checklist),
                    action = {
                        TextButton(onClick = { addingChecklistItem = true }) {
                            Text(stringResource(R.string.task_checklist_add))
                        }
                    },
                ) {
                    if (state.checklist.isEmpty()) {
                        ModuleMessage(
                            title = stringResource(R.string.task_checklist_empty_title),
                            body = stringResource(R.string.task_checklist_empty_body),
                        )
                    } else {
                        state.checklist.forEachIndexed { index, item ->
                            if (index > 0) RowSeparator()
                            ChecklistRow(
                                title = item.title,
                                complete = item.isComplete,
                                onToggle = { complete ->
                                    viewModel.setChecklistItemComplete(item.id, complete)
                                },
                                onDelete = { viewModel.deleteChecklistItem(item.id) },
                            )
                        }
                    }
                }

                Module(
                    title = stringResource(R.string.task_fields),
                    action = {
                        TextButton(onClick = { managingFields = true }) {
                            Text(stringResource(R.string.task_fields_manage))
                        }
                    },
                ) {
                    if (state.definitions.isEmpty()) {
                        ModuleMessage(
                            title = stringResource(R.string.task_fields_empty_title),
                            body = stringResource(R.string.task_fields_empty_body),
                            action = {
                                TextButton(onClick = { addingField = true }) {
                                    Text(stringResource(R.string.task_fields_add))
                                }
                            },
                        )
                    } else {
                        state.definitions.forEachIndexed { index, definition ->
                            if (index > 0) RowSeparator()
                            val value = state.valueOf(definition.id)
                            when (definition.type) {
                                CustomFieldType.CHECKBOX -> ChoiceRow(
                                    label = definition.name,
                                    value = fieldValueText(definition.type, value),
                                    options = listOf(
                                        Choice(
                                            id = "true",
                                            label = stringResource(R.string.field_value_checked),
                                            selected = value?.booleanValue == true,
                                        ),
                                        Choice(
                                            id = "false",
                                            label = stringResource(R.string.field_value_unchecked),
                                            selected = value?.booleanValue == false,
                                        ),
                                        Choice(
                                            id = "",
                                            label = stringResource(R.string.task_detail_none),
                                            selected = value == null,
                                        ),
                                    ),
                                    onSelect = { answer ->
                                        when (answer) {
                                            "true" -> viewModel.setFieldCheckbox(definition.id, true)
                                            "false" -> viewModel.setFieldCheckbox(definition.id, false)
                                            else -> viewModel.clearField(definition.id)
                                        }
                                    },
                                )

                                CustomFieldType.SINGLE_SELECT -> ChoiceRow(
                                    label = definition.name,
                                    value = fieldValueText(definition.type, value),
                                    options = CustomFieldOptions.decode(definition).map { choice ->
                                        Choice(
                                            id = choice,
                                            label = choice,
                                            selected = value?.textValue == choice,
                                        )
                                    } + Choice(
                                        id = "",
                                        label = stringResource(R.string.task_detail_none),
                                        selected = value?.textValue == null,
                                    ),
                                    onSelect = { choice ->
                                        if (choice.isEmpty()) {
                                            viewModel.clearField(definition.id)
                                        } else {
                                            viewModel.setFieldSelection(definition.id, setOf(choice))
                                        }
                                    },
                                )

                                else -> PropertyRow(
                                    label = definition.name,
                                    value = fieldValueText(definition.type, value),
                                    onClick = { editingFieldId = definition.id },
                                )
                            }
                        }
                        RowSeparator()
                        ActionRow(
                            label = stringResource(R.string.task_fields_add),
                            onClick = { addingField = true },
                        )
                    }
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

    if (pickingStart && task != null) {
        DueDateDialog(
            initialDate = task.startDate,
            onDismiss = { pickingStart = false },
            onConfirm = { date: LocalDate ->
                pickingStart = false
                viewModel.setStartDate(date)
            },
            onClear = {
                pickingStart = false
                viewModel.setStartDate(null)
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

    if (pickingReminderDate && task != null) {
        val existing = state.reminder?.atZone(ZoneId.systemDefault())
        DueDateDialog(
            initialDate = existing?.toLocalDate() ?: task.dueDate,
            onDismiss = { pickingReminderDate = false },
            onConfirm = { date: LocalDate ->
                pickingReminderDate = false
                reminderDay = date.toString()
                pickingReminderTime = true
            },
            onClear = if (state.reminder == null) {
                null
            } else {
                {
                    pickingReminderDate = false
                    viewModel.setReminder(null)
                }
            },
        )
    }

    if (pickingReminderTime && task != null) {
        val existing = state.reminder?.atZone(ZoneId.systemDefault())
        TimeOfDayDialog(
            initialTime = existing?.toLocalTime(),
            onDismiss = {
                pickingReminderTime = false
                reminderDay = null
            },
            onConfirm = { time: LocalTime ->
                pickingReminderTime = false
                val day = reminderDay?.let(LocalDate::parse)
                reminderDay = null
                if (day != null) {
                    viewModel.setReminder(
                        day.atTime(time).atZone(ZoneId.systemDefault()).toInstant(),
                    )
                }
            },
        )
    }

    if (tagging) {
        TagDialog(
            allTags = state.allTags,
            selectedIds = state.tags.map { it.id }.toSet(),
            onToggle = { tag, attached ->
                if (attached) viewModel.attachTag(tag.name) else viewModel.detachTag(tag.id)
            },
            onCreate = viewModel::attachTag,
            onDismiss = { tagging = false },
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
            confirmLabel = stringResource(R.string.task_delete_confirm),
            onDismiss = { confirmingDelete = false },
            onConfirm = {
                confirmingDelete = false
                viewModel.delete()
            },
        )
    }

    if (addingChecklistItem) {
        NameDialog(
            title = stringResource(R.string.task_checklist_new_title),
            label = stringResource(R.string.task_checklist_name_label),
            confirmLabel = stringResource(R.string.action_add),
            maxLength = ChecklistRepository.TITLE_LIMIT,
            onDismiss = { addingChecklistItem = false },
            onConfirm = { title ->
                addingChecklistItem = false
                viewModel.addChecklistItem(title)
            },
        )
    }

    if (managingFields) {
        PropertiesSheet(
            definitions = state.definitions,
            onAdd = {
                managingFields = false
                addingField = true
            },
            onDelete = { definition -> deletingFieldId = definition.id },
            onDismiss = { managingFields = false },
        )
    }

    if (addingField) {
        NewFieldDialog(
            onDismiss = { addingField = false },
            onConfirm = { name, type, options ->
                addingField = false
                viewModel.createField(name, type, options)
            },
        )
    }

    val deletingField = state.definitions.firstOrNull { it.id == deletingFieldId }
    if (deletingField != null) {
        ConfirmDialog(
            title = stringResource(R.string.field_delete_title),
            body = stringResource(R.string.field_delete_body),
            confirmLabel = stringResource(R.string.action_delete),
            onDismiss = { deletingFieldId = null },
            onConfirm = {
                deletingFieldId = null
                viewModel.deleteField(deletingField.id)
            },
        )
    }

    val editingField = state.definitions.firstOrNull { it.id == editingFieldId }
    if (editingField != null) {
        val value = state.valueOf(editingField.id)
        val dismiss = { editingFieldId = null }
        when (editingField.type) {
            CustomFieldType.TEXT -> FieldValueDialog(
                title = editingField.name,
                label = editingField.name,
                initialValue = value?.textValue.orEmpty(),
                maxLength = CustomFieldRepository.TEXT_LIMIT,
                input = FieldInput.TEXT,
                onDismiss = dismiss,
                onConfirm = { text ->
                    dismiss()
                    viewModel.setFieldText(editingField.id, text.ifEmpty { null })
                },
            )

            CustomFieldType.NUMBER -> FieldValueDialog(
                title = editingField.name,
                label = editingField.name,
                initialValue = value?.numberValue?.let(::fieldNumberForEdit).orEmpty(),
                maxLength = NUMBER_INPUT_LIMIT,
                input = FieldInput.NUMBER,
                onDismiss = dismiss,
                onConfirm = { text ->
                    dismiss()
                    viewModel.setFieldNumber(editingField.id, text.toDoubleOrNull())
                },
            )

            CustomFieldType.URL -> FieldValueDialog(
                title = editingField.name,
                label = editingField.name,
                initialValue = value?.textValue.orEmpty(),
                maxLength = CustomFieldRepository.URL_LIMIT,
                input = FieldInput.URL,
                onDismiss = dismiss,
                onConfirm = { link ->
                    dismiss()
                    viewModel.setFieldUrl(editingField.id, link.ifEmpty { null })
                },
            )

            CustomFieldType.DATE -> DueDateDialog(
                initialDate = value?.dateValue,
                onDismiss = dismiss,
                onConfirm = { date ->
                    dismiss()
                    viewModel.setFieldDate(editingField.id, date)
                },
                onClear = {
                    dismiss()
                    viewModel.setFieldDate(editingField.id, null)
                },
            )

            CustomFieldType.MULTI_SELECT -> MultiSelectFieldDialog(
                title = editingField.name,
                choices = CustomFieldOptions.decode(editingField),
                initial = decodeFieldChoices(value?.jsonValue).toSet(),
                onDismiss = dismiss,
                onConfirm = { selected ->
                    dismiss()
                    viewModel.setFieldSelection(editingField.id, selected)
                },
            )

            CustomFieldType.SINGLE_SELECT, CustomFieldType.CHECKBOX -> Unit
        }
    }
}

private const val NUMBER_INPUT_LIMIT = 32
