package dev.reifold.app.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.navigationsuite.NavigationSuiteScaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import dev.reifold.app.core.design.components.WorkspaceBar
import dev.reifold.app.core.design.theme.AccentOption
import dev.reifold.app.core.design.theme.ThemeMode
import dev.reifold.app.core.preferences.AppearanceSettings
import dev.reifold.app.feature.home.HomeScreen
import dev.reifold.app.feature.inbox.InboxScreen
import dev.reifold.app.feature.mytasks.MyTasksScreen
import dev.reifold.app.feature.work.WorkScreen
import dev.reifold.app.feature.you.YouScreen

/**
 * Root shell. Each destination keeps its own saved state while the user
 * switches between them, and back returns to Home before it leaves the app.
 */
@Composable
fun ReiFoldApp(
    appearance: AppearanceSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentOption) -> Unit,
) {
    var selectedIndex by rememberSaveable { mutableStateOf(0) }
    val selected = TopDestination.entries[selectedIndex]
    val stateHolder = rememberSaveableStateHolder()

    BackHandler(enabled = selected != TopDestination.HOME) {
        selectedIndex = TopDestination.HOME.ordinal
    }

    NavigationSuiteScaffold(
        navigationSuiteItems = {
            TopDestination.entries.forEach { destination ->
                item(
                    selected = destination == selected,
                    onClick = { selectedIndex = destination.ordinal },
                    icon = {
                        Icon(
                            painter = painterResource(destination.iconRes),
                            contentDescription = null,
                        )
                    },
                    label = { Text(stringResource(destination.labelRes)) },
                    alwaysShowLabel = true,
                )
            }
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                    ),
                ),
        ) {
            WorkspaceBar()
            Box(modifier = Modifier.weight(1f)) {
                stateHolder.SaveableStateProvider(selected.name) {
                    val contentModifier = Modifier.fillMaxSize()
                    when (selected) {
                        TopDestination.HOME -> HomeScreen(modifier = contentModifier)
                        TopDestination.WORK -> WorkScreen(modifier = contentModifier)
                        TopDestination.MY_TASKS -> MyTasksScreen(modifier = contentModifier)
                        TopDestination.INBOX -> InboxScreen(modifier = contentModifier)
                        TopDestination.YOU -> YouScreen(
                            appearance = appearance,
                            onThemeModeChange = onThemeModeChange,
                            onAccentChange = onAccentChange,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }
}
