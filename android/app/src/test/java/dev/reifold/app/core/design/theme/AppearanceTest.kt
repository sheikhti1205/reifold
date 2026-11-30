package dev.reifold.app.core.design.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The appearance contract: the chosen theme decides light or dark, the accent
 * owns only the primary roles, and every combination stays readable.
 */
class AppearanceTest {

    private fun contrast(foreground: Color, background: Color): Double {
        val a = foreground.luminance().toDouble()
        val b = background.luminance().toDouble()
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    @Test
    fun `amoled is dark even when the system is light`() {
        val resolved = resolveTheme(ThemeMode.AMOLED, AccentOption.SLATE, systemInDarkTheme = false)
        assertEquals(Color(0xFF000000), resolved.colorScheme.background)
        assertTrue(isDarkTheme(ThemeMode.AMOLED, systemInDarkTheme = false))
    }

    @Test
    fun `light stays light when the system is dark`() {
        val resolved = resolveTheme(ThemeMode.LIGHT, AccentOption.SLATE, systemInDarkTheme = true)
        assertEquals(Color(0xFFFFFFFF), resolved.colorScheme.background)
        assertFalse(isDarkTheme(ThemeMode.LIGHT, systemInDarkTheme = true))
    }

    @Test
    fun `system follows the system setting`() {
        assertTrue(isDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = true))
        assertFalse(isDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = false))
    }

    @Test
    fun `the default accent keeps the neutral scheme`() {
        val resolved = resolveTheme(ThemeMode.LIGHT, AccentOption.SLATE, systemInDarkTheme = false)
        assertEquals(LightScheme.primary, resolved.colorScheme.primary)
        assertEquals(LightScheme.primaryContainer, resolved.colorScheme.primaryContainer)
    }

    @Test
    fun `each accent changes only the primary roles`() {
        AccentOption.entries.forEach { accent ->
            val resolved = resolveTheme(ThemeMode.LIGHT, accent, systemInDarkTheme = false)
            assertEquals(
                "$accent should not touch the canvas",
                LightScheme.surface,
                resolved.colorScheme.surface,
            )
            assertEquals(
                "$accent should own its primary",
                LightAccents.getValue(accent).primary,
                resolved.colorScheme.primary,
            )
        }
    }

    @Test
    fun `accent text and containers pass aa in every theme`() {
        val modes = listOf(
            ThemeMode.LIGHT to "light",
            ThemeMode.DARK to "dark",
            ThemeMode.AMOLED to "amoled",
        )
        AccentOption.entries.forEach { accent ->
            modes.forEach { (mode, label) ->
                val scheme = resolveTheme(mode, accent, systemInDarkTheme = false).colorScheme
                val where = "$label $accent"
                assertTrue(
                    "$where accent on the canvas is ${contrast(scheme.primary, scheme.background)}",
                    contrast(scheme.primary, scheme.background) >= 4.5,
                )
                assertTrue(
                    "$where text on the accent is ${contrast(scheme.onPrimary, scheme.primary)}",
                    contrast(scheme.onPrimary, scheme.primary) >= 4.5,
                )
                assertTrue(
                    "$where text on the accent container is " +
                        contrast(scheme.onPrimaryContainer, scheme.primaryContainer),
                    contrast(scheme.onPrimaryContainer, scheme.primaryContainer) >= 4.5,
                )
            }
        }
    }

    @Test
    fun `unknown accents fall back to the neutral default`() {
        assertEquals(AccentOption.SLATE, AccentOption.fromStoredName(null))
        assertEquals(AccentOption.SLATE, AccentOption.fromStoredName("NEON"))
        AccentOption.entries.forEach { accent ->
            assertEquals(accent, AccentOption.fromStoredName(accent.name))
        }
    }
}
