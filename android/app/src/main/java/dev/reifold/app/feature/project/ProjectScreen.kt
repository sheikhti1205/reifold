package dev.reifold.app.feature.project

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.ActionRow
import dev.reifold.app.core.design.components.FilterButton
import dev.reifold.app.core.design.components.FilterSheet
import dev.reifold.app.core.design.components.FilterStatus
import dev.reifold.app.core.design.components.LayoutSwitch
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.MessageBanner
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.MoveStatus
import dev.reifold.app.core.design.components.MoveTaskSheet
import dev.reifold.app.core.design.components.ConfirmDialog
import dev.reifold.app.core.design.components.PagedRows
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.SectionHeader
import dev.reifold.app.core.design.components.TaskDialog
import dev.reifold.app.core.design.components.TaskRow
import dev.reifold.app.core.design.components.ViewOptionsButton
import dev.reifold.app.core.design.components.ViewOption
import dev.reifold.app.core.design.components.ViewOptionsSheet
import dev.reifold.app.core.design.components.priorityLabel
import dev.reifold.app.core.design.components.taskMetaLine
import dev.reifold.app.core.design.formatDate
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.view.DueBucket
import dev.reifold.app.data.view.GroupBy
import dev.reifold.app.data.view.TaskFilter
import dev.reifold.app.data.view.TaskGroupKey
import dev.reifold.app.data.view.TaskProperty
import dev.reifold.app.data.view.TaskSort
import dev.reifold.app.data.view.ViewConfig
import dev.reifold.app.feature.task.TaskNavigator
import java.time.Instant
import java.time.ZoneId

/**
 * One project and its tasks, in the layout and order its view was last left in. A
 * row opens the task; its checkbox completes it without leaving the list. The
 * layout switch and the view options sit beside the project's name because both
 * change how the whole module draws.
 */
