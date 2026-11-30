package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.formatDate
import dev.reifold.app.core.design.localDateToUtcMillis
import dev.reifold.app.core.design.theme.Spacing
import dev.reifold.app.core.design.utcMillisToLocalDate
import java.time.LocalDate

/**
 * A new task: a title and an optional due date, which is the one thing every
 * view sorts and filters by. The project and the status come from the screen
 * that opened this dialog.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TaskDialog(
    title: String,
    label: String,
    confirmLabel: String,
    maxLength: Int,
    onDismiss: () -> Unit,
    onConfirm: (title: String, dueDate: LocalDate?) -> Unit,
) {
    var value by rememberSaveable { mutableStateOf("") }
    var dueEpochDay by rememberSaveable { mutableStateOf<Long?>(null) }
    var picking by rememberSaveable { mutableStateOf(false) }
    val dueDate = dueEpochDay?.let(LocalDate::ofEpochDay)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                OutlinedTextField(
                    value = value,
                    onValueChange = { if (it.length <= maxLength) value = it },
                    label = { Text(label) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    TextButton(onClick = { picking = true }) {
                        Text(
                            text = if (dueDate == null) {
                                stringResource(R.string.task_due_set)
                            } else {
                                stringResource(R.string.task_due_value, formatDate(dueDate))
                            },
                        )
                    }
                    if (dueDate != null) {
                        TextButton(onClick = { dueEpochDay = null }) {
                            Text(stringResource(R.string.task_due_clear))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(value, dueDate) },
                enabled = value.isNotBlank(),
            ) {
                Text(confirmLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        },
    )

    if (picking) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = dueDate?.let(::localDateToUtcMillis)
                ?: localDateToUtcMillis(LocalDate.now()),
        )
        DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        dueEpochDay = state.selectedDateMillis?.let(::utcMillisToLocalDate)?.toEpochDay()
                        picking = false
                    },
                ) {
                    Text(stringResource(R.string.action_set))
                }
            },
            dismissButton = {
                TextButton(onClick = { picking = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            },
        ) {
            DatePicker(state = state)
        }
    }
}
