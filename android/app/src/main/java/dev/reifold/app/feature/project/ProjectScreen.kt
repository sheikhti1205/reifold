package dev.reifold.app.feature.project

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.MessageBanner
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.NameDialog
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.data.repository.TaskRepository

/** One project and its tasks, in the order they were added. */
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
        modifier = modifier,
    ) {
        message?.let {
            MessageBanner(
                text = stringResource(
                    when (it) {
                        ProjectViewModel.Message.CreateFailed -> R.string.project_error_create
                        ProjectViewModel.Message.UpdateFailed -> R.string.project_error_update
                    },
                ),
                onDismiss = viewModel::messageShown,
            )
        }
        Module(
            title = stringResource(R.string.project_tasks),
            action = if (state.canAddTask) {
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
            },
        ) {
            when {
                state.loading -> LoadingRow()
                state.tasks.isEmpty() -> ModuleMessage(
                    title = stringResource(R.string.project_empty_title),
                    body = stringResource(R.string.project_empty_body),
                )
                else -> state.tasks.forEachIndexed { index, row ->
                    if (index > 0) {
                        RowSeparator()
                    }
                    TaskRow(row = row, onToggle = { viewModel.toggle(row.task) })
                }
            }
        }
    }

    if (adding) {
        NameDialog(
            title = stringResource(R.string.project_add_task),
            label = stringResource(R.string.project_task_title),
            confirmLabel = stringResource(R.string.project_add),
            maxLength = TaskRepository.MAX_TITLE_LENGTH,
            onDismiss = { adding = false },
            onConfirm = { title ->
                adding = false
                viewModel.addTask(title)
            },
        )
    }
}

@Composable
private fun LoadingRow() {
    Text(
        text = stringResource(R.string.project_loading),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.lg),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun TaskRow(
    row: ProjectViewModel.TaskRow,
    onToggle: () -> Unit,
) {
    val completed = row.task.completedAt != null

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = completed, role = Role.Checkbox, onValueChange = { onToggle() })
            .heightIn(min = 56.dp)
            .padding(start = Spacing.xs, end = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = completed, onCheckedChange = null)
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = row.task.title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (completed) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                textDecoration = if (completed) TextDecoration.LineThrough else null,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = row.statusName,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
