package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.data.view.GroupBy
import dev.reifold.app.data.view.SortDirection
import dev.reifold.app.data.view.SortKey
import dev.reifold.app.data.view.TaskProperty
import dev.reifold.app.data.view.TaskSort
import dev.reifold.app.data.view.ViewConfig

/**
 * The control that opens the view options. It wears the accent while the view
 * differs from the default, so a list that looks unusual says why.
 */
@Composable
fun ViewOptionsButton(
    customised: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    IconButton(onClick = onClick, modifier = modifier) {
        Icon(
            painter = painterResource(R.drawable.ic_tune),
            contentDescription = stringResource(R.string.view_options),
            tint = if (customised) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
        )
    }
}

/**
 * Sort, grouping and visible properties in one sheet, edited as a draft so a
 * chip chosen by mistake is abandoned by closing the sheet. The board keeps its
 * own status columns; grouping applies to the list, and the sheet says so.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ViewOptionsSheet(
    layout: LayoutType,
    initialSort: TaskSort,
    initialGroup: GroupBy,
    initialVisible: Set<TaskProperty>,
    viewId: String,
    views: List<ViewOption>,
    onSelectView: (String) -> Unit,
    onCreateView: (String) -> Unit,
    onRenameView: (String) -> Unit,
    onResetView: () -> Unit,
    onDeleteView: () -> Unit,
    onApply: (TaskSort, GroupBy, Set<TaskProperty>) -> Unit,
    onDismiss: () -> Unit,
    grouping: Boolean = true,
) {
    var sort by rememberSaveable(initialSort, stateSaver = TaskSortSaver) {
        mutableStateOf(initialSort)
    }
    var group by rememberSaveable(initialGroup) { mutableStateOf(initialGroup) }
    var visible by rememberSaveable(initialVisible, stateSaver = VisiblePropertiesSaver) {
        mutableStateOf(initialVisible)
    }
    var naming by rememberSaveable { mutableStateOf<Naming?>(null) }
    var confirmingDelete by rememberSaveable { mutableStateOf(false) }
    val currentName = views.firstOrNull { it.id == viewId }?.name.orEmpty()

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
                text = stringResource(R.string.view_options),
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
            )

            /*
             * A project can keep several views. Picking one changes what the
             * project opens with, which is the only thing a view selection has to
             * mean; every view reads the same tasks.
             */
            SheetGroup(title = stringResource(R.string.view_saved)) {
                views.forEach { option ->
                    FilterChip(
                        selected = option.id == viewId,
                        onClick = { onSelectView(option.id) },
                        label = { Text(option.name) },
                    )
                }
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                TextButton(onClick = { naming = Naming.New }) {
                    Text(stringResource(R.string.view_new))
                }
                TextButton(
                    onClick = { naming = Naming.Rename },
                    enabled = viewId.isNotEmpty(),
                ) {
                    Text(stringResource(R.string.view_rename))
                }
                TextButton(
                    onClick = onResetView,
                    enabled = viewId.isNotEmpty(),
                ) {
                    Text(stringResource(R.string.view_reset_saved))
                }
                if (views.size > 1) {
                    TextButton(onClick = { confirmingDelete = true }) {
                        Text(stringResource(R.string.view_delete))
                    }
                }
            }

            SheetGroup(title = stringResource(R.string.view_sort)) {
                SortKey.entries.forEach { key ->
                    FilterChip(
                        selected = sort.key == key,
                        onClick = { sort = sort.copy(key = key) },
                        label = { Text(sortKeyLabel(key)) },
                    )
                }
                FilterChip(
                    selected = sort.direction == SortDirection.DESCENDING,
                    onClick = {
                        sort = sort.copy(
                            direction = if (sort.direction == SortDirection.DESCENDING) {
                                SortDirection.ASCENDING
                            } else {
                                SortDirection.DESCENDING
                            },
                        )
                    },
                    label = { Text(stringResource(R.string.view_sort_reverse)) },
                )
            }

            /*
             * Grouping belongs to a screen that draws group headings. A flat list
             * across every project has no grouping control, so the sheet does not
             * offer one there.
             */
            if (grouping) {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                    SheetGroup(title = stringResource(R.string.view_group)) {
                        GroupBy.entries.forEach { option ->
                            FilterChip(
                                selected = group == option,
                                onClick = { group = option },
                                label = { Text(groupLabel(option)) },
                            )
                        }
                    }
                    if (layout == LayoutType.BOARD) {
                        Text(
                            text = stringResource(R.string.view_group_board_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            SheetGroup(title = stringResource(R.string.view_show)) {
                TaskProperty.entries.forEach { property ->
                    FilterChip(
                        selected = property in visible,
                        onClick = {
                            visible = if (property in visible) visible - property else visible + property
                        },
                        label = { Text(propertyLabel(property)) },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = {
                        sort = TaskSort.DEFAULT
                        group = GroupBy.NONE
                        visible = ViewConfig.DEFAULT_VISIBLE
                    },
                    enabled = sort != TaskSort.DEFAULT ||
                        group != GroupBy.NONE ||
                        visible != ViewConfig.DEFAULT_VISIBLE,
                ) {
                    Text(stringResource(R.string.view_reset))
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
                Button(onClick = { onApply(sort, group, visible) }) {
                    Text(stringResource(R.string.view_filter_apply))
                }
            }
        }
    }

    /*
     * The name and delete dialogs sit beside the sheet rather than inside its
     * content, so the field they hold is part of the screen's own saved state.
     * A process death in the middle of typing then returns the words.
     */
    when (naming) {
        Naming.New -> NameDialog(
            title = stringResource(R.string.view_new_title),
            label = stringResource(R.string.view_name_label),
            confirmLabel = stringResource(R.string.action_save),
            maxLength = VIEW_NAME_LIMIT,
            onDismiss = { naming = null },
            onConfirm = { name ->
                naming = null
                onCreateView(name)
            },
        )

        Naming.Rename -> NameDialog(
            title = stringResource(R.string.view_rename_title),
            label = stringResource(R.string.view_name_label),
            confirmLabel = stringResource(R.string.action_save),
            maxLength = VIEW_NAME_LIMIT,
            initialValue = currentName,
            onDismiss = { naming = null },
            onConfirm = { name ->
                naming = null
                onRenameView(name)
            },
        )

        null -> Unit
    }

    if (confirmingDelete) {
        ConfirmDialog(
            title = stringResource(R.string.view_delete_title),
            body = stringResource(R.string.view_delete_body),
            confirmLabel = stringResource(R.string.view_delete),
            onDismiss = { confirmingDelete = false },
            onConfirm = {
                confirmingDelete = false
                onDeleteView()
            },
        )
    }
}

/** One saved view the sheet can switch to. */
data class ViewOption(val id: String, val name: String)

private enum class Naming { New, Rename }

private const val VIEW_NAME_LIMIT = 40

/*
 * The sheet writes its draft into the saved state, so a person who was halfway
 * through choosing a sort or typing a view name comes back to what they were
 * doing instead of an empty sheet.
 */
private val TaskSortSaver = Saver<TaskSort, List<String>>(
    save = { listOf(it.key.name, it.direction.name) },
    restore = { saved ->
        TaskSort(
            key = SortKey.entries.firstOrNull { it.name == saved.getOrNull(0) } ?: SortKey.MANUAL,
            direction = SortDirection.entries.firstOrNull { it.name == saved.getOrNull(1) }
                ?: SortDirection.ASCENDING,
        )
    },
)

private val VisiblePropertiesSaver = Saver<Set<TaskProperty>, List<String>>(
    save = { properties -> properties.map { it.name } },
    restore = { names ->
        names.mapNotNull { name -> TaskProperty.entries.firstOrNull { it.name == name } }.toSet()
    },
)

@Composable
private fun sortKeyLabel(key: SortKey): String = stringResource(
    when (key) {
        SortKey.MANUAL -> R.string.view_sort_manual
        SortKey.DUE_DATE -> R.string.view_sort_due
        SortKey.PRIORITY -> R.string.view_sort_priority
        SortKey.TITLE -> R.string.view_sort_title
        SortKey.CREATED -> R.string.view_sort_created
        SortKey.UPDATED -> R.string.view_sort_updated
    },
)

@Composable
private fun groupLabel(group: GroupBy): String = stringResource(
    when (group) {
        GroupBy.NONE -> R.string.view_group_none
        GroupBy.STATUS -> R.string.view_filter_status
        GroupBy.PRIORITY -> R.string.view_filter_priority
        GroupBy.DUE -> R.string.view_filter_due
    },
)

@Composable
private fun propertyLabel(property: TaskProperty): String = stringResource(
    when (property) {
        TaskProperty.STATUS -> R.string.task_detail_status
        TaskProperty.DUE_DATE -> R.string.task_detail_due
        TaskProperty.PRIORITY -> R.string.task_detail_priority
        TaskProperty.NOTE -> R.string.task_meta_note
    },
)
