package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.reifold.app.data.local.entity.TaskEntity
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks WHERE projectId = :projectId AND archivedAt IS NULL ORDER BY sortKey")
    fun observeByProject(projectId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE archivedAt IS NULL ORDER BY sortKey")
    fun observeActive(): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE archivedAt IS NULL AND completedAt IS NULL " +
            "AND dueDate IS NOT NULL AND dueDate < :today ORDER BY dueDate, sortKey",
    )
    fun observeOverdue(today: LocalDate): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE archivedAt IS NULL AND completedAt IS NULL " +
            "AND (dueDate = :day OR plannedDate = :day) ORDER BY sortKey",
    )
    fun observeForDay(day: LocalDate): Flow<List<TaskEntity>>

    @Query("SELECT COUNT(*) FROM tasks WHERE projectId = :projectId AND archivedAt IS NULL")
    fun observeProjectCount(projectId: String): Flow<Int>

    @Query("SELECT * FROM tasks WHERE id = :id")
    fun observeTask(id: String): Flow<TaskEntity?>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun find(id: String): TaskEntity?

    @Query("SELECT COUNT(*) FROM tasks WHERE statusId = :statusId")
    suspend fun countForStatus(statusId: String): Int

    @Query("SELECT COALESCE(MAX(sortKey), 0.0) FROM tasks WHERE projectId = :projectId")
    suspend fun maxSortKey(projectId: String): Double

    @Upsert
    suspend fun upsert(task: TaskEntity)

    @Query("UPDATE tasks SET previousStatusId = statusId, statusId = :statusId, completedAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun completeInStatus(id: String, statusId: String, at: Instant)

    @Query(
        "UPDATE tasks SET statusId = COALESCE(previousStatusId, :fallbackStatusId), " +
            "previousStatusId = NULL, completedAt = NULL, updatedAt = :at WHERE id = :id",
    )
    suspend fun reopenInStatus(id: String, fallbackStatusId: String, at: Instant)

    @Query("UPDATE tasks SET archivedAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun archive(id: String, at: Instant)

    @Query("UPDATE tasks SET archivedAt = NULL, updatedAt = :at WHERE id = :id")
    suspend fun restore(id: String, at: Instant)

    @Query("UPDATE tasks SET statusId = :statusId, updatedAt = :at WHERE id = :id")
    suspend fun moveToStatus(id: String, statusId: String, at: Instant)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: String)
}
