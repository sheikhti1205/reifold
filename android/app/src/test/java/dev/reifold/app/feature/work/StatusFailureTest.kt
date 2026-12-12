package dev.reifold.app.feature.work

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The screen holds one message, so a status refusal must only reach the dialog
 * of the project that produced it. A refusal that followed the person to the
 * next project's dialog would name a status that dialog does not show.
 */
class StatusFailureTest {

    @Test
    fun aRefusalReachesItsOwnProjectsDialog() {
        assertTrue(statusFailureBelongsTo("project-a", "project-a", isStatusFailure = true))
    }

    @Test
    fun aRefusalDoesNotFollowToAnotherProjectsDialog() {
        assertFalse(statusFailureBelongsTo("project-b", "project-a", isStatusFailure = true))
    }

    @Test
    fun anOrdinaryMessageNeverOpensInsideTheDialog() {
        assertFalse(statusFailureBelongsTo("project-a", "project-a", isStatusFailure = false))
    }

    @Test
    fun aFailureWithoutAnOpenDialogStaysOnTheScreen() {
        assertFalse(statusFailureBelongsTo(null, "project-a", isStatusFailure = true))
    }
}
