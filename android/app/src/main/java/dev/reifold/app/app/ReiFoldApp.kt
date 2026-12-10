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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import dev.reifold.app.core.design.components.QuickCaptureDialog
import dev.reifold.app.core.design.components.WorkspaceBar
import dev.reifold.app.core.design.theme.AccentOption
import dev.reifold.app.core.design.theme.DisplayDensity
import dev.reifold.app.core.design.theme.ThemeMode
import dev.reifold.app.core.preferences.AppearanceSettings
import dev.reifold.app.feature.capture.QuickCaptureViewModel
import dev.reifold.app.feature.home.HomeScreen
import dev.reifold.app.feature.inbox.InboxScreen
import dev.reifold.app.feature.mytasks.MyTasksScreen
import dev.reifold.app.feature.work.WorkScreen
import dev.reifold.app.feature.you.YouScreen

/**
 * Root shell. Each destination keeps its own saved state while the user
 * switches between them, and back returns to Home before it leaves the app.
 *
 * Quick capture is hosted once, here, so a screen only has to ask for it and a
 * text shared from another app lands in the same dialog.
 */
@Composable
fun ReiFoldApp(
    appearance: AppearanceSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentOption) -> Unit,
    onDensityChange: (DisplayDensity) -> Unit,
    sharedText: String? = null,
    onSharedTextConsumed: () -> Unit = {},
) {
    var selectedIndex by rememberSaveable { mutableStateOf(0) }
    val selected = TopDestination.entries[selectedIndex]
    val stateHolder = rememberSaveableStateHolder()

    val captureViewModel: QuickCaptureViewModel = viewModel(factory = QuickCaptureViewModel.Factory)
    val captureState by captureViewModel.state.collectAsStateWithLifecycle()
    var captureOpen by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(sharedText) {
        if (sharedText != null) captureOpen = true
    }

    val closeCapture: () -> Unit = {
        captureOpen = false
        onSharedTextConsumed()
    }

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
                    val newTask: () -> Unit = { captureOpen = true }
                    when (selected) {
                        TopDestination.HOME -> HomeScreen(
                            modifier = contentModifier,
                            onNewTask = newTask,
                        )
                        TopDestination.WORK -> WorkScreen(modifier = contentModifier)
                        TopDestination.MY_TASKS -> MyTasksScreen(
                            modifier = contentModifier,
                            onNewTask = newTask,
                        )
                        TopDestination.INBOX -> InboxScreen(modifier = contentModifier)
                        TopDestination.YOU -> YouScreen(
                            appearance = appearance,
                            onThemeModeChange = onThemeModeChange,
                            onAccentChange = onAccentChange,
                            onDensityChange = onDensityChange,
                            modifier = contentModifier,
                        )
                    }
                }
            }
        }
    }

    if (captureOpen) {
        QuickCaptureDialog(
            state = captureState,
            sharedText = sharedText,
            onSelectProject = captureViewModel::selectProject,
            onAdd = { title, note ->
                captureViewModel.capture(title, note) { closeCapture() }
            },
            onDismiss = closeCapture,
        )
    }
}
