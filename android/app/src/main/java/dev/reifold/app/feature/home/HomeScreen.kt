package dev.reifold.app.feature.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.PagedRows
import dev.reifold.app.core.design.components.QuickCaptureButton
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.TaskRow
import dev.reifold.app.core.design.components.taskMeta
import dev.reifold.app.core.design.components.taskScheduleMeta
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.design.theme.projectMarker
import dev.reifold.app.core.model.ProjectColour
import dev.reifold.app.data.model.ProjectSummary
import dev.reifold.app.feature.project.ProjectNavigator
import dev.reifold.app.feature.task.TaskNavigator
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

/**
 * What needs attention today. The date is the frame: overdue work first, then
 * what is due or planned for today, the week that follows, and the projects the
 * work belongs to. A row opens the task, where its status, deadline and note
 * change; a project row opens the project over this screen.
 */
@Composable
fun HomeScreen(
    modifier: Modifier = Modifier,
    onNewTask: () -> Unit,
    onOpenWork: () -> Unit = {},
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

    ProjectNavigator(modifier = modifier) { openProject ->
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
                        else -> PagedRows(state.overdue) { row ->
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
                        else -> PagedRows(state.today) { row ->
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
                Module(title = stringResource(R.string.home_upcoming)) {
                    when {
                        state.loading -> LoadingRow(stringResource(R.string.home_loading))
                        state.upcoming.isEmpty() -> ModuleMessage(
                            title = stringResource(R.string.home_upcoming_title),
                            body = stringResource(R.string.home_upcoming_body),
                        )
                        else -> PagedRows(state.upcoming) { row ->
                            TaskRow(
                                title = row.task.title,
                                meta = taskScheduleMeta(
                                    context = row.projectName,
                                    dueDate = row.task.dueDate,
                                    dueTime = row.task.dueTime,
                                    plannedDate = row.task.plannedDate,
                                ),
                                completed = false,
                                onOpen = { openTask(row.task.id) },
                                onToggle = null,
                            )
                        }
                    }
                }
                Module(
                    title = stringResource(R.string.home_projects),
                    action = {
                        if (state.projectCount > state.recentProjects.size) {
                            TextButton(onClick = onOpenWork) {
                                Text(stringResource(R.string.home_projects_all))
                            }
                        }
                    },
                ) {
                    when {
                        state.loading -> LoadingRow(stringResource(R.string.home_loading))
                        state.recentProjects.isEmpty() -> ModuleMessage(
                            title = stringResource(R.string.home_projects_title),
                            body = stringResource(R.string.home_projects_body),
                        )
                        else -> ProjectSummaryList(
                            projects = state.recentProjects,
                            onOpen = { openProject(it.project.id, it.project.name) },
                        )
                    }
                }
            }
        }
    }
}

/** A project line: what it is called and how much of its work is finished. */
@Composable
private fun ProjectSummaryList(
    projects: List<ProjectSummary>,
    onOpen: (ProjectSummary) -> Unit,
) {
    projects.forEachIndexed { index, summary ->
        if (index > 0) {
            RowSeparator()
        }
        HomeProjectRow(summary = summary, onOpen = { onOpen(summary) })
    }
}

@Composable
private fun HomeProjectRow(summary: ProjectSummary, onOpen: () -> Unit) {
    val colour = ProjectColour.fromStoredName(summary.project.colour)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen)
            .heightIn(min = 56.dp)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (colour != null) {
            Box(
                modifier = Modifier
                    .padding(end = Spacing.sm)
                    .size(10.dp)
                    .background(projectMarker(colour), CircleShape),
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = summary.project.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (summary.activeTaskCount == 0) {
                Text(
                    text = stringResource(R.string.work_project_no_tasks),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                // Progress comes from the status category, so it survives a rename
                // of the column and never disagrees with the count beside it.
                val progressText = stringResource(
                    R.string.work_project_progress,
                    summary.doneTaskCount,
                    summary.activeTaskCount,
                )
                Text(
                    text = progressText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LinearProgressIndicator(
                    progress = { summary.doneTaskCount.toFloat() / summary.activeTaskCount },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .semantics { contentDescription = progressText },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
        }
    }
}
