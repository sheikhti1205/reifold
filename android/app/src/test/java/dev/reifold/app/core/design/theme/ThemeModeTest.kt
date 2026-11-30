package dev.reifold.app.core.design.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeModeTest {

    @Test
    fun `missing value follows the system`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStoredName(null))
    }

    @Test
    fun `unknown value follows the system`() {
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStoredName("SEPIA"))
    }

    @Test
    fun `stored name round-trips`() {
        ThemeMode.entries.forEach { mode ->
            assertEquals(mode, ThemeMode.fromStoredName(mode.name))
        }
    }
}
