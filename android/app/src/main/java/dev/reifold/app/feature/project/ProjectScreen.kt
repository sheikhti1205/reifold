package dev.reifold.app.feature.project

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.LayoutSwitch
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.MessageBanner
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.SectionHeader
import dev.reifold.app.core.design.components.TaskDialog
import dev.reifold.app.core.design.components.TaskRow
import dev.reifold.app.core.design.components.taskMeta
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.feature.task.TaskNavigator

/**
 * One project and its tasks, in the layout its view was last left in. A row opens
 * the task; its checkbox completes it without leaving the list. The layout switch
 * sits beside the project's name because it changes how the whole module draws.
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

    val addAction: (@Composable () -> Unit)? = if (state.canAddTask) {
        {
            TextButton(onClick = { adding = true }) {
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

    val layoutAction: (@Composable () -> Unit)? = if (state.loading) {
        null
    } else {
        {
            LayoutSwitch(
                layout = state.layout,
                onSelect = viewModel::setLayout,
            )
        }
    }

    TaskNavigator(modifier = modifier) { openTask ->
        ScreenColumn(
            title = state.name.ifEmpty { projectName },
            supporting = if (state.loading) {
                null
            } else {
                pluralStringResource(
                    R.plurals.project_task_count,
                    state.tasks.size,
                    state.tasks.size,
                )
            },
            onBack = onBack,
            action = layoutAction,
            modifier = modifier,
        ) {
            message?.let {
                MessageBanner(
                    text = stringResource(
                        when (it) {
                            ProjectViewModel.Message.CreateFailed -> R.string.project_error_create
                            ProjectViewModel.Message.UpdateFailed -> R.string.project_error_update
                            ProjectViewModel.Message.ViewFailed -> R.string.view_error_save
                        },
                    ),
                    onDismiss = viewModel::messageShown,
                )
            }

            val tasksTitle = state.viewName.ifEmpty { stringResource(R.string.project_tasks) }

            when (state.layout) {
                LayoutType.LIST -> Module(
                    title = tasksTitle,
                    action = addAction,
                ) {
                    when {
                        state.loading -> LoadingRow(stringResource(R.string.project_loading))
                        state.tasks.isEmpty() -> ModuleMessage(
                            title = stringResource(R.string.project_empty_title),
                            body = stringResource(R.string.project_empty_body),
                        )
                        else -> state.tasks.forEachIndexed { index, row ->
                            if (index > 0) {
                                RowSeparator()
                            }
                            TaskRow(
                                title = row.task.title,
                                meta = taskMeta(row.statusName, row.task.dueDate),
                                completed = row.task.completedAt != null,
                                onOpen = { openTask(row.task.id) },
                                onToggle = { viewModel.toggle(row.task) },
                            )
                        }
                    }
                }

                LayoutType.BOARD -> {
                    SectionHeader(title = tasksTitle, action = addAction)
                    ProjectBoard(
                        columns = state.columns,
                        onOpen = openTask,
                        onToggle = viewModel::toggle,
                    )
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
                    viewModel.addTask(title, dueDate)
                },
            )
        }
    }
}
