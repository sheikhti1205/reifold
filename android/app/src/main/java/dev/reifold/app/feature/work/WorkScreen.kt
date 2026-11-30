package dev.reifold.app.feature.work

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.MessageBanner
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.data.model.ProjectSummary
import dev.reifold.app.data.repository.ProjectRepository

/** The project directory: active projects first, archived ones below. */
@Composable
fun WorkScreen(
    modifier: Modifier = Modifier,
    viewModel: WorkViewModel = viewModel(factory = WorkViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    var creating by rememberSaveable { mutableStateOf(false) }

    ScreenColumn(
        title = stringResource(R.string.work_title),
        supporting = stringResource(R.string.work_supporting),
        modifier = modifier,
    ) {
        message?.let {
            MessageBanner(
                text = stringResource(it.textRes),
                onDismiss = viewModel::messageShown,
            )
        }
        Module(
            title = stringResource(R.string.work_projects),
            action = {
                TextButton(onClick = { creating = true }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_add),
                        contentDescription = null,
                        modifier = Modifier.size(Spacing.xl),
                    )
                    Spacer(Modifier.width(Spacing.xs))
                    Text(stringResource(R.string.work_new_project))
                }
            },
        ) {
            when {
                state.loading -> LoadingRow()
                state.projects.isEmpty() -> ModuleMessage(
                    title = stringResource(R.string.work_empty_title),
                    body = stringResource(R.string.work_empty_body),
                )
                else -> ProjectList(
                    projects = state.projects,
                    actionLabel = R.string.work_archive_project,
                    onAction = { viewModel.archive(it.project.id) },
                )
            }
        }
        Module(title = stringResource(R.string.work_archived)) {
            when {
                state.loading -> LoadingRow()
                state.archived.isEmpty() -> ModuleMessage(
                    title = stringResource(R.string.work_archive_empty_title),
                    body = stringResource(R.string.work_archive_empty_body),
                )
                else -> ProjectList(
                    projects = state.archived,
                    actionLabel = R.string.work_restore_project,
                    onAction = { viewModel.restore(it.project.id) },
                )
            }
        }
    }

    if (creating) {
        CreateProjectDialog(
            onDismiss = { creating = false },
            onCreate = { name ->
                creating = false
                viewModel.createProject(name)
            },
        )
    }
}

private val WorkViewModel.Message.textRes: Int
    get() = when (this) {
        WorkViewModel.Message.CreateFailed -> R.string.work_error_create
        WorkViewModel.Message.ArchiveFailed -> R.string.work_error_archive
        WorkViewModel.Message.RestoreFailed -> R.string.work_error_restore
    }

@Composable
private fun LoadingRow() {
    Text(
        text = stringResource(R.string.work_loading),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.lg, vertical = Spacing.lg),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ProjectList(
    projects: List<ProjectSummary>,
    actionLabel: Int,
    onAction: (ProjectSummary) -> Unit,
) {
    projects.forEachIndexed { index, project ->
        if (index > 0) {
            RowSeparator()
        }
        ProjectRow(
            project = project,
            actionLabel = actionLabel,
            onAction = { onAction(project) },
        )
    }
}

@Composable
private fun ProjectRow(
    project: ProjectSummary,
    actionLabel: Int,
    onAction: () -> Unit,
) {
    var menuOpen by remember(project.project.id) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = Spacing.lg, end = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = project.project.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = taskCount(project.activeTaskCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = stringResource(
                        R.string.work_project_actions,
                        project.project.name,
                    ),
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(actionLabel)) },
                    onClick = {
                        menuOpen = false
                        onAction()
                    },
                )
            }
        }
    }
}

@Composable
private fun taskCount(count: Int): String =
    if (count == 0) {
        stringResource(R.string.work_project_no_tasks)
    } else {
        pluralStringResource(R.plurals.work_project_task_count, count, count)
    }

@Composable
private fun CreateProjectDialog(
    onDismiss: () -> Unit,
    onCreate: (String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.work_new_project)) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = {
                    if (it.length <= ProjectRepository.MAX_NAME_LENGTH) name = it
                },
                label = { Text(stringResource(R.string.work_project_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onCreate(name) },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.work_create))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
