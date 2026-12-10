package dev.reifold.app.data.view

import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.model.TaskSummary
import java.time.Instant
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A workbench is expected to hold years of work. These tests run the pure ordering,
 * grouping and search steps over five thousand tasks, which is the point where a
 * quadratic step or a per-row database read would show as a stall rather than a
 * slow frame.
 */
class OrderingScaleTest {

    private val start = Instant.parse("2026-01-01T00:00:00Z")
    private val today = LocalDate.of(2026, 6, 1)

    private fun tasks(count: Int): List<TaskEntity> = List(count) { index ->
        TaskEntity(
            id = "task-$index",
            workspaceId = "workspace",
            projectId = "project",
            statusId = "status-${index % 4}",
            title = "Task ${index.toString().padStart(5, '0')}",
            description = if (index % 3 == 0) "Note for task $index" else null,
            priority = Priority.entries[index % Priority.entries.size],
            dueDate = if (index % 5 == 0) null else today.plusDays((index % 60 - 30).toLong()),
            sortKey = index.toDouble(),
            createdAt = start.plusSeconds(index.toLong()),
            updatedAt = start.plusSeconds(index.toLong()),
        )
    }

    @Test
    fun `sorting returns every task in order`() {
        val items = tasks(5000)

        SortKey.entries.forEach { key ->
            val sorted = TaskOrdering.sort(items, TaskSort(key, SortDirection.ASCENDING)) { it }
            assertEquals("$key lost a task", items.size, sorted.size)
            assertEquals("$key lost a task", items.toSet(), sorted.toSet())
        }

        val byTitle = TaskOrdering.sort(items, TaskSort(SortKey.TITLE, SortDirection.ASCENDING)) { it }
        assertEquals("Task 00000", byTitle.first().title)
        assertEquals("Task 04999", byTitle.last().title)

        val byTitleDescending =
            TaskOrdering.sort(items, TaskSort(SortKey.TITLE, SortDirection.DESCENDING)) { it }
        assertEquals("Task 04999", byTitleDescending.first().title)
    }

    @Test
    fun `grouping keeps every task exactly once`() {
        val items = tasks(5000)
        val statusOrder = (0..3).map { "status-$it" }

        GroupBy.entries.forEach { groupBy ->
            val groups = TaskOrdering.group(items, groupBy, statusOrder, today) { it }
            assertEquals("$groupBy lost a task", items.size, groups.sumOf { it.second.size })
        }

        val byStatus = TaskOrdering.group(items, GroupBy.STATUS, statusOrder, today) { it }
        assertEquals(
            statusOrder,
            byStatus.map { (it.first as TaskGroupKey.Status).id },
        )
    }

    @Test
    fun `search narrows a large stream without losing the match`() {
        val summaries = tasks(5000).map { TaskSummary(task = it, projectName = "Launch") }

        assertEquals(5000, TaskSearch.filter(summaries, "  ").size)
        val match = TaskSearch.filter(summaries, "Task 04999")
        assertEquals(1, match.size)
        assertEquals("task-4999", match.single().task.id)
        assertTrue(TaskSearch.filter(summaries, "launch").isNotEmpty())
    }
}
