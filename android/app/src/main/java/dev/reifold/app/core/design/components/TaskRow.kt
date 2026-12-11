package dev.reifold.app.core.design.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.formatDate
import dev.reifold.app.core.design.formatDateTime
import dev.reifold.app.core.design.theme.LocalDisplayDensity
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.view.TaskProperty
import java.time.LocalDate
import java.time.LocalTime

/**
 * The line under a task's title: the project or status it belongs to, with its
 * deadline when it has one.
 */
@Composable
fun taskMeta(context: String, dueDate: LocalDate?, dueTime: LocalTime? = null): String =
    if (dueDate == null) {
        context
    } else {
        stringResource(R.string.task_meta_due, context, formatDateTime(dueDate, dueTime))
    }

/**
 * The same line for work that is ahead: a deadline names itself, and a task that
 * only has a planned day says so rather than pretending the day is a deadline.
 */
@Composable
fun taskScheduleMeta(
    context: String,
    dueDate: LocalDate?,
    dueTime: LocalTime? = null,
    plannedDate: LocalDate?,
): String = when {
    dueDate != null -> taskMeta(context, dueDate, dueTime)
    plannedDate != null -> stringResource(
        R.string.task_meta_planned,
        context,
        formatDate(plannedDate),
    )
    else -> context
}

/**
 * The same line, built from the facts a view chose to show. Parts are separated
 * by a middle dot, which stays readable when the person turns several on, and an
 * empty result hides the line entirely.
 */
@Composable
fun taskMetaLine(
    status: String,
    dueDate: LocalDate?,
    dueTime: LocalTime? = null,
    priority: Priority,
    hasNote: Boolean,
    visible: Set<TaskProperty>,
): String {
    val parts = mutableListOf<String>()
    if (TaskProperty.STATUS in visible && status.isNotEmpty()) {
        parts += status
    }
    if (TaskProperty.DUE_DATE in visible && dueDate != null) {
        parts += stringResource(R.string.task_due_value, formatDateTime(dueDate, dueTime))
    }
    if (TaskProperty.PRIORITY in visible && priority != Priority.NONE) {
        parts += priorityLabel(priority)
    }
    if (TaskProperty.NOTE in visible && hasNote) {
        parts += stringResource(R.string.task_meta_note)
    }
    return parts.joinToString(" · ")
}

/**
 * One task line: what it is, where it belongs and whether it is done. The row
 * opens the task's context; the checkbox changes completion without leaving. A
 * board card can be moved to another status from the row's own control, because
 * dragging a card is not part of this release.
 */
@Composable
fun TaskRow(
    title: String,
    meta: String,
    completed: Boolean,
    onOpen: (() -> Unit)?,
    onToggle: (() -> Unit)?,
    modifier: Modifier = Modifier,
    onMove: (() -> Unit)? = null,
) {
    val density = LocalDisplayDensity.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onOpen != null) Modifier.clickable(onClick = onOpen) else Modifier)
            .heightIn(min = density.rowMinHeight)
            .padding(start = if (onToggle == null) Spacing.lg else Spacing.xs, end = Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (onToggle != null) {
            val toggleLabel = stringResource(
                if (completed) R.string.task_mark_not_done else R.string.task_mark_done,
                title,
            )
            Checkbox(
                checked = completed,
                onCheckedChange = { onToggle() },
                // The box stands alone in the row's semantics, so it names the task
                // it completes instead of reading as a bare checkbox.
                modifier = Modifier.semantics { contentDescription = toggleLabel },
            )
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = density.rowVerticalPadding),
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
        if (onMove != null) {
            IconButton(onClick = onMove) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = stringResource(R.string.task_move_task, title),
                    modifier = Modifier.size(Spacing.xl),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
