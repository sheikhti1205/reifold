package dev.reifold.app.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.reifold.app.core.design.theme.AccentOption
import dev.reifold.app.core.design.theme.DisplayDensity
import dev.reifold.app.core.design.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: AccentOption = AccentOption.SLATE,
    val density: DisplayDensity = DisplayDensity.DEFAULT,
)

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "appearance",
)

/** Persists small appearance preferences that must survive relaunch. */
class AppearancePreferences(context: Context) {

    private val dataStore = context.applicationContext.appearanceDataStore
    private val themeModeKey = stringPreferencesKey("theme_mode")
    private val accentKey = stringPreferencesKey("accent")
    private val densityKey = stringPreferencesKey("density")

    val settings: Flow<AppearanceSettings> = dataStore.data.map { preferences ->
        AppearanceSettings(
            themeMode = ThemeMode.fromStoredName(preferences[themeModeKey]),
            accent = AccentOption.fromStoredName(preferences[accentKey]),
            density = DisplayDensity.fromStoredName(preferences[densityKey]),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[themeModeKey] = mode.name
        }
    }

    suspend fun setAccent(accent: AccentOption) {
        dataStore.edit { preferences ->
            preferences[accentKey] = accent.name
        }
    }

    suspend fun setDensity(density: DisplayDensity) {
        dataStore.edit { preferences ->
            preferences[densityKey] = density.name
        }
    }
}
