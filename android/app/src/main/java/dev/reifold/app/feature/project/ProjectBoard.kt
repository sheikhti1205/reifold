package dev.reifold.app.feature.project

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.reifold.app.R
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.TaskRow
import dev.reifold.app.core.design.formatDate
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.data.local.entity.TaskEntity

/** A column reads a task comfortably; a wide window fits two of them. */
private val ColumnWidth = 280.dp

/** The next column stays visible on a phone, so the board says it continues. */
private val PeekWidth = 64.dp

/**
 * The project's tasks laid out by status. Every status keeps a column in the
 * project's own order, so an empty column still tells the person where the work
 * is not. Columns scroll sideways; the page itself still scrolls down.
 */
@Composable
fun ProjectBoard(
    columns: List<ProjectViewModel.BoardColumn>,
    onOpen: (String) -> Unit,
    onToggle: (TaskEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val columnWidth = if (maxWidth < 600.dp) maxWidth - PeekWidth else ColumnWidth
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            columns.forEach { column ->
                Column(modifier = Modifier.width(columnWidth)) {
                    Module(
                        title = column.name,
                        detail = column.rows.size.toString(),
                    ) {
                        if (column.rows.isEmpty()) {
                            Text(
                                text = stringResource(R.string.view_board_empty),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            column.rows.forEachIndexed { index, row ->
                                if (index > 0) RowSeparator()
                                TaskRow(
                                    title = row.task.title,
                                    meta = row.task.dueDate?.let { formatDate(it) }.orEmpty(),
                                    completed = row.task.completedAt != null,
                                    onOpen = { onOpen(row.task.id) },
                                    onToggle = { onToggle(row.task) },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
