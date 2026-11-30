package dev.reifold.app.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dev.reifold.app.core.design.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

data class AppearanceSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
)

private val Context.appearanceDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "appearance",
)

/** Persists small appearance preferences that must survive relaunch. */
class AppearancePreferences(context: Context) {

    private val dataStore = context.applicationContext.appearanceDataStore
    private val themeModeKey = stringPreferencesKey("theme_mode")

    val settings: Flow<AppearanceSettings> = dataStore.data.map { preferences ->
        AppearanceSettings(
            themeMode = ThemeMode.fromStoredName(preferences[themeModeKey]),
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { preferences ->
            preferences[themeModeKey] = mode.name
        }
    }
}
