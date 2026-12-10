package dev.reifold.app.data.view

import dev.reifold.app.data.model.TaskSummary

/**
 * Local search over the task stream. A task matches when its title, note or
 * project name contains the words typed, ignoring case and surrounding spaces.
 * No query means every task, so the same predicate can drive a live list.
 */
object TaskSearch {

    fun matches(summary: TaskSummary, query: String): Boolean {
        val needle = query.trim()
        if (needle.isEmpty()) return true
        return summary.task.title.contains(needle, ignoreCase = true) ||
            summary.task.description?.contains(needle, ignoreCase = true) == true ||
            summary.projectName.contains(needle, ignoreCase = true)
    }

    fun filter(tasks: List<TaskSummary>, query: String): List<TaskSummary> =
        if (query.isBlank()) tasks else tasks.filter { matches(it, query) }
}
