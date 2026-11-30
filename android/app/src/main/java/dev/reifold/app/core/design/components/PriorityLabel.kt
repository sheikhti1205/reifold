package dev.reifold.app.core.design.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.model.Priority

/** The five priorities, named the way a person says them. */
@Composable
fun priorityLabel(priority: Priority): String = stringResource(
    when (priority) {
        Priority.NONE -> R.string.priority_none
        Priority.LOW -> R.string.priority_low
        Priority.MEDIUM -> R.string.priority_medium
        Priority.HIGH -> R.string.priority_high
        Priority.URGENT -> R.string.priority_urgent
    },
)
