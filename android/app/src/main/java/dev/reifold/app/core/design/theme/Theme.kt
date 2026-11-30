package dev.reifold.app.core.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.MaterialTheme

@Composable
fun ReiFoldTheme(
    themeMode: ThemeMode,
    accent: AccentOption = AccentOption.SLATE,
    content: @Composable () -> Unit,
) {
    val resolved = resolveTheme(
        themeMode = themeMode,
        accent = accent,
        systemInDarkTheme = isSystemInDarkTheme(),
    )

    CompositionLocalProvider(LocalSemanticColors provides resolved.semanticColors) {
        MaterialTheme(
            colorScheme = resolved.colorScheme,
            typography = ReiFoldTypography,
            shapes = ReiFoldShapes,
            content = content,
        )
    }
}
