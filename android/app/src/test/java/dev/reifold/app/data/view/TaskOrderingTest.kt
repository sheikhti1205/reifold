package dev.reifold.app.data.view

import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.local.entity.TaskEntity
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TaskOrderingTest {

    private val today: LocalDate = LocalDate.of(2026, 12, 11)

    private fun task(
        id: String,
        title: String = id,
        sortKey: Double = 0.0,
        dueDate: LocalDate? = null,
        priority: Priority = Priority.NONE,
        statusId: String = "todo",
        createdAt: Instant = Instant.EPOCH,
    ): TaskEntity = TaskEntity(
        id = id,
        workspaceId = "workspace",
        projectId = "project",
        statusId = statusId,
        title = title,
        priority = priority,
        dueDate = dueDate,
        sortKey = sortKey,
        createdAt = createdAt,
        updatedAt = createdAt,
    )

    private fun titles(tasks: List<TaskEntity>) = tasks.map { it.title }

    @Test
    fun `manual order follows the stored sort key`() {
        val tasks = listOf(
            task("c", sortKey = 3.0),
            task("a", sortKey = 1.0),
            task("b", sortKey = 2.0),
        )

        val ordered = TaskOrdering.sort(tasks, TaskSort(SortKey.MANUAL), { it })

        assertEquals(listOf("a", "b", "c"), titles(ordered))
    }

    @Test
    fun `due date puts the nearest first and undated work last`() {
        val tasks = listOf(
            task("none"),
            task("later", dueDate = today.plusDays(3)),
            task("today", dueDate = today),
            task("past", dueDate = today.minusDays(2)),
        )

        val ordered = TaskOrdering.sort(tasks, TaskSort(SortKey.DUE_DATE), { it })

        assertEquals(listOf("past", "today", "later", "none"), titles(ordered))
    }

    @Test
    fun `reversing a due date sort keeps undated work last`() {
        val tasks = listOf(
            task("none"),
            task("today", dueDate = today),
            task("past", dueDate = today.minusDays(2)),
        )

        val ordered = TaskOrdering.sort(
            tasks,
            TaskSort(SortKey.DUE_DATE, SortDirection.DESCENDING),
            { it },
        )

        assertEquals(listOf("today", "past", "none"), titles(ordered))
    }

    @Test
    fun `priority sorts from urgent down when reversed`() {
        val tasks = listOf(
            task("low", priority = Priority.LOW),
            task("urgent", priority = Priority.URGENT),
            task("none", priority = Priority.NONE),
        )

        val ordered = TaskOrdering.sort(
            tasks,
            TaskSort(SortKey.PRIORITY, SortDirection.DESCENDING),
            { it },
        )

        assertEquals(listOf("urgent", "low", "none"), titles(ordered))
    }

    @Test
    fun `title sorts without caring about case`() {
        val tasks = listOf(task("b", title = "beta"), task("a", title = "Alpha"))

        val ordered = TaskOrdering.sort(tasks, TaskSort(SortKey.TITLE), { it })

        assertEquals(listOf("Alpha", "beta"), titles(ordered))
    }

    @Test
    fun `grouping by status follows the project order and drops empty groups`() {
        val tasks = listOf(
            task("one", statusId = "doing"),
            task("two", statusId = "todo"),
            task("three", statusId = "doing"),
        )

        val groups = TaskOrdering.group(
            items = tasks,
            groupBy = GroupBy.STATUS,
            statusOrder = listOf("todo", "doing", "done"),
            today = today,
            taskOf = { it },
        )

        assertEquals(
            listOf(TaskGroupKey.Status("todo"), TaskGroupKey.Status("doing")),
            groups.map { it.first },
        )
        assertEquals(listOf("two"), groups.first().second.map { it.id })
        assertEquals(listOf("one", "three"), groups.last().second.map { it.id })
    }

    @Test
    fun `grouping by deadline buckets from overdue to undated`() {
        val tasks = listOf(
            task("none"),
            task("soon", dueDate = today.plusDays(3)),
            task("later", dueDate = today.plusDays(20)),
            task("today", dueDate = today),
            task("past", dueDate = today.minusDays(1)),
        )

        val groups = TaskOrdering.group(
            items = tasks,
            groupBy = GroupBy.DUE,
            statusOrder = emptyList(),
            today = today,
            taskOf = { it },
        )

        assertEquals(
            listOf(
                TaskGroupKey.Due(DueBucket.OVERDUE),
                TaskGroupKey.Due(DueBucket.TODAY),
                TaskGroupKey.Due(DueBucket.NEXT_SEVEN_DAYS),
                TaskGroupKey.Due(DueBucket.LATER),
                TaskGroupKey.Due(DueBucket.NO_DATE),
            ),
            groups.map { it.first },
        )
    }

    @Test
    fun `no grouping is one unnamed group`() {
        val tasks = listOf(task("one"), task("two"))

        val groups = TaskOrdering.group(
            items = tasks,
            groupBy = GroupBy.NONE,
            statusOrder = emptyList(),
            today = today,
            taskOf = { it },
        )

        assertEquals(listOf(TaskGroupKey.All), groups.map { it.first })
        assertEquals(2, groups.single().second.size)
    }
}
