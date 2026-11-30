package dev.reifold.app.feature.mytasks

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.ScreenColumn

/**
 * My Tasks is the flat list behind every project. Home answers what today asks
 * of you; this answers what exists.
 */
@Composable
fun MyTasksScreen(modifier: Modifier = Modifier) {
    ScreenColumn(
        title = stringResource(R.string.my_tasks_title),
        supporting = stringResource(R.string.my_tasks_supporting),
        modifier = modifier,
    ) {
        Module(title = stringResource(R.string.my_tasks_all)) {
            ModuleMessage(
                title = stringResource(R.string.my_tasks_empty_title),
                body = stringResource(R.string.my_tasks_empty_body),
            )
        }
    }
}