@Composable
fun ProjectScreen(
    projectId: String,
    projectName: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ProjectViewModel = viewModel(
        key = projectId,
        factory = ProjectViewModel.factory(projectId),
    ),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var adding by rememberSaveable { mutableStateOf(false) }
    var addingStatusId by rememberSaveable { mutableStateOf<String?>(null) }
    var filtering by rememberSaveable { mutableStateOf(false) }
    var optionsOpen by rememberSaveable { mutableStateOf(false) }
    var purging by rememberSaveable { mutableStateOf<String?>(null) }
    var movingTaskId by rememberSaveable { mutableStateOf<String?>(null) }

    val addAction: (@Composable () -> Unit)? = if (state.canAddTask) {
        {
            TextButton(
                onClick = {
                    addingStatusId = null
                    adding = true
                },
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = null,
                    modifier = Modifier.size(Spacing.xl),
                )
                Spacer(Modifier.width(Spacing.xs))
                Text(stringResource(R.string.project_add_task))
            }
        }
    } else {
        null
    }

    val customised = state.sort != TaskSort.DEFAULT ||
        state.groupBy != GroupBy.NONE ||
        state.visible != ViewConfig.DEFAULT_VISIBLE

    val headerAction: (@Composable () -> Unit)? = if (state.loading) {
        null
    } else {
        {
            Row(verticalAlignment = Alignment.CenterVertically) {
                ViewOptionsButton(
                    customised = customised,
                    onClick = { optionsOpen = true },
                )
                LayoutSwitch(
                    layout = state.layout,
                    onSelect = viewModel::setLayout,
                )
            }
        }
    }

    TaskNavigator(modifier = modifier) { openTask ->
        ScreenColumn(
            title = state.name.ifEmpty { projectName },
            supporting = if (state.loading) {
                null
            } else {
                listOfNotNull(
                    state.description?.takeIf { it.isNotBlank() },
                    pluralStringResource(
                        R.plurals.project_task_count,
                        state.totalTasks,
                        state.totalTasks,
                    ),
                ).joinToString("\n")
            },
            onBack = onBack,
            action = headerAction,
            modifier = modifier,
        ) {
            message?.let {
                MessageBanner(
                    text = stringResource(
                        when (it) {
                            ProjectViewModel.Message.CreateFailed -> R.string.project_error_create
                            ProjectViewModel.Message.UpdateFailed -> R.string.project_error_update
                            ProjectViewModel.Message.ViewFailed -> R.string.view_error_save
                            ProjectViewModel.Message.FilterFailed -> R.string.view_error_filter
                            ProjectViewModel.Message.PresentationFailed -> R.string.view_error_options
                            ProjectViewModel.Message.DeleteFailed -> R.string.task_error_delete
                            ProjectViewModel.Message.ViewCreateFailed -> R.string.view_error_create
                            ProjectViewModel.Message.ViewRenameFailed -> R.string.view_error_rename
                            ProjectViewModel.Message.ViewResetFailed -> R.string.view_error_reset
                            ProjectViewModel.Message.ViewDeleteFailed -> R.string.view_error_delete
                            ProjectViewModel.Message.MoveFailed -> R.string.task_error_move
                        },
                    ),
                    onDismiss = viewModel::messageShown,
                )
            }

            val tasksTitle = state.viewName.ifEmpty { stringResource(R.string.project_tasks) }
            val filterDetail = if (state.filter.isActive) {
                stringResource(R.string.view_filter_detail, state.tasks.size, state.totalTasks)
            } else {
                null
            }
            val moduleActions: (@Composable () -> Unit)? = if (state.loading) {
                null
            } else {
                {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FilterButton(
                            count = state.filter.conditionCount,
                            onClick = { filtering = true },
                        )
                        addAction?.invoke()
                    }
                }
            }

            when (state.layout) {
                LayoutType.LIST -> when {
                    state.loading -> Module(
                        title = tasksTitle,
                        action = moduleActions,
                        detail = filterDetail,
                    ) {
                        LoadingRow(stringResource(R.string.project_loading))
                    }

                    state.tasks.isEmpty() && state.totalTasks > 0 -> Module(
                        title = tasksTitle,
                        action = moduleActions,
                        detail = filterDetail,
                    ) {
                        FilteredEmpty(onClear = { viewModel.setFilter(TaskFilter()) })
                    }

                    state.tasks.isEmpty() -> Module(
                        title = tasksTitle,
                        action = moduleActions,
                        detail = filterDetail,
                    ) {
                        ModuleMessage(
                            title = stringResource(R.string.project_empty_title),
                            body = stringResource(R.string.project_empty_body),
                        )
                    }

                    state.groupBy == GroupBy.NONE -> Module(
                        title = tasksTitle,
                        action = moduleActions,
                        detail = filterDetail,
                    ) {
                        TaskRowList(
                            rows = state.tasks,
                            visible = state.visible,
                            onOpen = openTask,
                            onToggle = viewModel::toggle,
                        )
                        if (state.canAddTask) {
                            RowSeparator()
                            ActionRow(
                                label = stringResource(R.string.project_add_task),
                                onClick = {
                                    addingStatusId = null
                                    adding = true
                                },
                            )
                        }
                    }

                    else -> {
                        SectionHeader(
                            title = tasksTitle,
                            action = moduleActions,
                            detail = filterDetail,
                        )
                        val statusNames = state.statusOptions.associate { it.id to it.name }
                        state.groups.forEach { group ->
                            Module(title = groupLabel(group.key, statusNames)) {
                                TaskRowList(
                                    rows = group.rows,
                                    visible = state.visible,
                                    onOpen = openTask,
                                    onToggle = viewModel::toggle,
                                )
                            }
                        }
                    }
                }

                LayoutType.BOARD -> {
                    if (state.tasks.isEmpty() && state.totalTasks > 0) {
                        Module(
                            title = tasksTitle,
                            action = moduleActions,
                            detail = filterDetail,
                        ) {
                            FilteredEmpty(onClear = { viewModel.setFilter(TaskFilter()) })
                        }
                    } else {
                        SectionHeader(
                            title = tasksTitle,
                            action = moduleActions,
                            detail = filterDetail,
                        )
                        ProjectBoard(
                            columns = state.columns,
                            onOpen = openTask,
                            onToggle = viewModel::toggle,
                            onMove = { movingTaskId = it.id },
                            onAdd = { statusId ->
                                addingStatusId = statusId
                                adding = true
                            },
                        )
                    }
                }
            }

            if (state.archived.isNotEmpty()) {
                Module(title = stringResource(R.string.project_archived)) {
                    state.archived.forEachIndexed { index, row ->
                        if (index > 0) {
                            RowSeparator()
                        }
                        TaskRow(
                            title = row.task.title,
                            meta = row.statusName,
                            completed = row.task.completedAt != null,
                            onOpen = { openTask(row.task.id) },
                            onToggle = null,
                        )
                    }
                }
            }

            if (state.deleted.isNotEmpty()) {
                Module(title = stringResource(R.string.project_trash)) {
                    state.deleted.forEachIndexed { index, row ->
                        if (index > 0) {
                            RowSeparator()
                        }
                        TrashRow(
                            title = row.task.title,
                            deletedOn = row.task.deletedAt,
                            onRestore = { viewModel.restoreDeleted(row.task) },
                            onPurge = { purging = row.task.id },
                        )
                    }
                }
            }
        }

        if (adding) {
            TaskDialog(
                title = stringResource(R.string.project_add_task),
                label = stringResource(R.string.project_task_title),
                confirmLabel = stringResource(R.string.project_add),
                maxLength = TaskRepository.MAX_TITLE_LENGTH,
                onDismiss = { adding = false },
                onConfirm = { title, dueDate ->
                    adding = false
                    viewModel.addTask(title, dueDate, addingStatusId)
                    addingStatusId = null
                },
            )
        }

        if (filtering) {
            FilterSheet(
                statuses = state.statusOptions.map { FilterStatus(id = it.id, name = it.name) },
                initial = state.filter,
                onApply = { filter ->
                    filtering = false
                    viewModel.setFilter(filter)
                },
                onDismiss = { filtering = false },
            )
        }

        if (optionsOpen) {
            ViewOptionsSheet(
                layout = state.layout,
                initialSort = state.sort,
                initialGroup = state.groupBy,
                initialVisible = state.visible,
                viewId = state.viewId,
                views = state.views.map { ViewOption(id = it.id, name = it.name) },
                onSelectView = { id ->
                    optionsOpen = false
                    viewModel.selectView(id)
                },
                onCreateView = { name ->
                    optionsOpen = false
                    viewModel.createView(name)
                },
                onRenameView = viewModel::renameView,
                onResetView = {
                    optionsOpen = false
                    viewModel.resetView()
                },
                onDeleteView = {
                    optionsOpen = false
                    viewModel.deleteView()
                },
                onApply = { sort, group, visible ->
                    optionsOpen = false
                    viewModel.setPresentation(sort, group, visible)
                },
                onDismiss = { optionsOpen = false },
            )
        }

        val movingTask = movingTaskId?.let { id ->
            (state.columns.flatMap { it.rows } + state.tasks + state.archived)
                .firstOrNull { it.task.id == id }
                ?.task
        }

        if (movingTask != null) {
            MoveTaskSheet(
                taskTitle = movingTask.title,
                statuses = state.statusOptions.map {
                    MoveStatus(id = it.id, name = it.name, current = it.id == movingTask.statusId)
                },
                onSelect = { statusId ->
                    movingTaskId = null
                    viewModel.moveTask(movingTask.id, statusId)
                },
                onDismiss = { movingTaskId = null },
            )
        }

        if (purging != null) {
            ConfirmDialog(
                title = stringResource(R.string.task_purge_title),
                body = stringResource(R.string.task_purge_body),
                confirmLabel = stringResource(R.string.project_trash_delete_forever),
                onDismiss = { purging = null },
                onConfirm = {
                    val id = purging
                    purging = null
                    state.deleted.firstOrNull { it.task.id == id }?.task?.let(viewModel::purgeDeleted)
                },
            )
        }
    }
}

