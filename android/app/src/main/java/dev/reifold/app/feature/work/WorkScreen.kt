package dev.reifold.app.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.ActionRow
import dev.reifold.app.core.design.components.ConfirmDialog
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.MessageBanner
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.NameDialog
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.components.SectionLabel
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.design.theme.projectMarker
import dev.reifold.app.core.model.ProjectColour
import dev.reifold.app.data.local.entity.FolderEntity
import dev.reifold.app.data.model.ProjectGroup
import dev.reifold.app.data.model.ProjectSummary
import dev.reifold.app.data.repository.FolderRepository
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.feature.project.ProjectNavigator

/** The project directory: active projects first, archived ones below. */
@Composable
fun WorkScreen(
    modifier: Modifier = Modifier,
    viewModel: WorkViewModel = viewModel(factory = WorkViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val statusProject by viewModel.statusProject.collectAsStateWithLifecycle()
    var creating by rememberSaveable { mutableStateOf(false) }
    var creatingFolder by rememberSaveable { mutableStateOf(false) }
    var renamingFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var deletingFolderId by rememberSaveable { mutableStateOf<String?>(null) }
    var editingId by rememberSaveable { mutableStateOf<String?>(null) }
    var statusesOf by rememberSaveable { mutableStateOf<String?>(null) }
    // Status failures belong inside the dialog of the project that produced them,
    // which covers the screen's own banner while it is open.
    val statusFailure = if (
        statusFailureBelongsTo(statusesOf, statusProject, message?.isStatusFailure == true)
    ) {
        message?.takeIf { it.isStatusFailure }
    } else {
        null
    }
    val editing = (state.projects + state.archived)
        .map { it.project }
        .firstOrNull { it.id == editingId }

    ProjectNavigator(modifier = modifier) { openProject ->
        ScreenColumn(
            title = stringResource(R.string.work_title),
            supporting = stringResource(R.string.work_supporting),
            modifier = modifier,
        ) {
            if (statusFailure == null) {
                message?.let {
                    MessageBanner(
                        text = stringResource(it.textRes),
                        onDismiss = viewModel::messageShown,
                    )
                }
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
                    state.loading -> LoadingRow(stringResource(R.string.work_loading))
                    state.projects.isEmpty() && state.folders.isEmpty() -> ModuleMessage(
                        title = stringResource(R.string.work_empty_title),
                        body = stringResource(R.string.work_empty_body),
                    )
                    else -> DirectoryGroups(
                        groups = state.groups,
                        showUngroupedLabel = state.folders.isNotEmpty(),
                        onOpen = { project ->
                            openProject(project.project.id, project.project.name)
                        },
                        onEdit = { editingId = it.project.id },
                        onStatuses = { project ->
                            // A refusal from an earlier dialog is discarded
                            // before this one opens, including one that landed
                            // after that dialog closed.
                            if (message?.isStatusFailure == true) viewModel.messageShown()
                            statusesOf = project.project.id
                        },
                        onArchive = { viewModel.archive(it.project.id) },
                        onRenameFolder = { renamingFolderId = it.id },
                        onDeleteFolder = { deletingFolderId = it.id },
                    )
                }
                if (!state.loading) {
                    RowSeparator()
                    ActionRow(
                        label = stringResource(R.string.work_new_folder),
                        onClick = { creatingFolder = true },
                    )
                }
            }
            Module(title = stringResource(R.string.work_archived)) {
                when {
                    state.loading -> LoadingRow(stringResource(R.string.work_loading))
                    state.archived.isEmpty() -> ModuleMessage(
                        title = stringResource(R.string.work_archive_empty_title),
                        body = stringResource(R.string.work_archive_empty_body),
                    )
                    else -> ProjectList(
                        projects = state.archived,
                        actionLabel = R.string.work_restore_project,
                        onEdit = { editingId = it.project.id },
                        onAction = { viewModel.restore(it.project.id) },
                    )
                }
            }
        }
    }

    if (creating) {
        NameDialog(
            title = stringResource(R.string.work_new_project),
            label = stringResource(R.string.work_project_name),
            confirmLabel = stringResource(R.string.work_create),
            maxLength = ProjectRepository.MAX_NAME_LENGTH,
            onDismiss = { creating = false },
            onConfirm = { name ->
                creating = false
                viewModel.createProject(name)
            },
        )
    }

    if (editing != null) {
        ProjectEditDialog(
            project = editing,
            folders = state.folders,
            onDismiss = { editingId = null },
            onSave = { name, description, colour, starred, folderId ->
                editingId = null
                viewModel.update(editing, name, description, colour, starred, folderId)
            },
        )
    }

    if (creatingFolder) {
        NameDialog(
            title = stringResource(R.string.work_new_folder),
            label = stringResource(R.string.work_folder_name),
            confirmLabel = stringResource(R.string.work_create),
            maxLength = FolderRepository.MAX_NAME_LENGTH,
            onDismiss = { creatingFolder = false },
            onConfirm = { name ->
                creatingFolder = false
                viewModel.createFolder(name)
            },
        )
    }

    val renamingFolder = state.folders.firstOrNull { it.id == renamingFolderId }
    if (renamingFolder != null) {
        NameDialog(
            title = stringResource(R.string.work_folder_rename),
            label = stringResource(R.string.work_folder_name),
            confirmLabel = stringResource(R.string.action_save),
            maxLength = FolderRepository.MAX_NAME_LENGTH,
            initialValue = renamingFolder.name,
            onDismiss = { renamingFolderId = null },
            onConfirm = { name ->
                renamingFolderId = null
                viewModel.renameFolder(renamingFolder.id, name)
            },
        )
    }

    val deletingFolder = state.folders.firstOrNull { it.id == deletingFolderId }
    if (deletingFolder != null) {
        ConfirmDialog(
            title = stringResource(R.string.work_folder_delete_title),
            body = stringResource(R.string.work_folder_delete_body),
            confirmLabel = stringResource(R.string.work_folder_delete),
            onDismiss = { deletingFolderId = null },
            onConfirm = {
                deletingFolderId = null
                viewModel.deleteFolder(deletingFolder.id)
            },
        )
    }

    val statusProjectId = statusesOf
    if (statusProjectId != null) {
        val project = (state.projects + state.archived)
            .map { it.project }
            .firstOrNull { it.id == statusProjectId }
        val statuses by remember(statusProjectId) { viewModel.statuses(statusProjectId) }
            .collectAsStateWithLifecycle(initialValue = emptyList())
        var editingStatusId by rememberSaveable(statusProjectId) { mutableStateOf<String?>(null) }
        var addingStatus by rememberSaveable(statusProjectId) { mutableStateOf(false) }
        var confirmingStatusDeleteId by rememberSaveable(statusProjectId) {
            mutableStateOf<String?>(null)
        }

        if (project != null) {
            StatusesDialog(
                statuses = statuses,
                failure = statusFailure?.let { stringResource(it.textRes) },
                onDismissFailure = viewModel::messageShown,
                onDismiss = {
                    statusesOf = null
                    // A refusal belongs to this project's dialog. Closing it
                    // discards it rather than carrying it to the next one.
                    if (statusFailure != null) viewModel.messageShown()
                },
                onEdit = { editingStatusId = it.id },
                onMove = { status, up -> viewModel.moveStatus(statusProjectId, status.id, up) },
                onAdd = { addingStatus = true },
            )
        }

        val editingStatus = statuses.firstOrNull { it.id == editingStatusId }
        if (editingStatus != null) {
            StatusEditDialog(
                status = editingStatus,
                deleteBlockedBy = statusDeleteBlockedReason(statuses, editingStatus),
                onDismiss = { editingStatusId = null },
                onSave = { name, colour, _ ->
                    editingStatusId = null
                    viewModel.updateStatus(statusProjectId, editingStatus.id, name, colour)
                },
                onDelete = {
                    editingStatusId = null
                    confirmingStatusDeleteId = editingStatus.id
                },
            )
        }

        val confirmingStatusDelete = statuses.firstOrNull {
            it.id == confirmingStatusDeleteId
        }
        if (confirmingStatusDelete != null) {
            ConfirmDialog(
                title = stringResource(R.string.status_delete_title),
                body = stringResource(R.string.status_delete_body),
                confirmLabel = stringResource(R.string.status_delete),
                onDismiss = { confirmingStatusDeleteId = null },
                onConfirm = {
                    confirmingStatusDeleteId = null
                    viewModel.deleteStatus(statusProjectId, confirmingStatusDelete.id)
                },
            )
        }

        if (addingStatus && project != null) {
            StatusEditDialog(
                status = null,
                onDismiss = { addingStatus = false },
                onSave = { name, colour, category ->
                    addingStatus = false
                    viewModel.addStatus(project.id, name, category, colour)
                },
            )
        }
    }
}

