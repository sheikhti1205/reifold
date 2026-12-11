package dev.reifold.app.feature.work

import dev.reifold.app.R
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * The editor offers Delete only for a status the store would accept: the last
 * column that takes new work and the last one that finishes it both stay.
 */
class StatusDeleteTest {

    private fun status(
        id: String,
        category: StatusCategory,
        sortOrder: Int,
    ) = ProjectStatusEntity(
        id = id,
        projectId = "project",
        name = id,
        category = category,
        sortOrder = sortOrder,
    )

    private val backlog = status("backlog", StatusCategory.NOT_STARTED, 0)
    private val doing = status("doing", StatusCategory.ACTIVE, 1)
    private val done = status("done", StatusCategory.DONE, 2)

    @Test
    fun theOnlyFinishedStatusIsBlocked() {
        val statuses = listOf(backlog, done)

        assertEquals(
            R.string.status_delete_blocked_done,
            statusDeleteBlockedReason(statuses, done),
        )
    }

    @Test
    fun theOnlyStatusThatTakesWorkIsBlocked() {
        val statuses = listOf(backlog, done)

        assertEquals(
            R.string.status_delete_blocked_open,
            statusDeleteBlockedReason(statuses, backlog),
        )
    }

    @Test
    fun aSecondStatusOfItsKindLiftsTheBlock() {
        val statuses = listOf(backlog, doing, done)

        assertNull(statusDeleteBlockedReason(statuses, backlog))
        assertNull(statusDeleteBlockedReason(statuses, doing))
        assertEquals(
            R.string.status_delete_blocked_done,
            statusDeleteBlockedReason(statuses, done),
        )
    }

    @Test
    fun aSecondFinishedStatusLiftsTheBlock() {
        val other = status("shipped", StatusCategory.DONE, 3)
        val statuses = listOf(backlog, done, other)

        assertNull(statusDeleteBlockedReason(statuses, done))
        assertNull(statusDeleteBlockedReason(statuses, other))
        assertEquals(
            R.string.status_delete_blocked_open,
            statusDeleteBlockedReason(statuses, backlog),
        )
    }
}
