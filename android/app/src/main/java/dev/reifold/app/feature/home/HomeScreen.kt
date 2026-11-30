package dev.reifold.app.feature.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import dev.reifold.app.R
import dev.reifold.app.core.design.components.EmptyState
import dev.reifold.app.core.design.components.ScreenColumn
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    val today = remember { LocalDate.now() }
    val date = remember(today) {
        today.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL))
    }

    ScreenColumn(
        title = stringResource(R.string.home_title),
        supporting = date,
        modifier = modifier,
    ) {
        EmptyState(
            title = stringResource(R.string.home_empty_title),
            body = stringResource(R.string.home_empty_body),
        )
    }
}
