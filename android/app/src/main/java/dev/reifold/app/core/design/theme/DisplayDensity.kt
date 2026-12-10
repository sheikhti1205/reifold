package dev.reifold.app.core.design.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.reifold.app.R

/**
 * How tightly the lists pack their rows. Density changes the space a row takes,
 * never the size of its text, because text follows the system font scale that the
 * person already set. Every step keeps a row at or above the 48dp touch target.
 */
enum class DisplayDensity(
    val labelRes: Int,
    val rowMinHeight: Dp,
    val rowVerticalPadding: Dp,
) {
    COMPACT(R.string.density_compact, 48.dp, 4.dp),
    COMFORTABLE(R.string.density_comfortable, 56.dp, 8.dp),
    RELAXED(R.string.density_relaxed, 72.dp, 14.dp),
    ;

    companion object {
        val DEFAULT = COMFORTABLE

        fun fromStoredName(name: String?): DisplayDensity =
            entries.firstOrNull { it.name == name } ?: DEFAULT
    }
}

/** The density the visible lists draw with; the appearance setting owns its value. */
val LocalDisplayDensity = staticCompositionLocalOf { DisplayDensity.DEFAULT }
