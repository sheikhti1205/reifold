package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.localDateToUtcMillis
import dev.reifold.app.core.design.utcMillisToLocalDate
import java.time.LocalDate

/**
 * The one date picker. It answers with a day, never a moment: the picker reports
 * UTC midnight and the answer is converted back through UTC, so a chosen day
 * cannot slip in a zone west of Greenwich.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DueDateDialog(
    initialDate: LocalDate?,
    onDismiss: () -> Unit,
    onConfirm: (LocalDate) -> Unit,
    onClear: (() -> Unit)? = null,
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = localDateToUtcMillis(initialDate ?: LocalDate.now()),
    )

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { onConfirm(utcMillisToLocalDate(it)) }
                },
                enabled = state.selectedDateMillis != null,
            ) {
                Text(stringResource(R.string.action_set))
            }
        },
        dismissButton = {
            Row {
                if (onClear != null) {
                    TextButton(onClick = onClear) {
                        Text(stringResource(R.string.task_due_clear))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        },
    ) {
        DatePicker(state = state)
    }
}
