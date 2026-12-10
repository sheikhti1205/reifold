package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R

/** How many rows one module draws before it offers the rest. */
const val RowPageSize = 200

/**
 * Draws the first page of a long list and offers the rest behind one control.
 *
 * Compose builds every child of a column before the first frame, so a project
 * holding a few thousand tasks would spend the first frame on rows nobody has
 * scrolled to. A page keeps that cost flat without hiding any work: the module
 * header still counts every task, and the control adds the next page. The page
 * count is kept in saved state, so a rotation does not fold a long list back up.
 */
@Composable
fun <T> PagedRows(
    rows: List<T>,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.(T) -> Unit,
) {
    var shown by rememberSaveable { mutableStateOf(RowPageSize) }
    Column(modifier = modifier) {
        rows.take(shown).forEachIndexed { index, row ->
            if (index > 0) RowSeparator()
            content(row)
        }
        if (rows.size > shown) {
            RowSeparator()
            ActionRow(
                label = stringResource(R.string.list_show_more),
                onClick = { shown += RowPageSize },
            )
        }
    }
}
