package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import dev.reifold.app.core.design.theme.LocalDisplayDensity
import dev.reifold.app.core.design.theme.Spacing

/**
 * One recorded change: what it happened to and what happened. The row only tells
 * history, so it carries no action and does not look tappable.
 */
@Composable
fun ActivityRow(
    subject: String,
    action: String,
    modifier: Modifier = Modifier,
) {
    val density = LocalDisplayDensity.current
    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = density.rowMinHeight)
            .padding(horizontal = Spacing.lg, vertical = density.rowVerticalPadding),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Text(
            text = subject,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = action,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
