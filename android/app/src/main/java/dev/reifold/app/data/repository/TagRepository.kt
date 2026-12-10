package dev.reifold.app.data.repository

import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.data.local.dao.TagDao
import dev.reifold.app.data.local.dao.TaskDao
import dev.reifold.app.data.local.entity.TagEntity
import dev.reifold.app.data.local.entity.TaskTagEntity
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/**
 * Tags belong to the workspace and a task carries as many as it needs. A tag is
 * created by naming it on a task, and it stays in the workspace after it is taken
 * off, so the next task can use it without retyping.
 *
 * Names are compared without case, so "Design" and "design" are one tag rather
 * than two rows that look the same. A name is trimmed, bounded and stripped of
 * control characters before it reaches the store.
 */
class TagRepository(
    private val tagDao: TagDao,
    private val taskDao: TaskDao,
    private val activity: ActivityRecorder,
    private val clock: Clock = Clock.systemUTC(),
) {

    fun observeTags(workspaceId: String): Flow<List<TagEntity>> =
        tagDao.observeTags(workspaceId)

    fun observeTaskTags(taskId: String): Flow<List<TagEntity>> =
        tagDao.observeForTask(taskId)

    /**
     * Puts a tag on a task, creating the tag when the workspace has not seen the
     * name before. Attaching a tag already on the task changes nothing and writes
     * no line, so a double tap cannot fill the Inbox.
     */
    suspend fun attach(taskId: String, name: String) {
        val clean = cleanName(name)
        val task = taskDao.find(taskId)
            ?: throw IllegalArgumentException("Unknown task")
        val existing = tagDao.findByName(task.workspaceId, clean)
        val alreadyLinked = existing != null &&
            tagDao.linksForTask(taskId).any { it.tagId == existing.id }
        if (alreadyLinked) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            val tag = if (existing != null) {
                existing
            } else {
                val created = TagEntity(
                    id = UUID.randomUUID().toString(),
                    workspaceId = task.workspaceId,
                    name = clean,
                    createdAt = clock.instant(),
                    updatedAt = clock.instant(),
                )
                tagDao.upsert(created)
                created
            }
            tagDao.link(TaskTagEntity(taskId = taskId, tagId = tag.id))
        }
    }

    /** Takes a tag off one task. The tag itself stays for the next task. */
    suspend fun detach(taskId: String, tagId: String) {
        val task = taskDao.find(taskId)
            ?: throw IllegalArgumentException("Unknown task")
        if (tagDao.linksForTask(taskId).none { it.tagId == tagId }) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_TASK,
            entityId = task.id,
            workspaceId = task.workspaceId,
            subject = task.title,
        ) {
            tagDao.unlink(taskId, tagId)
        }
    }

    /**
     * Removes a tag from the workspace. Every task loses it through the link's
     * cascade, which is the defined behaviour: a deleted tag leaves nothing behind
     * that a task could point at.
     */
    suspend fun deleteTag(tagId: String) {
        tagDao.delete(tagId)
    }

    private fun cleanName(name: String): String {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "A tag needs a name" }
        require(clean.length <= MAX_NAME_LENGTH) {
            "A tag name is at most $MAX_NAME_LENGTH characters"
        }
        require(clean.none { it.isISOControl() }) { "A tag name cannot carry control characters" }
        return clean
    }

    companion object {
        const val MAX_NAME_LENGTH = 32
    }
}
