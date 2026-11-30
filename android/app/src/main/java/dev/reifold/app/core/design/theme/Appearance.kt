package dev.reifold.app.core.design.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/** The colour scheme and semantic roles that one appearance choice produces. */
@Immutable
internal data class ResolvedTheme(
    val colorScheme: ColorScheme,
    val semanticColors: SemanticColors,
)

/** Which theme resolves to light or dark. */
internal fun isDarkTheme(themeMode: ThemeMode, systemInDarkTheme: Boolean): Boolean =
    when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.SYSTEM -> systemInDarkTheme
    }

/** The colour a swatch shows for an accent under the chosen theme. */
internal fun accentPreviewColor(
    accent: AccentOption,
    themeMode: ThemeMode,
    systemInDarkTheme: Boolean,
): Color = when {
    themeMode == ThemeMode.AMOLED -> AmoledAccents.getValue(accent).primary
    isDarkTheme(themeMode, systemInDarkTheme) -> DarkAccents.getValue(accent).primary
    else -> LightAccents.getValue(accent).primary
}

/**
 * Resolves the stored appearance into colours. Kept free of composition so the
 * mapping can be tested directly: AMOLED is always dark, Light is always light,
 * and the accent only replaces the primary roles.
 */
internal fun resolveTheme(
    themeMode: ThemeMode,
    accent: AccentOption,
    systemInDarkTheme: Boolean,
): ResolvedTheme {
    val dark = isDarkTheme(themeMode, systemInDarkTheme)
    val base = when {
        themeMode == ThemeMode.AMOLED -> AmoledScheme
        dark -> DarkScheme
        else -> LightScheme
    }
    val tones = when {
        themeMode == ThemeMode.AMOLED -> AmoledAccents.getValue(accent)
        dark -> DarkAccents.getValue(accent)
        else -> LightAccents.getValue(accent)
    }
    val semantics = when {
        themeMode == ThemeMode.AMOLED -> AmoledSemanticColors
        dark -> DarkSemanticColors
        else -> LightSemanticColors
    }
    return ResolvedTheme(
        colorScheme = base.copy(
            primary = tones.primary,
            onPrimary = tones.onPrimary,
            primaryContainer = tones.primaryContainer,
            onPrimaryContainer = tones.onPrimaryContainer,
            inversePrimary = tones.inversePrimary,
        ),
        semanticColors = semantics,
    )
}
