package dev.reifold.app.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import dev.reifold.app.R
import dev.reifold.app.core.design.theme.ReiFoldTheme
import dev.reifold.app.core.design.theme.ThemeMode
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.feature.work.StatusEditDialog
import dev.reifold.app.feature.work.StatusesDialog
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * The status editor only offers a delete the store would accept, and says why
 * when it does not. A refusal from the store belongs where the person is
 * looking, inside the statuses dialog, rather than on the screen it covers.
 */
@RunWith(AndroidJUnit4::class)
class StatusDialogTest {

    @get:Rule
    val compose = createComposeRule()

    private fun status(
        id: String,
        name: String,
        category: StatusCategory,
        sortOrder: Int,
    ) = ProjectStatusEntity(
        id = id,
        projectId = "project",
        name = name,
        category = category,
        sortOrder = sortOrder,
    )

    @Composable
    private fun Theme(content: @Composable () -> Unit) {
        ReiFoldTheme(themeMode = ThemeMode.LIGHT) { content() }
    }

    @Test
    fun theOnlyStatusOfItsKindOffersNoDelete() {
        compose.setContent {
            Theme {
                StatusEditDialog(
                    status = status("done", "Done", StatusCategory.DONE, 1),
                    onDismiss = {},
                    onSave = { _, _, _ -> },
                    onDelete = {},
                    deleteBlockedBy = R.string.status_delete_blocked_done,
                )
            }
        }

        compose.onNodeWithText("This is the only status that can finish work, so it stays.")
            .performScrollTo()
            .assertIsDisplayed()
        compose.onNodeWithText("Delete status").assertDoesNotExist()
    }

    @Test
    fun aStatusWithAnotherOfItsKindOffersDelete() {
        compose.setContent {
            Theme {
                StatusEditDialog(
                    status = status("open", "To do", StatusCategory.NOT_STARTED, 0),
                    onDismiss = {},
                    onSave = { _, _, _ -> },
                    onDelete = {},
                )
            }
        }

        compose.onNodeWithText("Delete status").assertIsDisplayed()
    }

    @Test
    fun aRefusalIsShownInsideTheStatusesDialog() {
        // Enough columns to overflow the dialog's scroll area, so the last one
        // can only be reached by scrolling and a banner inside the scroll would
        // leave the screen.
        val statuses = (1..20).map { position ->
            status(
                id = "status-$position",
                name = "Column $position",
                category = if (position == 20) StatusCategory.DONE else StatusCategory.ACTIVE,
                sortOrder = position,
            )
        }
        compose.setContent {
            Theme {
                StatusesDialog(
                    statuses = statuses,
                    failure = "This status cannot be deleted.",
                    onDismissFailure = {},
                    onDismiss = {},
                    onEdit = {},
                    onMove = { _, _ -> },
                    onAdd = {},
                )
            }
        }

        compose.onNodeWithText("Column 20").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("This status cannot be deleted.").assertIsDisplayed()
    }
}
