package dev.reifold.app.feature.work

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.reifold.app.R
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.model.ProjectColour
import dev.reifold.app.data.local.entity.FolderEntity
import dev.reifold.app.data.local.entity.ProjectEntity
import dev.reifold.app.data.repository.ProjectRepository

/**
 * A project's own facts: the name every screen calls it, the description that
 * explains it, the folder it sits in, the marker in the directory and whether it
 * sits above the rest. Nothing here belongs to the tasks or to one saved view.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProjectEditDialog(
    project: ProjectEntity,
    folders: List<FolderEntity>,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        description: String?,
        colour: ProjectColour?,
        isStarred: Boolean,
        folderId: String?,
    ) -> Unit,
) {
    var name by rememberSaveable(project.id) { mutableStateOf(project.name) }
    var description by rememberSaveable(project.id) {
        mutableStateOf(project.description.orEmpty())
    }
    var colour by rememberSaveable(project.id) { mutableStateOf(project.colour) }
    var starred by rememberSaveable(project.id) { mutableStateOf(project.isStarred) }
    var folderId by rememberSaveable(project.id) { mutableStateOf(project.folderId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.work_edit_project)) },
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
                    label = { Text(stringResource(R.string.work_project_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = {
                        if (it.length <= ProjectRepository.MAX_DESCRIPTION_LENGTH) {
                            description = it
                        }
                    },
                    label = { Text(stringResource(R.string.work_project_description)) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )

                Text(
                    text = stringResource(R.string.work_project_folder),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    FilterChip(
                        selected = folderId == null,
                        onClick = { folderId = null },
                        label = { Text(stringResource(R.string.work_no_folder)) },
                    )
                    folders.forEach { folder ->
                        FilterChip(
                            selected = folderId == folder.id,
                            onClick = { folderId = folder.id },
                            label = { Text(folder.name) },
                        )
                    }
                }

                Text(
                    text = stringResource(R.string.work_project_colour),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                ColourChoice(
                    selected = colour == null,
                    label = stringResource(R.string.task_detail_none),
                    marker = null,
                    onSelect = { colour = null },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ProjectColour.entries.take(2).forEach { option ->
                        ColourChoice(
                            selected = colour == option.name,
                            label = stringResource(option.labelRes()),
                            marker = option,
                            onSelect = { colour = option.name },
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ProjectColour.entries.drop(2).forEach { option ->
                        ColourChoice(
                            selected = colour == option.name,
                            label = stringResource(option.labelRes()),
                            marker = option,
                            onSelect = { colour = option.name },
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.work_project_starred),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.work_project_starred_detail),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    val starDescription = stringResource(
                        if (starred) R.string.work_unstar_project else R.string.work_star_project,
                    )
                    Switch(
                        checked = starred,
                        onCheckedChange = { starred = it },
                        modifier = Modifier.semantics {
                            contentDescription = starDescription
                        },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onSave(
                        name,
                        description.takeIf { it.isNotBlank() },
                        ProjectColour.fromStoredName(colour),
                        starred,
                        folderId,
                    )
                },
                enabled = name.isNotBlank(),
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
