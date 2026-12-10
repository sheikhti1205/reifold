package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import dev.reifold.app.R
import dev.reifold.app.core.design.theme.LocalDisplayDensity
import dev.reifold.app.core.design.theme.Spacing

/**
 * One step inside a task. The checkbox is the change and the title is the fact,
 * so a finished step reads as done without opening anything. Removing a step is
 * its own control, because a mis-tap on a checklist should not delete it.
 */
@Composable
fun ChecklistRow(
    title: String,
    complete: Boolean,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val density = LocalDisplayDensity.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = density.rowMinHeight)
            .padding(start = Spacing.sm, end = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(
            checked = complete,
            onCheckedChange = onToggle,
        )
        Text(
            text = title,
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = Spacing.xs),
            style = MaterialTheme.typography.bodyMedium,
            color = if (complete) {
                MaterialTheme.colorScheme.onSurfaceVariant
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            textDecoration = if (complete) TextDecoration.LineThrough else null,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton(onClick = onDelete) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.checklist_remove, title),
                modifier = Modifier.size(Spacing.xl),
            )
        }
    }
}
