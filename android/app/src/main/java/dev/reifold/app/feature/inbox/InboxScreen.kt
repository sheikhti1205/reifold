package dev.reifold.app.feature.inbox

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.components.EmptyState
import dev.reifold.app.core.design.components.ScreenColumn

@Composable
fun InboxScreen(modifier: Modifier = Modifier) {
    ScreenColumn(title = stringResource(R.string.inbox_title), modifier = modifier) {
        EmptyState(
            title = stringResource(R.string.inbox_empty_title),
            body = stringResource(R.string.inbox_empty_body),
        )
    }
}
