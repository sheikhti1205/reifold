package dev.reifold.app.app

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        // A phone keeps the bottom bar; anything wider moves the destinations
        // into a rail beside the content. Both are laid out beside the content
        // rather than over it, so no screen can end up with its last row behind
        // a navigation bar.
        val useRail = maxWidth >= 600.dp
        val newTask: () -> Unit = { captureOpen = true }
        val choose: (TopDestination) -> Unit = { selectedIndex = it.ordinal }

        if (useRail) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Top + WindowInsetsSides.Horizontal,
                        ),
                    ),
            ) {
                NavigationRail(
                    modifier = Modifier.windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
                    ),
                ) {
                    TopDestination.entries.forEach { destination ->
                        NavigationRailItem(
                            selected = destination == selected,
                            onClick = { choose(destination) },
                            icon = { DestinationIcon(destination) },
                            label = { Text(stringResource(destination.labelRes)) },
                        )
                    }
                }
                ShellContent(
                    selected = selected,
                    stateHolder = stateHolder,
                    appearance = appearance,
                    onThemeModeChange = onThemeModeChange,
                    onAccentChange = onAccentChange,
                    onDensityChange = onDensityChange,
                    onNewTask = newTask,
                    onOpenWork = { choose(TopDestination.WORK) },
                    modifier = Modifier
                        .weight(1f)
                        .windowInsetsPadding(
                            WindowInsets.safeDrawing.only(WindowInsetsSides.Bottom),
                        ),
                )
            }
        } else {
            Scaffold(
                bottomBar = {
                    NavigationBar {
                        TopDestination.entries.forEach { destination ->
                            NavigationBarItem(
                                selected = destination == selected,
                                onClick = { choose(destination) },
                                icon = { DestinationIcon(destination) },
                                label = { Text(stringResource(destination.labelRes)) },
                                alwaysShowLabel = true,
                            )
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.background,
            ) { padding ->
                ShellContent(
                    selected = selected,
                    stateHolder = stateHolder,
                    appearance = appearance,
                    onThemeModeChange = onThemeModeChange,
                    onAccentChange = onAccentChange,
                    onDensityChange = onDensityChange,
                    onNewTask = newTask,
                    onOpenWork = { choose(TopDestination.WORK) },
                    modifier = Modifier.padding(padding),
                )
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

/** The chosen destination with its own kept state and the workspace bar above it. */
@Composable
private fun ShellContent(
    selected: TopDestination,
    stateHolder: SaveableStateHolder,
    appearance: AppearanceSettings,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAccentChange: (AccentOption) -> Unit,
    onDensityChange: (DisplayDensity) -> Unit,
    onNewTask: () -> Unit,
    onOpenWork: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier.fillMaxSize()) {
        WorkspaceBar()
        Box(modifier = Modifier.weight(1f)) {
            stateHolder.SaveableStateProvider(selected.name) {
                val contentModifier = Modifier.fillMaxSize()
                when (selected) {
                    TopDestination.HOME -> HomeScreen(
                        modifier = contentModifier,
                        onNewTask = onNewTask,
                        onOpenWork = onOpenWork,
                    )
                    TopDestination.WORK -> WorkScreen(modifier = contentModifier)
                    TopDestination.MY_TASKS -> MyTasksScreen(
                        modifier = contentModifier,
                        onNewTask = onNewTask,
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

@Composable
private fun DestinationIcon(destination: TopDestination) {
    Icon(
        painter = painterResource(destination.iconRes),
        contentDescription = null,
    )
}