private val WorkViewModel.Message.isStatusFailure: Boolean
    get() = this == WorkViewModel.Message.StatusDeleteFailed ||
        this == WorkViewModel.Message.StatusFailed

private val WorkViewModel.Message.textRes: Int
    get() = when (this) {
        WorkViewModel.Message.CreateFailed -> R.string.work_error_create
        WorkViewModel.Message.UpdateFailed -> R.string.work_error_update
        WorkViewModel.Message.ArchiveFailed -> R.string.work_error_archive
        WorkViewModel.Message.RestoreFailed -> R.string.work_error_restore
        WorkViewModel.Message.StatusFailed -> R.string.status_error_update
        WorkViewModel.Message.StatusDeleteFailed -> R.string.status_error_delete
        WorkViewModel.Message.FolderFailed -> R.string.work_folder_error
        WorkViewModel.Message.FolderExists -> R.string.work_folder_exists
        WorkViewModel.Message.FolderDeleteFailed -> R.string.work_folder_error_delete
    }

@Composable
private fun ProjectList(
    projects: List<ProjectSummary>,
    actionLabel: Int,
    onOpen: ((ProjectSummary) -> Unit)? = null,
    onEdit: ((ProjectSummary) -> Unit)? = null,
    onStatuses: ((ProjectSummary) -> Unit)? = null,
    onAction: (ProjectSummary) -> Unit,
) {
    projects.forEachIndexed { index, project ->
        if (index > 0) {
            RowSeparator()
        }
        ProjectRow(
            project = project,
            actionLabel = actionLabel,
            onOpen = onOpen?.let { open -> { open(project) } },
            onEdit = onEdit?.let { edit -> { edit(project) } },
            onStatuses = onStatuses?.let { statuses -> { statuses(project) } },
            onAction = { onAction(project) },
        )
    }
}

