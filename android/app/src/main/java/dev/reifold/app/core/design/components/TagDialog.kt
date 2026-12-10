package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.reifold.app.R
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.data.local.entity.TagEntity

/**
 * The tags of one task, and the way to make a new one. Naming a tag here puts it
 * on the task and keeps it in the workspace, so the next task can pick it from the
 * list instead of spelling it again.
 */
@Composable
fun TagDialog(
    allTags: List<TagEntity>,
    selectedIds: Set<String>,
    onToggle: (TagEntity, Boolean) -> Unit,
    onCreate: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf("") }

    fun create() {
        val name = draft.trim()
        if (name.isEmpty()) return
        onCreate(name)
        draft = ""
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tag_dialog_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { if (it.length <= TAG_NAME_LIMIT) draft = it },
                        label = { Text(stringResource(R.string.tag_name_label)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(
                        onClick = ::create,
                        enabled = draft.isNotBlank(),
                    ) {
                        Text(stringResource(R.string.action_add))
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    if (allTags.isEmpty()) {
                        Text(
                            text = stringResource(R.string.tag_empty),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = Spacing.sm),
                        )
                    } else {
                        allTags.forEach { tag ->
                            val selected = tag.id in selectedIds
                            FilterChip(
                                selected = selected,
                                onClick = { onToggle(tag, !selected) },
                                label = { Text(tag.name) },
                                modifier = Modifier.padding(end = Spacing.sm),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        },
    )
}

private val TAG_NAME_LIMIT = 32
