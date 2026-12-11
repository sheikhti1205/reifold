package dev.reifold.app.data.view

import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.local.entity.TaskEntity
import java.time.LocalDate

/** How a view limits tasks by deadline. */
enum class DueFilter { ANY, OVERDUE, TODAY, NEXT_SEVEN_DAYS, NO_DATE }

/**
 * The typed conditions a view applies to the one task record. An empty set and
 * [DueFilter.ANY] mean "no condition", so the default filter shows everything and
 * an empty result can only come from a condition a person chose.
 */
data class TaskFilter(
    val statusIds: Set<String> = emptySet(),
    val priorities: Set<Priority> = emptySet(),
    val due: DueFilter = DueFilter.ANY,
) {

    val isActive: Boolean
        get() = statusIds.isNotEmpty() || priorities.isNotEmpty() || due != DueFilter.ANY

    /** Conditions in force, so the control can say the view is filtered. */
    val conditionCount: Int
        get() = (if (statusIds.isNotEmpty()) 1 else 0) +
            (if (priorities.isNotEmpty()) 1 else 0) +
            (if (due != DueFilter.ANY) 1 else 0)

    /**
     * Drops a status condition that names a column the project no longer has, so
     * a saved view can outlive the deletion of a column it was filtered to and
     * keeps the conditions that still mean something.
     */
    fun keepingStatuses(valid: Set<String>): TaskFilter =
        if (statusIds.all { it in valid }) {
            this
        } else {
            copy(statusIds = statusIds.filter { it in valid }.toSet())
        }

    /**
     * Overdue means late and unfinished, so a finished task cannot be overdue.
     * The other deadlines describe a date and do not look at completion.
     */
    fun matches(task: TaskEntity, today: LocalDate): Boolean {
        if (statusIds.isNotEmpty() && task.statusId !in statusIds) return false
        if (priorities.isNotEmpty() && task.priority !in priorities) return false
        return when (due) {
            DueFilter.ANY -> true
            DueFilter.OVERDUE -> task.completedAt == null && task.dueDate?.isBefore(today) == true
            DueFilter.TODAY -> task.dueDate == today
            DueFilter.NEXT_SEVEN_DAYS -> task.dueDate?.let { date ->
                !date.isBefore(today) && date.isBefore(today.plusDays(7))
            } == true
            DueFilter.NO_DATE -> task.dueDate == null
        }
    }
}