/** The rows of one module or one group, with hairlines between them. */
@Composable
private fun TaskRowList(
    rows: List<ProjectViewModel.TaskRow>,
    visible: Set<TaskProperty>,
    onOpen: (String) -> Unit,
    onToggle: (TaskEntity) -> Unit,
) {
    PagedRows(rows) { row ->
        TaskRow(
            title = row.task.title,
            meta = taskMetaLine(
                status = row.statusName,
                dueDate = row.task.dueDate,
                dueTime = row.task.dueTime,
                priority = row.task.priority,
                hasNote = row.task.description != null,
                visible = visible,
            ),
            completed = row.task.completedAt != null,
            onOpen = { onOpen(row.task.id) },
            onToggle = { onToggle(row.task) },
        )
    }
}

/** One deleted task, with the two things a trash row can do. */
@Composable
private fun TrashRow(
    title: String,
    deletedOn: Instant?,
    onRestore: () -> Unit,
    onPurge: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (deletedOn != null) {
            Text(
                text = stringResource(
                    R.string.project_trash_deleted_on,
                    formatDate(deletedOn.atZone(ZoneId.systemDefault()).toLocalDate()),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Row {
            TextButton(
                onClick = onRestore,
                contentPadding = PaddingValues(horizontal = Spacing.sm),
            ) {
                Text(stringResource(R.string.task_restore))
            }
            TextButton(
                onClick = onPurge,
                contentPadding = PaddingValues(horizontal = Spacing.sm),
            ) {
                Text(stringResource(R.string.project_trash_delete_forever))
            }
        }
    }
}

/** What a group is called, in the words the rest of the app uses for it. */
@Composable
private fun groupLabel(key: TaskGroupKey, statusNames: Map<String, String>): String = when (key) {
    TaskGroupKey.All -> stringResource(R.string.project_tasks)
    is TaskGroupKey.Status -> statusNames[key.id].orEmpty()
    is TaskGroupKey.PriorityGroup -> priorityLabel(key.priority)
    is TaskGroupKey.Due -> stringResource(
        when (key.bucket) {
            DueBucket.OVERDUE -> R.string.view_filter_due_overdue
            DueBucket.TODAY -> R.string.home_today
            DueBucket.NEXT_SEVEN_DAYS -> R.string.view_filter_due_next_seven
            DueBucket.LATER -> R.string.due_later
            DueBucket.NO_DATE -> R.string.view_filter_due_none
        },
    )
}

/**
 * A filtered module with nothing left in it. It says the tasks exist and the
 * filter, not the project, is why they are missing, and offers the way back.
 */
@Composable
private fun FilteredEmpty(onClear: () -> Unit) {
    ModuleMessage(
        title = stringResource(R.string.view_filter_empty_title),
        body = stringResource(R.string.view_filter_empty_body),
        action = {
            TextButton(
                onClick = onClear,
                contentPadding = PaddingValues(horizontal = 0.dp),
            ) {
                Text(stringResource(R.string.view_filter_clear))
            }
        },
    )
}
