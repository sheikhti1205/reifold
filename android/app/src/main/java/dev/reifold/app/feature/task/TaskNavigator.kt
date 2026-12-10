package dev.reifold.app.feature.task

import android.app.Application
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.HasDefaultViewModelProviderFactory
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner

/** The width at which a task sits beside its list instead of replacing it. */
private val SupportingPaneBreakpoint = 840.dp

/** The room the detail keeps beside the list. The list keeps at least 360dp. */
private val SupportingPaneWidth = 400.dp

/**
 * Opens one task over the screen that called it. Back returns to that screen, so
 * a task opened from Home, My Tasks or a project always leaves the way it came.
 *
 * An expanded window keeps the list in place and puts the task beside it, so the
 * next task is one tap away and the list does not lose its scroll position. A
 * phone, and a medium window where the shell has already given room to its rail,
 * still opens the task over the list.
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

    // The breakpoint is the window, not the room left beside the rail: the shell
    // gives up 80dp to the rail, and the list must still keep 360dp.
    val beside = LocalConfiguration.current.screenWidthDp >= SupportingPaneBreakpoint.value
    val open = taskId
    if (beside) {
        Row(modifier = modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                content { id -> taskId = id }
            }
            if (open != null) {
                VerticalDivider(modifier = Modifier.fillMaxHeight())
                key(open) {
                    TaskDetailHost(
                        taskId = open,
                        onBack = { taskId = null },
                        modifier = Modifier.width(SupportingPaneWidth).fillMaxHeight(),
                    )
                }
            }
        }
    } else if (open == null) {
        content { id -> taskId = id }
    } else {
        key(open) {
            TaskDetailHost(
                taskId = open,
                onBack = { taskId = null },
                modifier = modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * The task screen with a view model store of its own. Closing the task takes the
 * model with it. On the activity's store the model outlived the screen, and a
 * task deleted and then restored carried its deleted flag into the next open,
 * where the screen closed itself again before it could be read.
 */
@Composable
private fun TaskDetailHost(
    taskId: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // A store of its own needs the application handed to it explicitly. Without
    // that, a factory that reads the application from its extras has nothing to
    // read, and opening the task takes the app down. Everything else comes from
    // the owner above, so saved state and arguments still resolve.
    val application = LocalContext.current.applicationContext as Application
    val parentExtras = (LocalViewModelStoreOwner.current as? HasDefaultViewModelProviderFactory)
        ?.defaultViewModelCreationExtras
        ?: CreationExtras.Empty
    val owner = remember(taskId) {
        TaskStoreOwner(
            MutableCreationExtras(parentExtras).apply { set(APPLICATION_KEY, application) },
        )
    }
    DisposableEffect(owner) {
        onDispose { owner.viewModelStore.clear() }
    }
    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
        TaskDetailScreen(
            taskId = taskId,
            onBack = onBack,
            modifier = modifier,
        )
    }
}

/** Holds the view models of the one task on screen, and nothing after it closes. */
private class TaskStoreOwner(
    override val defaultViewModelCreationExtras: CreationExtras,
) : ViewModelStoreOwner, HasDefaultViewModelProviderFactory {
    override val viewModelStore = ViewModelStore()
}
