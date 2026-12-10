package dev.reifold.app.feature.mytasks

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
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.QuickCaptureButton
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.SearchField
import dev.reifold.app.core.design.components.TaskRow
import dev.reifold.app.core.design.components.taskMeta
import dev.reifold.app.feature.task.TaskNavigator

/**
 * My Tasks is the flat list behind every project. Home answers what today asks
 * of you; this answers what exists. Rows open the task, whichever project it
 * belongs to, and the search field narrows the list in place.
 */
@Composable
fun MyTasksScreen(
    modifier: Modifier = Modifier,
    onNewTask: () -> Unit,
    viewModel: MyTasksViewModel = viewModel(factory = MyTasksViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    // The typed query is kept in saved state, so it survives the process being
    // killed while the person is still typing, and the view model is told again
    // whichever query was restored.
    var query by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(query) { viewModel.search(query) }

    TaskNavigator(modifier = modifier) { openTask ->
        ScreenColumn(
            title = stringResource(R.string.my_tasks_title),
            supporting = stringResource(R.string.my_tasks_supporting),
            modifier = modifier,
            action = { QuickCaptureButton(onClick = onNewTask) },
        ) {
            SearchField(
                query = query,
                onQueryChange = { query = it },
            )
            Module(
                title = stringResource(R.string.my_tasks_all),
                detail = if (state.searching) {
                    stringResource(
                        R.string.my_tasks_result_detail,
                        state.tasks.size,
                        state.totalCount,
                    )
                } else {
                    null
                },
            ) {
                when {
                    state.loading -> LoadingRow(stringResource(R.string.my_tasks_loading))
                    state.tasks.isEmpty() && state.searching -> ModuleMessage(
                        title = stringResource(R.string.my_tasks_search_empty_title),
                        body = stringResource(R.string.my_tasks_search_empty_body),
                    )
                    state.tasks.isEmpty() -> ModuleMessage(
                        title = stringResource(R.string.my_tasks_empty_title),
                        body = stringResource(R.string.my_tasks_empty_body),
                    )
                    else -> state.tasks.forEachIndexed { index, row ->
                        if (index > 0) {
                            RowSeparator()
                        }
                        TaskRow(
                            title = row.task.title,
                            meta = taskMeta(row.projectName, row.task.dueDate, row.task.dueTime),
                            completed = false,
                            onOpen = { openTask(row.task.id) },
                            onToggle = null,
                        )
                    }
                }
            }
        }
    }
}
