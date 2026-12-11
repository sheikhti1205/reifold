package dev.reifold.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.core.design.components.NameDialog
import dev.reifold.app.core.design.components.QuickCaptureDialog
import dev.reifold.app.core.design.components.TextDialog
import dev.reifold.app.core.design.components.ViewOption
import dev.reifold.app.core.design.components.ViewOptionsSheet
import dev.reifold.app.core.design.theme.ReiFoldTheme
import dev.reifold.app.core.design.theme.ThemeMode
import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.data.local.entity.FolderEntity
import dev.reifold.app.data.local.entity.ProjectEntity
import dev.reifold.app.data.view.GroupBy
import dev.reifold.app.data.view.TaskSort
import dev.reifold.app.data.view.ViewConfig
import dev.reifold.app.feature.capture.QuickCaptureViewModel
import dev.reifold.app.feature.work.ProjectEditDialog
import java.time.Instant
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The edit dialogs keep what was typed. Android can take the process away while
 * a dialog is open, and the shell restores the dialog; the field has to come back
 * with the words that were in it, or the person loses work they were in the
 * middle of writing.
 */
@RunWith(AndroidJUnit4::class)
class EditRestorationTest {

    @get:Rule
    val compose = createComposeRule()

    private val at = Instant.parse("2026-12-11T01:00:00Z")

    private fun project() = ProjectEntity(
        id = "project",
        workspaceId = "workspace",
        name = "Launch",
        sortKey = 0.0,
        createdAt = at,
        updatedAt = at,
    )

    @Composable
    private fun Theme(content: @Composable () -> Unit) {
        ReiFoldTheme(themeMode = ThemeMode.LIGHT) { content() }
    }

    @Test
    fun aTypedNameSurvivesRestoration() {
        val tester = StateRestorationTester(compose)
        tester.setContent {
            Theme {
                NameDialog(
                    title = "New project",
                    label = "Project name",
                    confirmLabel = "Create",
                    maxLength = 80,
                    onDismiss = {},
                    onConfirm = {},
                )
            }
        }

        compose.onNode(hasSetTextAction()).performTextInput("Errands")
        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Errands").assertExists()
    }

    @Test
    fun aTypedNoteSurvivesRestoration() {
        val tester = StateRestorationTester(compose)
        tester.setContent {
            Theme {
                TextDialog(
                    title = "Note",
                    label = "Note",
                    confirmLabel = "Save",
                    initialValue = "",
                    maxLength = 2000,
                    onDismiss = {},
                    onConfirm = {},
                )
            }
        }

        compose.onNode(hasSetTextAction()).performTextInput("Two pages")
        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Two pages").assertExists()
    }

    @Test
    fun aTypedCaptureSurvivesRestoration() {
        val state = QuickCaptureViewModel.UiState(
            projects = listOf(project()),
            selectedProjectId = "project",
        )
        val tester = StateRestorationTester(compose)
        tester.setContent {
            Theme {
                QuickCaptureDialog(
                    state = state,
                    sharedText = null,
                    onSelectProject = {},
                    onAdd = { _, _ -> },
                    onDismiss = {},
                )
            }
        }

        compose.onAllNodes(hasSetTextAction())[0].performTextInput("Draft the brief")
        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Draft the brief").assertExists()
    }

    @Test
    fun aTypedProjectEditSurvivesRestoration() {
        val folder = FolderEntity(
            id = "folder",
            workspaceId = "workspace",
            name = "This quarter",
            createdAt = at,
            updatedAt = at,
        )
        val tester = StateRestorationTester(compose)
        tester.setContent {
            Theme {
                ProjectEditDialog(
                    project = project(),
                    folders = listOf(folder),
                    onDismiss = {},
                    onSave = { _, _, _, _, _ -> },
                )
            }
        }

        compose.onAllNodes(hasSetTextAction())[0].performTextReplacement("Launch day")
        compose.onAllNodes(hasSetTextAction())[1].performTextReplacement("Ship on Friday")
        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Launch day").assertExists()
        compose.onNodeWithText("Ship on Friday").assertExists()
    }

    @Test
    fun aTypedViewNameSurvivesRestoration() {
        val tester = StateRestorationTester(compose)
        tester.setContent {
            Theme {
                ViewOptionsSheet(
                    layout = LayoutType.LIST,
                    initialSort = TaskSort.DEFAULT,
                    initialGroup = GroupBy.NONE,
                    initialVisible = ViewConfig.DEFAULT_VISIBLE,
                    viewId = "view",
                    views = listOf(ViewOption(id = "view", name = "My view")),
                    onSelectView = {},
                    onCreateView = {},
                    onRenameView = {},
                    onResetView = {},
                    onDeleteView = {},
                    onApply = { _, _, _ -> },
                    onDismiss = {},
                )
            }
        }

        compose.onNodeWithText("Rename").performClick()
        compose.onAllNodes(hasSetTextAction())[0].performTextReplacement("Errands")
        tester.emulateSavedInstanceStateRestore()

        compose.onNodeWithText("Errands").assertExists()
    }
}
