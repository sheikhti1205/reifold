package dev.reifold.app.feature.mytasks

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.TaskRow
import dev.reifold.app.core.design.components.taskMeta
import dev.reifold.app.feature.project.ProjectNavigator

/**
 * My Tasks is the flat list behind every project. Home answers what today asks
 * of you; this answers what exists. Rows open the project a task lives in.
 */
@Composable
fun MyTasksScreen(
    modifier: Modifier = Modifier,
    viewModel: MyTasksViewModel = viewModel(factory = MyTasksViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    ProjectNavigator(modifier = modifier) { openProject ->
        ScreenColumn(
            title = stringResource(R.string.my_tasks_title),
            supporting = stringResource(R.string.my_tasks_supporting),
            modifier = modifier,
        ) {
            Module(title = stringResource(R.string.my_tasks_all)) {
                when {
                    state.loading -> LoadingRow(stringResource(R.string.my_tasks_loading))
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
                            meta = taskMeta(row.projectName, row.task.dueDate),
                            completed = false,
                            onOpen = { openProject(row.task.projectId, row.projectName) },
                            onToggle = null,
                        )
                    }
                }
            }
        }
    }
}
