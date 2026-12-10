package dev.reifold.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.app.AppViewModel
import dev.reifold.app.app.ReiFoldApp
import dev.reifold.app.core.design.theme.ReiFoldTheme
import dev.reifold.app.core.design.theme.isDarkTheme

class MainActivity : ComponentActivity() {

    /**
     * Text handed over by another app's share sheet. It is held as Compose state
     * so the capture dialog opens as soon as it arrives, including when the app
     * was already running, and written to the saved state because a share that
     * arrives just before the process is killed should still open the dialog.
     */
    private var sharedText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        sharedText = savedInstanceState?.getString(KEY_SHARED_TEXT) ?: readShare(intent)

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
                density = appearance.density,
            ) {
                ReiFoldApp(
                    appearance = appearance,
                    onThemeModeChange = viewModel::setThemeMode,
                    onAccentChange = viewModel::setAccent,
                    onDensityChange = viewModel::setDensity,
                    sharedText = sharedText,
                    onSharedTextConsumed = { sharedText = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        sharedText = readShare(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_SHARED_TEXT, sharedText)
    }

    private fun readShare(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        if (intent.type?.startsWith("text/") != true) return null
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return null
        return text.trim().takeIf { it.isNotEmpty() }
    }

    private companion object {
        const val KEY_SHARED_TEXT = "shared_text"
    }
}
