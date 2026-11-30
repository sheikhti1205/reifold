package dev.reifold.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.app.AppViewModel
import dev.reifold.app.app.ReiFoldApp
import dev.reifold.app.core.design.theme.ReiFoldTheme
import dev.reifold.app.core.design.theme.isDarkTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: AppViewModel = viewModel()
            val appearance by viewModel.appearance.collectAsStateWithLifecycle()
            val dark = isDarkTheme(appearance.themeMode, isSystemInDarkTheme())

            // System bar icons follow the app theme, not only the device setting.
            SideEffect {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }

            ReiFoldTheme(
                themeMode = appearance.themeMode,
                accent = appearance.accent,
            ) {
                ReiFoldApp(
                    appearance = appearance,
                    onThemeModeChange = viewModel::setThemeMode,
                    onAccentChange = viewModel::setAccent,
                )
            }
        }
    }
}
