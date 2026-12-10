package dev.reifold.app.feature.work

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import dev.reifold.app.core.design.theme.projectMarker
import dev.reifold.app.core.model.ProjectColour
import dev.reifold.app.data.local.entity.ProjectEntity
import dev.reifold.app.data.repository.ProjectRepository

/**
 * A project's own facts: the name every screen calls it, the description that
 * explains it, the marker in the directory and whether it sits above the rest.
 * Nothing here belongs to the tasks or to one saved view.
 */
@Composable
fun ProjectEditDialog(
    project: ProjectEntity,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        description: String?,
        colour: ProjectColour?,
        isStarred: Boolean,
    ) -> Unit,
) {
    var name by rememberSaveable(project.id) { mutableStateOf(project.name) }
    var description by rememberSaveable(project.id) {
        mutableStateOf(project.description.orEmpty())
    }
    var colour by rememberSaveable(project.id) { mutableStateOf(project.colour) }
    var starred by rememberSaveable(project.id) { mutableStateOf(project.isStarred) }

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

@Composable
private fun ColourChoice(
    selected: Boolean,
    label: String,
    marker: ProjectColour?,
    onSelect: () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onSelect,
        label = { Text(label) },
        leadingIcon = if (marker == null) {
            null
        } else {
            {
                Box(
                    modifier = Modifier
                        .padding(end = Spacing.xs)
                        .size(10.dp)
                        .background(projectMarker(marker), CircleShape),
                )
            }
        },
    )
}

/** Only for the four markers, so the name and the chip label stay in step. */
private fun ProjectColour.labelRes(): Int = when (this) {
    ProjectColour.SLATE -> R.string.accent_slate
    ProjectColour.INDIGO -> R.string.accent_indigo
    ProjectColour.MOSS -> R.string.accent_moss
    ProjectColour.CLAY -> R.string.accent_clay
}
