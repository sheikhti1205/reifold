package dev.reifold.app.feature.project

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier

/**
 * Opens one project over the screen that called it. Back returns to that screen
 * before the app-level back leaves for Home, so a project always has one way out.
 */
@Composable
fun ProjectNavigator(
    modifier: Modifier = Modifier,
    content: @Composable (open: (projectId: String, projectName: String) -> Unit) -> Unit,
) {
    var projectId by rememberSaveable { mutableStateOf<String?>(null) }
    var projectName by rememberSaveable { mutableStateOf("") }

    BackHandler(enabled = projectId != null) {
        projectId = null
    }

    val open = projectId
    if (open == null) {
        content { id, name ->
            projectId = id
            projectName = name
        }
    } else {
        ProjectScreen(
            projectId = open,
            projectName = projectName,
            onBack = { projectId = null },
            modifier = modifier,
        )
    }
}
