package dev.reifold.app.app

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.reifold.app.core.design.theme.AccentOption
import dev.reifold.app.core.design.theme.DisplayDensity
import dev.reifold.app.core.design.theme.ThemeMode
import dev.reifold.app.core.preferences.AppearancePreferences
import dev.reifold.app.core.preferences.AppearanceSettings
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val preferences = AppearancePreferences(application)

    val appearance: StateFlow<AppearanceSettings> = preferences.settings.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AppearanceSettings(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { preferences.setThemeMode(mode) }
    }

    fun setAccent(accent: AccentOption) {
        viewModelScope.launch { preferences.setAccent(accent) }
    }

    fun setDensity(density: DisplayDensity) {
        viewModelScope.launch { preferences.setDensity(density) }
    }
}
