package dev.reifold.app.core.design.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Density changes only how much room a row takes. Every step keeps a row at or
 * above the 48dp touch target, and an unknown stored value falls back to the
 * default instead of leaving the lists without a size.
 */
class DensityTest {

    @Test
    fun `unknown densities fall back to comfortable`() {
        assertEquals(DisplayDensity.COMFORTABLE, DisplayDensity.fromStoredName(null))
        assertEquals(DisplayDensity.COMFORTABLE, DisplayDensity.fromStoredName("WIDE"))
        DisplayDensity.entries.forEach { density ->
            assertEquals(density, DisplayDensity.fromStoredName(density.name))
        }
    }

    @Test
    fun `every density keeps the touch target`() {
        DisplayDensity.entries.forEach { density ->
            assertTrue(
                "$density rows are ${density.rowMinHeight}",
                density.rowMinHeight.value >= 48f,
            )
        }
    }

    @Test
    fun `density grows in one direction`() {
        assertTrue(
            DisplayDensity.COMPACT.rowMinHeight.value <
                DisplayDensity.COMFORTABLE.rowMinHeight.value,
        )
        assertTrue(
            DisplayDensity.COMFORTABLE.rowMinHeight.value <
                DisplayDensity.RELAXED.rowMinHeight.value,
        )
    }
}
