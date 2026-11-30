package dev.reifold.app.core.design.components

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.reifold.app.R
import dev.reifold.app.core.design.theme.Spacing

/**
 * The ReiFold mark: one tile with a peeled corner. Decorative by default, so it
 * carries no description of its own; the surrounding row describes it.
 */
@Composable
fun BrandMark(
    modifier: Modifier = Modifier,
    size: Dp = Spacing.xxl,
) {
    Icon(
        painter = painterResource(R.drawable.ic_reifold_mark),
        contentDescription = null,
        modifier = modifier.size(size),
        tint = MaterialTheme.colorScheme.onSurface,
    )
}
