package dev.reifold.app.feature.task

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner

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
        // The detail keeps its own store, so closing a task takes its view model
        // with it. On the activity's store the model outlived the screen, and a
        // task deleted and then restored carried its deleted flag into the next
        // open, where the screen closed itself again before it could be read.
        val owner = remember(open) { TaskStoreOwner() }
        DisposableEffect(owner) {
            onDispose { owner.viewModelStore.clear() }
        }
        CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
            TaskDetailScreen(
                taskId = open,
                onBack = { taskId = null },
                modifier = modifier,
            )
        }
    }
}

/** Holds the view models of the one task on screen, and nothing after it closes. */
private class TaskStoreOwner : ViewModelStoreOwner {
    override val viewModelStore = ViewModelStore()
}
