package dev.reifold.app.feature.work

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.ScreenColumn

/** The project directory: active projects first, archived ones below. */
@Composable
fun WorkScreen(modifier: Modifier = Modifier) {
    ScreenColumn(
        title = stringResource(R.string.work_title),
        supporting = stringResource(R.string.work_supporting),
        modifier = modifier,
    ) {
        Module(title = stringResource(R.string.work_projects)) {
            ModuleMessage(
                title = stringResource(R.string.work_empty_title),
                body = stringResource(R.string.work_empty_body),
            )
        }
        Module(title = stringResource(R.string.work_archived)) {
            ModuleMessage(
                title = stringResource(R.string.work_archive_empty_title),
                body = stringResource(R.string.work_archive_empty_body),
            )
        }
    }
}
