package dev.reifold.app.data.view

import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.model.TaskSummary
import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TaskSearchTest {

    private fun summary(title: String, project: String, note: String? = null): TaskSummary =
        TaskSummary(
            task = TaskEntity(
                id = title,
                workspaceId = "workspace",
                projectId = "project",
                statusId = "status",
                title = title,
                description = note,
                priority = Priority.NONE,
                createdAt = Instant.EPOCH,
                updatedAt = Instant.EPOCH,
            ),
            projectName = project,
        )

    @Test
    fun `an empty query keeps every task`() {
        val tasks = listOf(summary("Draft", "Writing"))

        assertTrue(TaskSearch.matches(tasks.first(), "  "))
        assertEquals(tasks, TaskSearch.filter(tasks, ""))
    }

    @Test
    fun `a query matches title, note or project, ignoring case`() {
        val tasks = listOf(
            summary("Draft the brief", "Writing"),
            summary("Call the printer", "Work", note = "Ask about paper stock"),
            summary("Book the room", "Operations"),
        )

        assertEquals(listOf("Draft the brief"), TaskSearch.filter(tasks, "brief").map { it.task.title })
        assertEquals(listOf("Call the printer"), TaskSearch.filter(tasks, "PAPER").map { it.task.title })
        assertEquals(listOf("Book the room"), TaskSearch.filter(tasks, "operations").map { it.task.title })
        assertFalse(TaskSearch.matches(tasks.first(), "printer"))
    }

    @Test
    fun `surrounding spaces are ignored`() {
        val task = summary("Book the room", "Operations")

        assertTrue(TaskSearch.matches(task, "  room  "))
    }
}
