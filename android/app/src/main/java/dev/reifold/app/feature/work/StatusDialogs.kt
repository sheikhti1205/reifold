package dev.reifold.app.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.reifold.app.R
import dev.reifold.app.core.design.components.MessageBanner
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.design.theme.projectMarker
import dev.reifold.app.core.model.ProjectColour
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.repository.ProjectRepository

/**
 * The columns one project works its tasks through, in the order its board draws
 * them. A status keeps its category when it is renamed, so progress counts the same
 * work before and after a label changes.
 */
@Composable
fun StatusesDialog(
    statuses: List<ProjectStatusEntity>,
    onDismiss: () -> Unit,
    onEdit: (ProjectStatusEntity) -> Unit,
    onMove: (ProjectStatusEntity, up: Boolean) -> Unit,
    onAdd: () -> Unit,
    failure: String? = null,
    onDismissFailure: () -> Unit = {},
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.status_manager)) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            ) {
                // The refusal stays above the scrolling rows, so it is on screen
                // even when the row that caused it is far down the list.
                failure?.let {
                    MessageBanner(text = it, onDismiss = onDismissFailure)
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    Text(
                        text = stringResource(R.string.status_manager_body),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = Spacing.sm),
                    )
                    statuses.forEachIndexed { index, status ->
                        StatusRow(
                            status = status,
                            canMoveUp = index > 0,
                            canMoveDown = index < statuses.lastIndex,
                            onEdit = { onEdit(status) },
                            onMove = { up -> onMove(status, up) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onAdd) {
                Text(stringResource(R.string.status_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

@Composable
private fun StatusRow(
    status: ProjectStatusEntity,
    canMoveUp: Boolean,
    canMoveDown: Boolean,
    onEdit: () -> Unit,
    onMove: (up: Boolean) -> Unit,
) {
    val colour = ProjectColour.fromStoredName(status.colour)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onEdit)
            .heightIn(min = 48.dp),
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
                .padding(vertical = Spacing.xs),
        ) {
            Text(
                text = status.name,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = stringResource(status.category.labelRes()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = { onMove(true) }, enabled = canMoveUp) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_up),
                contentDescription = stringResource(R.string.status_move_up),
            )
        }
        IconButton(onClick = { onMove(false) }, enabled = canMoveDown) {
            Icon(
                painter = painterResource(R.drawable.ic_arrow_down),
                contentDescription = stringResource(R.string.status_move_down),
            )
        }
    }
}

/**
 * Why a status may not be deleted, or null when it may. A project keeps one
 * column that takes new work and one that finishes it, so the last of either
 * kind stays.
 */
internal fun statusDeleteBlockedReason(
    statuses: List<ProjectStatusEntity>,
    status: ProjectStatusEntity,
): Int? {
    val finishes = status.category == StatusCategory.DONE
    val onlyOfItsKind = statuses.count {
        (it.category == StatusCategory.DONE) == finishes
    } == 1
    return when {
        !onlyOfItsKind -> null
        finishes -> R.string.status_delete_blocked_done
        else -> R.string.status_delete_blocked_open
    }
}

/**
 * One status, added or edited. A new status chooses its category because that is
 * what completion means; an existing one keeps it, so a rename cannot move progress.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StatusEditDialog(
    status: ProjectStatusEntity?,
    onDismiss: () -> Unit,
    onSave: (name: String, colour: ProjectColour?, category: StatusCategory) -> Unit,
    onDelete: (() -> Unit)? = null,
    deleteBlockedBy: Int? = null,
) {
    var name by rememberSaveable(status?.id) { mutableStateOf(status?.name.orEmpty()) }
    var colour by rememberSaveable(status?.id) { mutableStateOf(status?.colour) }
    var category by rememberSaveable(status?.id) {
        mutableStateOf(status?.category ?: StatusCategory.NOT_STARTED)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    if (status == null) R.string.status_new_title else R.string.status_edit_title,
                ),
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        if (it.length <= ProjectRepository.MAX_NAME_LENGTH) name = it
                    },
                    label = { Text(stringResource(R.string.status_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.work_project_colour),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    ColourChoice(
                        selected = colour == null,
                        label = stringResource(R.string.task_detail_none),
                        marker = null,
                        onSelect = { colour = null },
                    )
                    ProjectColour.entries.forEach { option ->
                        ColourChoice(
                            selected = colour == option.name,
                            label = stringResource(option.labelRes()),
                            marker = option,
                            onSelect = { colour = option.name },
                        )
                    }
                }

                if (status == null) {
                    Text(
                        text = stringResource(R.string.status_category),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                        StatusCategory.entries.forEach { option ->
                            FilterChip(
                                selected = category == option,
                                onClick = { category = option },
                                label = { Text(stringResource(option.labelRes())) },
                            )
                        }
                    }
                } else {
                    Text(
                        text = stringResource(status.category.labelRes()),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                deleteBlockedBy?.let {
                    Text(
                        text = stringResource(it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSave(name, ProjectColour.fromStoredName(colour), category) },
                enabled = name.isNotBlank(),
            ) {
                Text(
                    stringResource(
                        if (status == null) R.string.action_add else R.string.action_save,
                    ),
                )
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null && deleteBlockedBy == null) {
                    TextButton(
                        onClick = {
                            onDelete()
                            onDismiss()
                        },
                    ) {
                        Text(
                            text = stringResource(R.string.status_delete),
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
    )
}

private fun StatusCategory.labelRes(): Int = when (this) {
    StatusCategory.NOT_STARTED -> R.string.status_category_not_started
    StatusCategory.ACTIVE -> R.string.status_category_active
    StatusCategory.DONE -> R.string.status_category_done
}
