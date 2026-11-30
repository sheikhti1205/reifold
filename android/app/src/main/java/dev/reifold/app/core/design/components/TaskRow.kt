package dev.reifold.app.core.design.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.formatDate
import dev.reifold.app.core.design.theme.Spacing
import java.time.LocalDate

/**
 * The line under a task's title: the project or status it belongs to, with its
 * deadline when it has one.
 */
@Composable
fun taskMeta(context: String, dueDate: LocalDate?): String =
    if (dueDate == null) {
        context
    } else {
        stringResource(R.string.task_meta_due, context, formatDate(dueDate))
    }

/**
 * One task line: what it is, where it belongs and whether it is done. The row
 * opens the task's context; the checkbox changes completion without leaving.
 */
@Composable
fun TaskRow(
    title: String,
    meta: String,
    completed: Boolean,
    onOpen: (() -> Unit)?,
    onToggle: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .heightIn(min = 56.dp)
            .padding(start = if (onToggle == null) Spacing.lg else Spacing.xs, end = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onToggle != null) {
            Checkbox(checked = completed, onCheckedChange = { onToggle() })
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        ) {
            Text(
                text = title,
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
            if (meta.isNotEmpty()) {
                Text(
                    text = meta,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
