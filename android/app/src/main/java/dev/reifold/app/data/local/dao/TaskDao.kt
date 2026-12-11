package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.reifold.app.core.model.Priority
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.model.TaskSummary
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {

    @Query("SELECT * FROM tasks WHERE projectId = :projectId AND archivedAt IS NULL AND deletedAt IS NULL ORDER BY sortKey")
    fun observeByProject(projectId: String): Flow<List<TaskEntity>>

    @Query(
        "SELECT * FROM tasks WHERE projectId = :projectId AND archivedAt IS NOT NULL " +
            "AND deletedAt IS NULL ORDER BY archivedAt DESC, rowid DESC",
    )
    fun observeArchivedByProject(projectId: String): Flow<List<TaskEntity>>

    /** Tasks deleted from a project, newest deletion first. */
    @Query(
        "SELECT * FROM tasks WHERE projectId = :projectId AND deletedAt IS NOT NULL " +
            "ORDER BY deletedAt DESC, rowid DESC",
    )
    fun observeDeletedByProject(projectId: String): Flow<List<TaskEntity>>

    @Query("SELECT * FROM tasks WHERE archivedAt IS NULL AND deletedAt IS NULL ORDER BY sortKey")
    fun observeActive(): Flow<List<TaskEntity>>

    @Query(
        "SELECT t.*, p.name AS projectName FROM tasks t " +
            "INNER JOIN projects p ON p.id = t.projectId " +
            "WHERE p.archivedAt IS NULL AND t.archivedAt IS NULL AND t.deletedAt IS NULL AND t.completedAt IS NULL " +
            "AND t.dueDate IS NOT NULL AND t.dueDate < :today " +
            "ORDER BY t.dueDate, t.sortKey",
    )
    fun observeOverdue(today: LocalDate): Flow<List<TaskSummary>>

    /**
     * Due or planned today. A task that is already overdue stays in the overdue
     * list only, so one task never appears twice on the same screen.
     */
    @Query(
        "SELECT t.*, p.name AS projectName FROM tasks t " +
            "INNER JOIN projects p ON p.id = t.projectId " +
            "WHERE p.archivedAt IS NULL AND t.archivedAt IS NULL AND t.deletedAt IS NULL AND t.completedAt IS NULL " +
            "AND (t.dueDate = :day OR t.plannedDate = :day) " +
            "AND (t.dueDate IS NULL OR t.dueDate >= :day) " +
            "ORDER BY t.dueDate IS NULL, t.sortKey",
    )
    fun observeForDay(day: LocalDate): Flow<List<TaskSummary>>

    /**
     * Due or planned after today up to the last day of the window. Work that is
     * already late stays in the overdue list and work for today stays in My Day,
     * so one task is never listed twice on the same screen.
     */
    @Query(
        "SELECT t.*, p.name AS projectName FROM tasks t " +
            "INNER JOIN projects p ON p.id = t.projectId " +
            "WHERE p.archivedAt IS NULL AND t.archivedAt IS NULL AND t.deletedAt IS NULL AND t.completedAt IS NULL " +
            "AND (t.dueDate IS NULL OR t.dueDate > :day) AND (t.plannedDate IS NULL OR t.plannedDate <> :day) " +
            "AND ((t.dueDate > :day AND t.dueDate <= :until) OR (t.plannedDate > :day AND t.plannedDate <= :until)) " +
            "ORDER BY COALESCE(t.dueDate, t.plannedDate), t.sortKey",
    )
    fun observeUpcoming(day: LocalDate, until: LocalDate): Flow<List<TaskSummary>>

    /** Every open task, soonest deadline first, with no deadline last. */
    @Query(
        "SELECT t.*, p.name AS projectName FROM tasks t " +
            "INNER JOIN projects p ON p.id = t.projectId " +
            "WHERE p.archivedAt IS NULL AND t.archivedAt IS NULL AND t.deletedAt IS NULL AND t.completedAt IS NULL " +
            "ORDER BY t.dueDate IS NULL, t.dueDate, t.sortKey",
    )
    fun observeOpenTasks(): Flow<List<TaskSummary>>

    @Query("SELECT COUNT(*) FROM tasks WHERE projectId = :projectId AND archivedAt IS NULL AND deletedAt IS NULL")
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

    @Query(
        "UPDATE tasks SET previousStatusId = " +
            "CASE WHEN :rememberPrevious THEN statusId ELSE previousStatusId END, " +
            "statusId = :statusId, completedAt = :at, sortKey = :sortKey, updatedAt = :at " +
            "WHERE id = :id",
    )
    suspend fun completeInStatus(
        id: String,
        statusId: String,
        sortKey: Double,
        at: Instant,
        rememberPrevious: Boolean,
    )

    @Query(
        "UPDATE tasks SET statusId = :statusId, previousStatusId = NULL, " +
            "completedAt = NULL, updatedAt = :at WHERE id = :id",
    )
    suspend fun reopenInStatus(id: String, statusId: String, at: Instant)

    /**
     * A status can be deleted after the work that sat in it has moved on. A
     * finished task remembers the status it came from; when that status goes, the
     * memory goes with it and the task reopens into the fallback the screen gives.
     */
    @Query(
        "UPDATE tasks SET previousStatusId = NULL, updatedAt = :at " +
            "WHERE previousStatusId = :statusId",
    )
    suspend fun forgetPreviousStatus(statusId: String, at: Instant)

    /**
     * A database written by a build that could delete a status can still hold a
     * memory of it. Nothing in the current screens can produce that state, but an
     * upgrade must not carry it forward.
     */
    @Query(
        "UPDATE tasks SET previousStatusId = NULL, updatedAt = :at " +
            "WHERE previousStatusId IS NOT NULL " +
            "AND previousStatusId NOT IN (SELECT id FROM project_statuses)",
    )
    suspend fun forgetDanglingPreviousStatuses(at: Instant)

    @Query("UPDATE tasks SET archivedAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun archive(id: String, at: Instant)

    @Query("UPDATE tasks SET archivedAt = NULL, updatedAt = :at WHERE id = :id")
    suspend fun restore(id: String, at: Instant)

    @Query("UPDATE tasks SET deletedAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun moveToTrash(id: String, at: Instant)

    @Query("UPDATE tasks SET deletedAt = NULL, updatedAt = :at WHERE id = :id")
    suspend fun restoreFromTrash(id: String, at: Instant)

    @Query("UPDATE tasks SET statusId = :statusId, updatedAt = :at WHERE id = :id")
    suspend fun moveToStatus(id: String, statusId: String, at: Instant)

    /** Moves a task into a status that is not done, which clears any completion. */
    @Query(
        "UPDATE tasks SET statusId = :statusId, previousStatusId = NULL, " +
            "completedAt = NULL, sortKey = :sortKey, updatedAt = :at WHERE id = :id",
    )
    suspend fun moveToOpenStatus(id: String, statusId: String, sortKey: Double, at: Instant)

    @Query("UPDATE tasks SET title = :title, updatedAt = :at WHERE id = :id")
    suspend fun rename(id: String, title: String, at: Instant)

    @Query("UPDATE tasks SET description = :description, updatedAt = :at WHERE id = :id")
    suspend fun setDescription(id: String, description: String?, at: Instant)

    @Query("UPDATE tasks SET priority = :priority, updatedAt = :at WHERE id = :id")
    suspend fun setPriority(id: String, priority: Priority, at: Instant)

    @Query("UPDATE tasks SET dueDate = :dueDate, updatedAt = :at WHERE id = :id")
    suspend fun setDueDate(id: String, dueDate: LocalDate?, at: Instant)

    /** A timed deadline stores its time and the zone it was chosen in, or neither. */
    @Query("UPDATE tasks SET dueTime = :dueTime, timeZoneId = :timeZoneId, updatedAt = :at WHERE id = :id")
    suspend fun setDueTime(id: String, dueTime: LocalTime?, timeZoneId: String?, at: Instant)

    @Query("UPDATE tasks SET plannedDate = :plannedDate, updatedAt = :at WHERE id = :id")
    suspend fun setPlannedDate(id: String, plannedDate: LocalDate?, at: Instant)

    @Query("UPDATE tasks SET startDate = :startDate, updatedAt = :at WHERE id = :id")
    suspend fun setStartDate(id: String, startDate: LocalDate?, at: Instant)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: String)
}
