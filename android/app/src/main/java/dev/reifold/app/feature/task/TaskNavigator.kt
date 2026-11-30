package dev.reifold.app.feature.task

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/**
 * Opens one task over the screen that called it. Back returns to that screen, so
 * a task opened from Home, My Tasks or a project always leaves the way it came.
 */
@Composable
fun TaskNavigator(
    modifier: Modifier = Modifier,
    content: @Composable (open: (taskId: String) -> Unit) -> Unit,
) {
    var taskId by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = taskId != null) {
        taskId = null
    }

    val open = taskId
    if (open == null) {
        content { id -> taskId = id }
    } else {
        TaskDetailScreen(
            taskId = open,
            onBack = { taskId = null },
            modifier = modifier,
        )
    }
}
