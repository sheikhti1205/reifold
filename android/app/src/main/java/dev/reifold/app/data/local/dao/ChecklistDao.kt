package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.reifold.app.data.local.entity.ChecklistItemEntity
import java.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface ChecklistDao {

    @Query("SELECT * FROM checklist_items WHERE taskId = :taskId ORDER BY sortKey, createdAt")
    fun observeForTask(taskId: String): Flow<List<ChecklistItemEntity>>

    @Query("SELECT * FROM checklist_items WHERE id = :id")
    suspend fun find(id: String): ChecklistItemEntity?

    @Query("SELECT COALESCE(MAX(sortKey), 0.0) FROM checklist_items WHERE taskId = :taskId")
    suspend fun maxSortKey(taskId: String): Double

    @Upsert
    suspend fun upsert(item: ChecklistItemEntity)

    @Query("UPDATE checklist_items SET isComplete = :complete, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setComplete(id: String, complete: Boolean, updatedAt: Instant)

    @Query("DELETE FROM checklist_items WHERE id = :id")
    suspend fun delete(id: String)
}
