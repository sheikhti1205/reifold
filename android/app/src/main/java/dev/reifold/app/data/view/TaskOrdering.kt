package dev.reifold.app.data.view

import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.local.entity.TaskEntity
import java.time.LocalDate

/** What a view orders its tasks by. [MANUAL] is the order tasks were added. */
enum class SortKey { MANUAL, DUE_DATE, PRIORITY, TITLE, CREATED, UPDATED }

enum class SortDirection { ASCENDING, DESCENDING }

/** A sort is a key plus a direction; both are stored with the view. */
data class TaskSort(
    val key: SortKey = SortKey.MANUAL,
    val direction: SortDirection = SortDirection.ASCENDING,
) {
    val isDefault: Boolean get() = this == DEFAULT

    companion object {
        val DEFAULT = TaskSort()
    }
}

/** A second level of organisation over the ordered list. */
enum class GroupBy { NONE, STATUS, PRIORITY, DUE }

/** The secondary facts a row can carry. The title is always shown. */
enum class TaskProperty { STATUS, DUE_DATE, PRIORITY, NOTE }

/** Where a task falls on the calendar when a view groups by deadline. */
enum class DueBucket { OVERDUE, TODAY, NEXT_SEVEN_DAYS, LATER, NO_DATE }

/** What a group is, so the screen can turn it into words. */
sealed interface TaskGroupKey {
    data object All : TaskGroupKey
    data class Status(val id: String) : TaskGroupKey
    data class PriorityGroup(val priority: Priority) : TaskGroupKey
    data class Due(val bucket: DueBucket) : TaskGroupKey
}

/**
 * Ordering and grouping are pure functions of the one task record, so a view
 * setting changes what is drawn without touching what is stored.
 *
 * Both take the task out of whatever the screen draws, so a list row and a board
 * card sort and group by exactly the same rules.
 */
object TaskOrdering {

    fun <T> sort(items: List<T>, sort: TaskSort, taskOf: (T) -> TaskEntity): List<T> {
        val ascending = when (sort.key) {
            SortKey.MANUAL -> compareBy<T> { taskOf(it).sortKey }
                .thenBy { taskOf(it).title.lowercase() }
            SortKey.DUE_DATE -> Comparator { a, b ->
                compareNullsLast(taskOf(a).dueDate, taskOf(b).dueDate) { first, second ->
                    if (sort.direction == SortDirection.DESCENDING) {
                        second.compareTo(first)
                    } else {
                        first.compareTo(second)
                    }
                }
            }
            SortKey.PRIORITY -> Comparator { a, b ->
                taskOf(a).priority.ordinal.compareTo(taskOf(b).priority.ordinal)
            }
            SortKey.TITLE -> Comparator { a, b ->
                taskOf(a).title.compareTo(taskOf(b).title, ignoreCase = true)
            }
            SortKey.CREATED -> Comparator { a, b ->
                taskOf(a).createdAt.compareTo(taskOf(b).createdAt)
            }
            SortKey.UPDATED -> Comparator { a, b ->
                taskOf(a).updatedAt.compareTo(taskOf(b).updatedAt)
            }
        }
        return when {
            // A missing deadline never becomes the first row just because the
            // order was reversed; undated work stays at the end. The direction is
            // already applied inside that comparator.
            sort.key == SortKey.DUE_DATE -> items.sortedWith(ascending)
            sort.direction == SortDirection.DESCENDING -> items.sortedWith(ascending.reversed())
            else -> items.sortedWith(ascending)
        }
    }

    /**
     * Groups in the order the person expects: the project's own status order for
     * status, most urgent first for priority, nearest deadline first for dates.
     * Only groups with something in them are returned.
     */
    fun <T> group(
        items: List<T>,
        groupBy: GroupBy,
        statusOrder: List<String>,
        today: LocalDate,
        taskOf: (T) -> TaskEntity,
    ): List<Pair<TaskGroupKey, List<T>>> {
        if (groupBy == GroupBy.NONE) return listOf(TaskGroupKey.All to items)
        val grouped = when (groupBy) {
            GroupBy.NONE -> mapOf(TaskGroupKey.All to items)
            GroupBy.STATUS -> items.groupBy { TaskGroupKey.Status(taskOf(it).statusId) }
            GroupBy.PRIORITY -> items.groupBy { TaskGroupKey.PriorityGroup(taskOf(it).priority) }
            GroupBy.DUE -> items.groupBy { TaskGroupKey.Due(bucketOf(taskOf(it).dueDate, today)) }
        }
        val orderedKeys: List<TaskGroupKey> = when (groupBy) {
            GroupBy.NONE -> listOf(TaskGroupKey.All)
            GroupBy.STATUS -> statusOrder.map { TaskGroupKey.Status(it) }
            GroupBy.PRIORITY -> Priority.entries.reversed().map { TaskGroupKey.PriorityGroup(it) }
            GroupBy.DUE -> DueBucket.entries.map { TaskGroupKey.Due(it) }
        }
        return orderedKeys.mapNotNull { key -> grouped[key]?.let { key to it } }
    }

    fun bucketOf(dueDate: LocalDate?, today: LocalDate): DueBucket = when {
        dueDate == null -> DueBucket.NO_DATE
        dueDate.isBefore(today) -> DueBucket.OVERDUE
        dueDate == today -> DueBucket.TODAY
        dueDate.isBefore(today.plusDays(7)) -> DueBucket.NEXT_SEVEN_DAYS
        else -> DueBucket.LATER
    }

    /** Nulls always sort last, whichever direction the rest goes. */
    private fun <T> compareNullsLast(a: T?, b: T?, compare: (T, T) -> Int): Int = when {
        a == null && b == null -> 0
        a == null -> 1
        b == null -> -1
        else -> compare(a, b)
    }
}
