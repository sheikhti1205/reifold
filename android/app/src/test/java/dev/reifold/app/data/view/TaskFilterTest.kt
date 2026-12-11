package dev.reifold.app.data.view

import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.local.entity.TaskEntity
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A view's conditions are a pure predicate over the one task record, so they are
 * decided here rather than in a screen: the list, the board and any later renderer
 * read the same answer.
 */
class TaskFilterTest {

    private val today = LocalDate.of(2026, 12, 1)
    private val stamp = Instant.parse("2026-11-20T09:00:00Z")

    @Test
    fun theDefaultFilterKeepsEveryTask() {
        assertFalse(TaskFilter().isActive)
        assertTrue(TaskFilter().matches(task(), today))
        assertTrue(TaskFilter().matches(task(priority = Priority.URGENT), today))
        assertTrue(TaskFilter().matches(task(statusId = "s2"), today))
    }

    @Test
    fun statusAndPriorityMustBothMatch() {
        val filter = TaskFilter(
            statusIds = setOf("s1"),
            priorities = setOf(Priority.HIGH, Priority.URGENT),
        )

        assertTrue(filter.matches(task(statusId = "s1", priority = Priority.HIGH), today))
        assertTrue(filter.matches(task(statusId = "s1", priority = Priority.URGENT), today))
        assertFalse(filter.matches(task(statusId = "s2", priority = Priority.HIGH), today))
        assertFalse(filter.matches(task(statusId = "s1", priority = Priority.LOW), today))
        assertFalse(filter.matches(task(statusId = "s1", priority = Priority.NONE), today))
    }

    @Test
    fun aFinishedTaskIsNeverOverdue() {
        val filter = TaskFilter(due = DueFilter.OVERDUE)

        assertTrue(filter.matches(task(due = today.minusDays(1)), today))
        assertFalse(filter.matches(task(due = today), today))
        assertFalse(filter.matches(task(), today))
        assertFalse(
            filter.matches(task(due = today.minusDays(1), completed = stamp), today),
        )
    }

    @Test
    fun todayIsOneDayAndTheNextSevenDaysStartThere() {
        val todayFilter = TaskFilter(due = DueFilter.TODAY)
        assertTrue(todayFilter.matches(task(due = today), today))
        assertFalse(todayFilter.matches(task(due = today.plusDays(1)), today))
        assertFalse(todayFilter.matches(task(due = today.minusDays(1)), today))

        val week = TaskFilter(due = DueFilter.NEXT_SEVEN_DAYS)
        assertTrue(week.matches(task(due = today), today))
        assertTrue(week.matches(task(due = today.plusDays(6)), today))
        assertFalse(week.matches(task(due = today.plusDays(7)), today))
        assertFalse(week.matches(task(due = today.minusDays(1)), today))
    }

    @Test
    fun aTaskWithoutADeadlineIsFoundByNoDate() {
        val filter = TaskFilter(due = DueFilter.NO_DATE)

        assertTrue(filter.matches(task(), today))
        assertTrue(filter.matches(task(planned = today), today))
        assertFalse(filter.matches(task(due = today.plusDays(30)), today))
    }

    @Test
    fun theFilterReportsHowManyConditionsItHolds() {
        assertEquals(0, TaskFilter().conditionCount)
        assertEquals(
            3,
            TaskFilter(
                statusIds = setOf("s1"),
                priorities = setOf(Priority.HIGH),
                due = DueFilter.TODAY,
            ).conditionCount,
        )
    }

    @Test
    fun aConditionForADeletedColumnIsDroppedAndTheRestStay() {
        val filter = TaskFilter(
            statusIds = setOf("s1", "gone"),
            priorities = setOf(Priority.HIGH),
            due = DueFilter.TODAY,
        )

        val kept = filter.keepingStatuses(setOf("s1", "s2"))

        assertEquals(setOf("s1"), kept.statusIds)
        assertEquals(setOf(Priority.HIGH), kept.priorities)
        assertEquals(DueFilter.TODAY, kept.due)
        assertEquals(filter, filter.keepingStatuses(setOf("s1", "gone")))
    }

    private fun task(
        statusId: String = "s1",
        priority: Priority = Priority.NONE,
        due: LocalDate? = null,
        planned: LocalDate? = null,
        completed: Instant? = null,
    ) = TaskEntity(
        id = "t1",
        workspaceId = "w1",
        projectId = "p1",
        statusId = statusId,
        title = "Write the brief",
        priority = priority,
        plannedDate = planned,
        dueDate = due,
        createdAt = stamp,
        updatedAt = stamp,
        completedAt = completed,
    )
}
