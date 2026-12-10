package dev.reifold.app.core.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme

@Composable
fun ReiFoldTheme(
    themeMode: ThemeMode,
    accent: AccentOption = AccentOption.SLATE,
    density: DisplayDensity = DisplayDensity.DEFAULT,
    content: @Composable () -> Unit,
) {
    val resolved = resolveTheme(
        themeMode = themeMode,
        accent = accent,
        systemInDarkTheme = isSystemInDarkTheme(),
    )

    CompositionLocalProvider(
        LocalSemanticColors provides resolved.semanticColors,
        LocalDisplayDensity provides density,
    ) {
        MaterialTheme(
            colorScheme = resolved.colorScheme,
            // Expressive springs: movement settles with a small overshoot, while
            // colour and alpha keep the calmer effects specs.
            motionScheme = MotionScheme.expressive(),
            typography = ReiFoldTypography,
            shapes = ReiFoldShapes,
            content = content,
        )
    }
}
