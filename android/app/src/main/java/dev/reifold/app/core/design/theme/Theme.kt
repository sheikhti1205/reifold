package dev.reifold.app.core.design.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme

@Composable
fun ReiFoldTheme(
    themeMode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val colorScheme = when (themeMode) {
        ThemeMode.LIGHT -> LightScheme
        ThemeMode.DARK -> DarkScheme
        ThemeMode.AMOLED -> AmoledScheme
        ThemeMode.SYSTEM -> if (isSystemInDarkTheme()) DarkScheme else LightScheme
    }
    val semanticColors = when (themeMode) {
        ThemeMode.LIGHT -> LightSemanticColors
        ThemeMode.DARK -> DarkSemanticColors
        ThemeMode.AMOLED -> AmoledSemanticColors
        ThemeMode.SYSTEM -> if (isSystemInDarkTheme()) DarkSemanticColors else LightSemanticColors
    }

    CompositionLocalProvider(LocalSemanticColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = ReiFoldTypography,
            shapes = ReiFoldShapes,
            content = content,
        )
    }
}
