package dev.reifold.app.feature.mytasks

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.FilterButton
import dev.reifold.app.core.design.components.FilterSheet
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.MessageBanner
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.PagedRows
import dev.reifold.app.core.design.components.QuickCaptureButton
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.SearchField
import dev.reifold.app.core.design.components.TaskRow
import dev.reifold.app.core.design.components.ViewOption
import dev.reifold.app.core.design.components.ViewOptionsButton
import dev.reifold.app.core.design.components.ViewOptionsSheet
import dev.reifold.app.core.design.components.taskMetaLine
import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.data.model.TaskSummary
import dev.reifold.app.data.view.GroupBy
import dev.reifold.app.data.view.TaskFilter
import dev.reifold.app.data.view.TaskProperty
import dev.reifold.app.data.view.TaskSort
import dev.reifold.app.data.view.ViewConfig
import dev.reifold.app.feature.task.TaskNavigator

/**
 * My Tasks is the flat list behind every project. Home answers what today asks
 * of you; this answers what exists. Rows open the task, whichever project it
 * belongs to, the search field narrows the list in place, and the filter and the
 * saved views keep what a person chose to look at.
 */
@Composable
fun MyTasksScreen(
    modifier: Modifier = Modifier,
    onNewTask: () -> Unit,
    viewModel: MyTasksViewModel = viewModel(factory = MyTasksViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    // The typed query is kept in saved state, so it survives the process being
    // killed while the person is still typing, and the view model is told again
    // whichever query was restored.
    var query by rememberSaveable { mutableStateOf("") }
    var filtering by rememberSaveable { mutableStateOf(false) }
    var optionsOpen by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(query) { viewModel.search(query) }

    val customised = state.sort != TaskSort.DEFAULT ||
        state.visible != ViewConfig.DEFAULT_VISIBLE

    TaskNavigator(modifier = modifier) { openTask ->
        ScreenColumn(
            title = stringResource(R.string.my_tasks_title),
            supporting = stringResource(R.string.my_tasks_supporting),
            modifier = modifier,
            action = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilterButton(
                        count = state.filter.conditionCount,
                        onClick = { filtering = true },
                    )
                    ViewOptionsButton(
                        customised = customised,
                        onClick = { optionsOpen = true },
                    )
                    QuickCaptureButton(onClick = onNewTask)
                }
            },
        ) {
            message?.let {
                MessageBanner(
                    text = stringResource(
                        when (it) {
                            MyTasksViewModel.Message.ViewFailed -> R.string.view_error_save
                            MyTasksViewModel.Message.FilterFailed -> R.string.view_error_filter
                            MyTasksViewModel.Message.PresentationFailed ->
                                R.string.view_error_options
                            MyTasksViewModel.Message.ViewCreateFailed -> R.string.view_error_create
                            MyTasksViewModel.Message.ViewRenameFailed -> R.string.view_error_rename
                            MyTasksViewModel.Message.ViewResetFailed -> R.string.view_error_reset
                            MyTasksViewModel.Message.ViewDeleteFailed -> R.string.view_error_delete
                        },
                    ),
                    onDismiss = viewModel::messageShown,
                )
            }
            SearchField(
                query = query,
                onQueryChange = { query = it },
            )
            val detail = if (state.searching || state.filtered) {
                stringResource(R.string.my_tasks_result_detail, state.tasks.size, state.totalCount)
            } else {
                null
            }
            Module(
                title = state.viewName.ifEmpty { stringResource(R.string.my_tasks_all) },
                detail = detail,
            ) {
                when {
                    state.loading -> LoadingRow(stringResource(R.string.my_tasks_loading))
                    state.tasks.isEmpty() && state.searching -> ModuleMessage(
                        title = stringResource(R.string.my_tasks_search_empty_title),
                        body = stringResource(R.string.my_tasks_search_empty_body),
                    )
                    state.tasks.isEmpty() && state.filtered -> ModuleMessage(
                        title = stringResource(R.string.view_filter_empty_title),
                        body = stringResource(R.string.my_tasks_filter_empty_body),
                        action = {
                            TextButton(
                                onClick = { viewModel.setFilter(TaskFilter()) },
                            ) {
                                Text(stringResource(R.string.view_filter_clear))
                            }
                        },
                    )
                    state.tasks.isEmpty() -> ModuleMessage(
                        title = stringResource(R.string.my_tasks_empty_title),
                        body = stringResource(R.string.my_tasks_empty_body),
                    )
                    else -> TaskRowList(
                        tasks = state.tasks,
                        visible = state.visible,
                        onOpen = openTask,
                    )
                }
            }
        }
    }

    if (filtering) {
        FilterSheet(
            // A status is defined inside a project and the same name can mean a
            // different column in two of them, so this list filters by deadline
            // and priority only.
            statuses = emptyList(),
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
            layout = LayoutType.LIST,
            initialSort = state.sort,
            initialGroup = GroupBy.NONE,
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
            grouping = false,
        )
    }
}

/** The rows of the flat list, with the project as each row's context. */
@Composable
private fun TaskRowList(
    tasks: List<TaskSummary>,
    visible: Set<TaskProperty>,
    onOpen: (String) -> Unit,
) {
    PagedRows(tasks) { row ->
        TaskRow(
            title = row.task.title,
            meta = taskMetaLine(
                status = row.projectName,
                dueDate = row.task.dueDate,
                dueTime = row.task.dueTime,
                priority = row.task.priority,
                hasNote = row.task.description != null,
                visible = visible,
            ),
            completed = false,
            onOpen = { onOpen(row.task.id) },
            onToggle = null,
        )
    }
}
