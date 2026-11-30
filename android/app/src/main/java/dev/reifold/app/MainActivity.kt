package dev.reifold.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.app.AppViewModel
import dev.reifold.app.app.ReiFoldApp
import dev.reifold.app.core.design.theme.ReiFoldTheme

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: AppViewModel = viewModel()
            val appearance by viewModel.appearance.collectAsStateWithLifecycle()

            ReiFoldTheme(themeMode = appearance.themeMode) {
                ReiFoldApp(
                    appearance = appearance,
                    onThemeModeChange = viewModel::setThemeMode,
                )
            }
        }
    }
}
