package dev.reifold.app.data.repository

import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.data.local.dao.ChecklistDao
import dev.reifold.app.data.local.dao.TaskDao
import dev.reifold.app.data.local.entity.ChecklistItemEntity
import dev.reifold.app.data.local.entity.TaskEntity
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/**
 * The steps inside one task. A checklist item belongs to its task and goes with
 * it, so a deleted task leaves no step behind and a restore brings the steps
 * back with the row.
 *
 * Ticking an item is a change to the task, so it writes one activity line like
 * any other edit; asking for the state an item already has writes none.
 */
class ChecklistRepository(
    private val checklistDao: ChecklistDao,
    private val taskDao: TaskDao,
    private val activity: ActivityRecorder,
    private val clock: Clock = Clock.systemUTC(),
) {

    fun observe(taskId: String): Flow<List<ChecklistItemEntity>> =
        checklistDao.observeForTask(taskId)

    suspend fun add(taskId: String, title: String) {
        val task = requireTask(taskId)
        val clean = cleanTitle(title)
        val now = clock.instant()
        val item = ChecklistItemEntity(
            id = UUID.randomUUID().toString(),
            taskId = taskId,
            title = clean,
            isComplete = false,
            sortKey = checklistDao.maxSortKey(taskId) + 1.0,
            createdAt = now,
            updatedAt = now,
        )
        record(task) { checklistDao.upsert(item) }
    }

    suspend fun rename(itemId: String, title: String) {
        val item = requireItem(itemId)
        val task = requireTask(item.taskId)
        val clean = cleanTitle(title)
        if (item.title == clean) return
        record(task) {
            checklistDao.upsert(item.copy(title = clean, updatedAt = clock.instant()))
        }
    }

    suspend fun setComplete(itemId: String, complete: Boolean) {
        val item = requireItem(itemId)
        val task = requireTask(item.taskId)
        if (item.isComplete == complete) return
        record(task) { checklistDao.setComplete(itemId, complete, clock.instant()) }
    }

    suspend fun delete(itemId: String) {
        val item = requireItem(itemId)
        val task = requireTask(item.taskId)
        record(task) { checklistDao.delete(itemId) }
    }

    private suspend fun record(task: TaskEntity, change: suspend () -> Unit) {
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
            change = change,
        )
    }

    private suspend fun requireTask(taskId: String): TaskEntity =
        taskDao.find(taskId) ?: throw IllegalArgumentException("Unknown task")

    private suspend fun requireItem(itemId: String): ChecklistItemEntity =
        checklistDao.find(itemId) ?: throw IllegalArgumentException("Unknown item")

    private fun cleanTitle(title: String): String {
        val clean = title.trim()
        require(clean.isNotEmpty()) { "A step needs a name" }
        require(clean.length <= TITLE_LIMIT) { "A step is at most $TITLE_LIMIT characters" }
        require(clean.none { it.isISOControl() }) {
            "A step cannot carry control characters"
        }
        return clean
    }

    companion object {
        const val TITLE_LIMIT = 200
    }
}
