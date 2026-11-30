package dev.reifold.app.core.design.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG 2.1 AA for body text (4.5:1) and large or non-text elements (3:1). */
class ContrastTest {

    private fun contrast(foreground: Color, background: Color): Double {
        val a = foreground.luminance().toDouble()
        val b = background.luminance().toDouble()
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun assertBody(foreground: Color, background: Color, label: String) {
        val ratio = contrast(foreground, background)
        assertTrue("$label is $ratio, below 4.5:1", ratio >= 4.5)
    }

    @Test
    fun lightTextPairsPassAa() {
        assertBody(LightScheme.onBackground, LightScheme.background, "light body text")
        assertBody(LightScheme.onSurfaceVariant, LightScheme.background, "light secondary text")
        assertBody(LightScheme.primary, LightScheme.background, "light accent text")
        assertBody(LightScheme.error, LightScheme.background, "light danger text")
        assertBody(LightSemanticColors.success, LightScheme.background, "light success text")
        assertBody(LightSemanticColors.warning, LightScheme.background, "light warning text")
    }

    @Test
    fun lightControlsPassAa() {
        assertBody(LightScheme.onPrimary, LightScheme.primary, "light text on accent")
        assertBody(LightScheme.onError, LightScheme.error, "light text on danger")
        assertBody(LightSemanticColors.focus, LightScheme.background, "light focus ring")
    }

    @Test
    fun darkTextPairsPassAa() {
        assertBody(DarkScheme.onBackground, DarkScheme.background, "dark body text")
        assertBody(DarkScheme.onSurfaceVariant, DarkScheme.background, "dark secondary text")
        assertBody(DarkScheme.primary, DarkScheme.background, "dark accent text")
        assertBody(DarkSemanticColors.success, DarkScheme.background, "dark success text")
        assertBody(DarkSemanticColors.warning, DarkScheme.background, "dark warning text")
        assertBody(DarkSemanticColors.danger, DarkScheme.background, "dark danger text")
    }

    @Test
    fun amoledTextPairsPassAa() {
        assertBody(AmoledScheme.onBackground, AmoledScheme.background, "amoled body text")
        assertBody(AmoledScheme.onSurfaceVariant, AmoledScheme.background, "amoled secondary text")
        assertBody(AmoledSemanticColors.success, AmoledScheme.background, "amoled success text")
        assertBody(AmoledSemanticColors.warning, AmoledScheme.background, "amoled warning text")
        assertBody(AmoledSemanticColors.danger, AmoledScheme.background, "amoled danger text")
    }
}
