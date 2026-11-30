package dev.reifold.app.feature.work

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.components.EmptyState
import dev.reifold.app.core.design.components.ScreenColumn

@Composable
fun WorkScreen(modifier: Modifier = Modifier) {
    ScreenColumn(title = stringResource(R.string.work_title), modifier = modifier) {
        EmptyState(
            title = stringResource(R.string.work_empty_title),
            body = stringResource(R.string.work_empty_body),
        )
    }
}
