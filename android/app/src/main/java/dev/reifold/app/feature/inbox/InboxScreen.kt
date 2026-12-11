package dev.reifold.app.feature.inbox

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.R
import dev.reifold.app.core.design.components.ActivityRow
import dev.reifold.app.core.design.components.LoadingRow
import dev.reifold.app.core.design.components.Module
import dev.reifold.app.core.design.components.ModuleMessage
import dev.reifold.app.core.design.components.RowSeparator
import dev.reifold.app.core.design.components.ScreenColumn
import dev.reifold.app.core.design.formatDate
import dev.reifold.app.core.model.ActivityEventType
import java.time.LocalDate

/** A record of what changed, grouped by the day it happened. */
@Composable
fun InboxScreen(
    modifier: Modifier = Modifier,
    viewModel: InboxViewModel = viewModel(factory = InboxViewModel.Factory),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    LifecycleResumeEffect(viewModel) {
        viewModel.refreshDay()
        onPauseOrDispose { }
    }

    ScreenColumn(
        title = stringResource(R.string.inbox_title),
        supporting = stringResource(R.string.inbox_supporting),
        modifier = modifier,
    ) {
        when {
            state.loading -> Module(title = stringResource(R.string.inbox_activity)) {
                LoadingRow(stringResource(R.string.inbox_loading))
            }
            state.days.isEmpty() -> Module(title = stringResource(R.string.inbox_activity)) {
                ModuleMessage(
                    title = stringResource(R.string.inbox_empty_title),
                    body = stringResource(R.string.inbox_empty_body),
                )
            }
            else -> state.days.forEach { day ->
                Module(title = dayLabel(day.date, state.today)) {
                    day.entries.forEachIndexed { index, entry ->
                        if (index > 0) {
                            RowSeparator()
                        }
                        ActivityRow(
                            subject = entry.subject,
                            action = stringResource(actionLabel(entry.type)),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun dayLabel(date: LocalDate, today: LocalDate): String = when (date) {
    today -> stringResource(R.string.inbox_today)
    today.minusDays(1) -> stringResource(R.string.inbox_yesterday)
    else -> formatDate(date)
}

@StringRes
private fun actionLabel(type: ActivityEventType): Int = when (type) {
    ActivityEventType.CREATED -> R.string.activity_created
    ActivityEventType.UPDATED -> R.string.activity_updated
    ActivityEventType.COMPLETED -> R.string.activity_completed
    ActivityEventType.REOPENED -> R.string.activity_reopened
    ActivityEventType.ARCHIVED -> R.string.activity_archived
    ActivityEventType.RESTORED -> R.string.activity_restored
    ActivityEventType.DELETED -> R.string.activity_deleted
    ActivityEventType.REMINDER_SET -> R.string.activity_reminder_set
    ActivityEventType.REMINDER_CLEARED -> R.string.activity_reminder_cleared
}
