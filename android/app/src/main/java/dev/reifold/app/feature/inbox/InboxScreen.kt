package dev.reifold.app.feature.inbox

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.ScreenColumn

/** A record of what changed, grouped by the day it happened. */
@Composable
fun InboxScreen(modifier: Modifier = Modifier) {
    ScreenColumn(
        title = stringResource(R.string.inbox_title),
        supporting = stringResource(R.string.inbox_supporting),
        modifier = modifier,
    ) {
        Module(title = stringResource(R.string.inbox_today)) {
            ModuleMessage(
                title = stringResource(R.string.inbox_empty_title),
                body = stringResource(R.string.inbox_empty_body),
            )
        }
    }
}
