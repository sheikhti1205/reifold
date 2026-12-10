package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.feature.capture.QuickCaptureViewModel

/**
 * The one dialog every capture entry point shares: the main action, the share
 * sheet and the empty project message point here. A title and a project are
 * enough; the rest of the task is edited from the task itself once it exists.
 */
@Composable
fun QuickCaptureDialog(
    state: QuickCaptureViewModel.UiState,
    sharedText: String?,
    onSelectProject: (String) -> Unit,
    onAdd: (title: String, note: String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var title by rememberSaveable(sharedText) {
        mutableStateOf(sharedText?.lineSequence()?.firstOrNull()?.trim()?.take(200).orEmpty())
    }
    var note by rememberSaveable(sharedText) {
        mutableStateOf(
            sharedText?.lineSequence()?.drop(1)?.joinToString("\n")?.trim().orEmpty(),
        )
    }
    var menuOpen by remember { mutableStateOf(false) }
    val focus = remember { FocusRequester() }

    LaunchedEffect(Unit) { focus.requestFocus() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.capture_new),
                style = MaterialTheme.typography.headlineSmallEmphasized,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
                if (state.projects.isEmpty()) {
                    Text(
                        text = stringResource(R.string.capture_no_projects),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = stringResource(R.string.capture_project),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Box(modifier = Modifier.weight(1f)) {
                            if (state.projects.size > 1) {
                                TextButton(
                                    onClick = { menuOpen = true },
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                ) {
                                    Text(text = state.selectedProjectName.orEmpty())
                                }
                                DropdownMenu(
                                    expanded = menuOpen,
                                    onDismissRequest = { menuOpen = false },
                                ) {
                                    state.projects.forEach { project ->
                                        DropdownMenuItem(
                                            text = { Text(project.name) },
                                            onClick = {
                                                onSelectProject(project.id)
                                                menuOpen = false
                                            },
                                        )
                                    }
                                }
                            } else {
                                Text(
                                    text = state.selectedProjectName.orEmpty(),
                                    modifier = Modifier.align(Alignment.CenterEnd),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(200) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(focus),
                        label = { Text(stringResource(R.string.capture_title)) },
                        singleLine = true,
                    )
                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(2000) },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text(stringResource(R.string.capture_note)) },
                        placeholder = { Text(stringResource(R.string.capture_note_hint)) },
                        minLines = 2,
                        maxLines = 4,
                    )
                }
                if (state.failed) {
                    Text(
                        text = stringResource(R.string.project_error_create),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onAdd(title, note.trim().takeIf { it.isNotEmpty() }) },
                enabled = title.isNotBlank() &&
                    state.selectedProjectId != null &&
                    !state.saving,
            ) {
                Text(stringResource(R.string.capture_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )
}
