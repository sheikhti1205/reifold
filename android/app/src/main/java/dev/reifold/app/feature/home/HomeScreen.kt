package dev.reifold.app.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.QuickCaptureButton
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.TaskRow
import dev.reifold.app.core.design.components.taskMeta
import dev.reifold.app.feature.task.TaskNavigator
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * What needs attention today. The date is the frame: overdue work first, then
 * what is due or planned for today. A row opens the task, where its status,
 * deadline and note change.
 */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onNewTask: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }

    val date = remember(state.day) {
        state.day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
    }

    TaskNavigator(modifier = modifier) { openTask ->
        ScreenColumn(
            title = stringResource(R.string.home_title),
            supporting = date,
            modifier = modifier,
            action = { QuickCaptureButton(onClick = onNewTask) },
        ) {
            Module(title = stringResource(R.string.home_overdue)) {
                when {
                    state.loading -> LoadingRow(stringResource(R.string.home_loading))
                    state.overdue.isEmpty() -> ModuleMessage(
                        title = stringResource(R.string.home_overdue_title),
                        body = stringResource(R.string.home_overdue_body),
                    )
                    else -> state.overdue.forEachIndexed { index, row ->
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
            Module(title = stringResource(R.string.home_today)) {
                when {
                    state.loading -> LoadingRow(stringResource(R.string.home_loading))
                    state.today.isEmpty() -> ModuleMessage(
                        title = stringResource(R.string.home_empty_title),
                        body = stringResource(R.string.home_empty_body),
                    )
                    else -> state.today.forEachIndexed { index, row ->
                        if (index > 0) {
                            RowSeparator()
                        }
                        TaskRow(
                            title = row.task.title,
                            meta = row.projectName,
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
