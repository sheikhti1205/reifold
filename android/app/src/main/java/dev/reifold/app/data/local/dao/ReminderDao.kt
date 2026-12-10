package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.reifold.app.data.local.entity.ReminderEntity
import dev.reifold.app.core.model.ReminderState
import java.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders WHERE taskId = :taskId ORDER BY triggerAt")
    fun observeForTask(taskId: String): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE taskId = :taskId ORDER BY triggerAt")
    suspend fun forTask(taskId: String): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE id = :id")
    suspend fun find(id: String): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE state = 'PENDING' ORDER BY triggerAt")
    suspend fun pending(): List<ReminderEntity>

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun delete(id: String)

    @Query(
        "SELECT * FROM reminders WHERE state = 'PENDING' AND triggerAt <= :now ORDER BY triggerAt",
    )
    fun observeDue(now: Instant): Flow<List<ReminderEntity>>

    @Upsert
    suspend fun upsert(reminder: ReminderEntity)

    @Query("UPDATE reminders SET state = :state, updatedAt = :at WHERE id = :id")
    suspend fun setState(id: String, state: ReminderState, at: Instant)

    @Query("DELETE FROM reminders WHERE taskId = :taskId")
    suspend fun deleteForTask(taskId: String)
}
