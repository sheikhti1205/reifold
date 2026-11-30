package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.view.DueFilter
import dev.reifold.app.data.view.TaskFilter

/** One status a view can be limited to. */
data class FilterStatus(val id: String, val name: String)

/**
 * The control that says a view is filtered and opens the conditions. It reads as
 * a text button so it stays legible beside "Add task", and wears the accent only
 * while a condition is in force.
 */
@Composable
fun FilterButton(
    count: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val active = count > 0
    TextButton(
        onClick = onClick,
        modifier = modifier,
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_filter),
            contentDescription = null,
            modifier = Modifier.size(Spacing.xl),
            tint = if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
        Spacer(Modifier.width(Spacing.xs))
        Text(
            text = if (active) {
                stringResource(R.string.view_filter_active, count)
            } else {
                stringResource(R.string.view_filter)
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (active) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/**
 * The conditions a view can hold: status, priority and deadline. The sheet works on
 * a draft, so a condition chosen by mistake is abandoned by closing the sheet, and
 * "Clear filter" empties the draft without hiding anything until it is applied.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun FilterSheet(
    statuses: List<FilterStatus>,
    initial: TaskFilter,
    onApply: (TaskFilter) -> Unit,
    onDismiss: () -> Unit,
) {
    var draft by remember(initial) { mutableStateOf(initial) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.lg)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Text(
                text = stringResource(R.string.view_filter_title),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )

            if (statuses.isNotEmpty()) {
                FilterGroup(title = stringResource(R.string.view_filter_status)) {
                    statuses.forEach { status ->
                        FilterChip(
                            selected = status.id in draft.statusIds,
                            onClick = {
                                draft = draft.copy(
                                    statusIds = draft.statusIds.toggle(status.id),
                                )
                            },
                            label = { Text(status.name) },
                        )
                    }
                }
            }

            FilterGroup(title = stringResource(R.string.view_filter_priority)) {
                Priority.entries.forEach { priority ->
                    FilterChip(
                        selected = priority in draft.priorities,
                        onClick = {
                            draft = draft.copy(priorities = draft.priorities.toggle(priority))
                        },
                        label = { Text(priorityLabel(priority)) },
                    )
                }
            }

            FilterGroup(title = stringResource(R.string.view_filter_due)) {
                DueFilter.entries.forEach { due ->
                    FilterChip(
                        selected = draft.due == due,
                        onClick = { draft = draft.copy(due = due) },
                        label = { Text(dueLabel(due)) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = { draft = TaskFilter() },
                    enabled = draft.isActive,
                ) {
                    Text(stringResource(R.string.view_filter_clear))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(onClick = { onApply(draft) }) {
                    Text(stringResource(R.string.view_filter_apply))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FilterGroup(
    title: String,
    content: @Composable FlowRowScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SectionLabel(title)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
            verticalArrangement = Arrangement.spacedBy(Spacing.xs),
            content = content,
        )
    }
}

@Composable
private fun dueLabel(due: DueFilter): String = stringResource(
    when (due) {
        DueFilter.ANY -> R.string.view_filter_due_any
        DueFilter.OVERDUE -> R.string.view_filter_due_overdue
        DueFilter.TODAY -> R.string.view_filter_due_today
        DueFilter.NEXT_SEVEN_DAYS -> R.string.view_filter_due_next_seven
        DueFilter.NO_DATE -> R.string.view_filter_due_none
    },
)

private fun <T> Set<T>.toggle(value: T): Set<T> =
    if (value in this) this - value else this + value