/**
 * The active projects as the directory draws them: a folder heading, the projects
 * inside it, then the next folder, and the projects that sit in no folder last.
 */
@Composable
private fun DirectoryGroups(
    groups: List<ProjectGroup>,
    showUngroupedLabel: Boolean,
    onOpen: (ProjectSummary) -> Unit,
    onEdit: (ProjectSummary) -> Unit,
    onStatuses: (ProjectSummary) -> Unit,
    onArchive: (ProjectSummary) -> Unit,
    onRenameFolder: (FolderEntity) -> Unit,
    onDeleteFolder: (FolderEntity) -> Unit,
) {
    var first = true
    groups.forEach { group ->
        val folder = group.folder
        if (folder != null) {
            if (!first) RowSeparator()
            FolderHeader(
                folder = folder,
                projectCount = group.projects.size,
                onRename = { onRenameFolder(folder) },
                onDelete = { onDeleteFolder(folder) },
            )
            first = false
        } else if (showUngroupedLabel) {
            if (!first) RowSeparator()
            SectionLabel(
                text = stringResource(R.string.work_no_folder),
                modifier = Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm),
            )
            first = false
        }
        group.projects.forEach { project ->
            if (!first) RowSeparator()
            ProjectRow(
                project = project,
                actionLabel = R.string.work_archive_project,
                onOpen = { onOpen(project) },
                onEdit = { onEdit(project) },
                onStatuses = { onStatuses(project) },
                onAction = { onArchive(project) },
            )
            first = false
        }
    }
}

@Composable
private fun FolderHeader(
    folder: FolderEntity,
    projectCount: Int,
    onRename: () -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember(folder.id) { mutableStateOf(false) }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = Spacing.lg, end = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_folder),
            contentDescription = null,
            modifier = Modifier.size(Spacing.xl),
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.width(Spacing.sm))
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = pluralStringResource(
                    R.plurals.work_folder_project_count,
                    projectCount,
                    projectCount,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Box {
            IconButton(onClick = { menuOpen = true }) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = stringResource(R.string.work_folder_actions, folder.name),
                )
            }
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.work_folder_rename)) },
                    onClick = {
                        menuOpen = false
                        onRename()
                    },
                )
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.work_folder_delete)) },
                    onClick = {
                        menuOpen = false
                        onDelete()
                    },
                )
            }
        }
    }
}

@Composable
private fun ProjectRow(
    project: ProjectSummary,
    actionLabel: Int,
    onOpen: (() -> Unit)?,
    onEdit: (() -> Unit)?,
    onStatuses: (() -> Unit)?,
    onAction: () -> Unit,
) {
    var menuOpen by remember(project.project.id) { mutableStateOf(false) }
    val colour = ProjectColour.fromStoredName(project.project.colour)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .heightIn(min = 56.dp)
            .padding(start = Spacing.lg, end = Spacing.xs),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                if (project.project.isStarred) {
                    Text(
                        text = stringResource(R.string.work_project_starred),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Text(
                    text = taskCount(project.activeTaskCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (project.activeTaskCount > 0) {
                // Progress comes from the status category, so it survives a rename
                // of the column and never disagrees with the count beside it.
                val done = project.doneTaskCount
                val progressText = stringResource(
                    R.string.work_project_progress,
                    done,
                    project.activeTaskCount,
                )
                LinearProgressIndicator(
                    progress = { done.toFloat() / project.activeTaskCount },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .semantics { contentDescription = progressText },
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
            }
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
                if (onEdit != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.work_edit_project)) },
                        onClick = {
                            menuOpen = false
                            onEdit()
                        },
                    )
                }
                if (onStatuses != null) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.status_manager)) },
                        onClick = {
                            menuOpen = false
                            onStatuses()
                        },
                    )
                }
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
