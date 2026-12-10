package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.reifold.app.data.local.entity.TagEntity
import dev.reifold.app.data.local.entity.TaskTagEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface TagDao {

    @Query("SELECT * FROM tags WHERE workspaceId = :workspaceId ORDER BY name")
    fun observeTags(workspaceId: String): Flow<List<TagEntity>>

    @Query("SELECT * FROM tags WHERE workspaceId = :workspaceId AND name = :name")
    suspend fun findByName(workspaceId: String, name: String): TagEntity?

    @Query("SELECT * FROM tags WHERE id = :id")
    suspend fun find(id: String): TagEntity?

    @Upsert
    suspend fun upsert(tag: TagEntity)

    @Query("DELETE FROM tags WHERE id = :id")
    suspend fun delete(id: String)

    @Query(
        "SELECT t.* FROM tags t INNER JOIN task_tags link ON link.tagId = t.id " +
            "WHERE link.taskId = :taskId ORDER BY t.name",
    )
    fun observeForTask(taskId: String): Flow<List<TagEntity>>

    @Upsert
    suspend fun link(link: TaskTagEntity)

    @Query("SELECT * FROM task_tags WHERE taskId = :taskId")
    suspend fun linksForTask(taskId: String): List<TaskTagEntity>

    @Query("DELETE FROM task_tags WHERE taskId = :taskId AND tagId = :tagId")
    suspend fun unlink(taskId: String, tagId: String)
}
