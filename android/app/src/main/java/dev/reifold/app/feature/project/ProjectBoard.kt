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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.reifold.app.R
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.SectionHeader
import dev.reifold.app.core.design.components.TaskRow
import dev.reifold.app.core.design.formatDate
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.data.local.entity.TaskEntity

/** A column reads a task comfortably; a wide window fits two of them. */
private val ColumnWidth = 280.dp

/** Below this width a column would be cut in half, so statuses stack instead. */
private val ColumnBreakpoint = 600.dp

/**
 * The project's tasks laid out by status, in the project's own order. A wide
 * window draws one column per status and scrolls sideways. A phone stacks the
 * same sections down the page, because a column narrow enough to show the next
 * one would cut its cards in half. Either way a status with nothing in it still
 * states its name and count, so the board says where the work is not.
 */
@Composable
fun ProjectBoard(
    columns: List<ProjectViewModel.BoardColumn>,
    onOpen: (String) -> Unit,
    onToggle: (TaskEntity) -> Unit,
    onMove: (TaskEntity) -> Unit,
    onAdd: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (maxWidth < ColumnBreakpoint) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(Spacing.lg),
            ) {
                columns.forEach { column ->
                    BoardSection(
                        column = column,
                        onOpen = onOpen,
                        onToggle = onToggle,
                        onMove = onMove,
                        onAdd = onAdd,
                        showEmptyBody = false,
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                columns.forEach { column ->
                    BoardSection(
                        column = column,
                        onOpen = onOpen,
                        onToggle = onToggle,
                        onMove = onMove,
                        onAdd = onAdd,
                        showEmptyBody = true,
                        modifier = Modifier.width(ColumnWidth),
                    )
                }
            }
        }
    }
}

@Composable
private fun BoardSection(
    column: ProjectViewModel.BoardColumn,
    onOpen: (String) -> Unit,
    onToggle: (TaskEntity) -> Unit,
    onMove: (TaskEntity) -> Unit,
    onAdd: (String) -> Unit,
    showEmptyBody: Boolean,
    modifier: Modifier = Modifier,
) {
    val addAction: (@Composable () -> Unit)? = if (column.canAdd) {
        {
            IconButton(onClick = { onAdd(column.id) }) {
                Icon(
                    painter = painterResource(R.drawable.ic_add),
                    contentDescription = stringResource(R.string.board_add_task, column.name),
                )
            }
        }
    } else {
        null
    }
    Column(modifier = modifier.fillMaxWidth()) {
        if (column.rows.isEmpty() && !showEmptyBody) {
            SectionHeader(
                title = column.name,
                detail = column.rows.size.toString(),
                action = addAction,
            )
        } else {
            Module(
                title = column.name,
                detail = column.rows.size.toString(),
                action = addAction,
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
                            onMove = { onMove(row.task) },
                        )
                    }
                }
            }
        }
    }
}
