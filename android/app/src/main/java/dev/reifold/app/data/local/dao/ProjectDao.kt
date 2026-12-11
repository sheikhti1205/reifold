package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Upsert
import dev.reifold.app.data.local.entity.ProjectEntity
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.model.ProjectSummary
import java.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface ProjectDao {

    @Query(
        "SELECT * FROM projects WHERE archivedAt IS NULL " +
            "ORDER BY isStarred DESC, sortKey, name",
    )
    fun observeActive(): Flow<List<ProjectEntity>>

    @Query("SELECT * FROM projects WHERE archivedAt IS NOT NULL ORDER BY archivedAt DESC")
    fun observeArchived(): Flow<List<ProjectEntity>>

    @Query(
        "SELECT p.*, " +
            "(SELECT COUNT(*) FROM tasks t WHERE t.projectId = p.id " +
            "AND t.archivedAt IS NULL AND t.deletedAt IS NULL) AS activeTaskCount, " +
            "(SELECT COUNT(*) FROM tasks t JOIN project_statuses s ON s.id = t.statusId " +
            "WHERE t.projectId = p.id AND t.archivedAt IS NULL AND t.deletedAt IS NULL " +
            "AND s.category = 'DONE') AS doneTaskCount " +
            "FROM projects p WHERE p.archivedAt IS NULL " +
            "ORDER BY p.isStarred DESC, p.sortKey, p.name",
    )
    fun observeActiveSummaries(): Flow<List<ProjectSummary>>

    @Query(
        "SELECT p.*, " +
            "(SELECT COUNT(*) FROM tasks t WHERE t.projectId = p.id " +
            "AND t.archivedAt IS NULL AND t.deletedAt IS NULL) AS activeTaskCount, " +
            "(SELECT COUNT(*) FROM tasks t JOIN project_statuses s ON s.id = t.statusId " +
            "WHERE t.projectId = p.id AND t.archivedAt IS NULL AND t.deletedAt IS NULL " +
            "AND s.category = 'DONE') AS doneTaskCount " +
            "FROM projects p WHERE p.archivedAt IS NOT NULL ORDER BY p.archivedAt DESC",
    )
    fun observeArchivedSummaries(): Flow<List<ProjectSummary>>

    @Query("SELECT * FROM projects WHERE id = :id")
    fun observeProject(id: String): Flow<ProjectEntity?>

    @Query("SELECT * FROM projects WHERE id = :id")
    suspend fun find(id: String): ProjectEntity?

    @Query("SELECT * FROM projects ORDER BY id")
    suspend fun all(): List<ProjectEntity>

    @Query("SELECT COALESCE(MAX(sortKey), 0.0) FROM projects")
    suspend fun maxSortKey(): Double

    @Upsert
    suspend fun upsert(project: ProjectEntity)

    @Query("UPDATE projects SET archivedAt = :at, updatedAt = :at WHERE id = :id")
    suspend fun archive(id: String, at: Instant)

    @Query("UPDATE projects SET archivedAt = NULL, updatedAt = :at WHERE id = :id")
    suspend fun restore(id: String, at: Instant)

    @Query("DELETE FROM projects WHERE id = :id")
    suspend fun delete(id: String)

    @Query("SELECT * FROM project_statuses WHERE projectId = :projectId ORDER BY sortOrder, name")
    fun observeStatuses(projectId: String): Flow<List<ProjectStatusEntity>>

    @Query("SELECT * FROM project_statuses WHERE projectId = :projectId ORDER BY sortOrder, name")
    suspend fun statuses(projectId: String): List<ProjectStatusEntity>

    @Query("SELECT * FROM project_statuses WHERE id = :id")
    suspend fun findStatus(id: String): ProjectStatusEntity?

    /** The status a new task lands in when nobody has chosen one. */
    @Query(
        "SELECT * FROM project_statuses WHERE projectId = :projectId " +
            "ORDER BY sortOrder, name LIMIT 1",
    )
    suspend fun firstStatus(projectId: String): ProjectStatusEntity?

    /** The first status that can still take work, so a capture never lands finished. */
    @Query(
        "SELECT * FROM project_statuses WHERE projectId = :projectId " +
            "AND category != 'DONE' ORDER BY sortOrder, name LIMIT 1",
    )
    suspend fun firstOpenStatus(projectId: String): ProjectStatusEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM project_statuses WHERE projectId = :projectId")
    suspend fun maxStatusOrder(projectId: String): Int

    @Upsert
    suspend fun upsertStatus(status: ProjectStatusEntity)

    @Upsert
    suspend fun upsertStatuses(statuses: List<ProjectStatusEntity>)

    @Query("DELETE FROM project_statuses WHERE id = :id")
    suspend fun deleteStatus(id: String)

    /** A project without its statuses cannot accept a task, so both land together. */
    @Transaction
    suspend fun create(project: ProjectEntity, statuses: List<ProjectStatusEntity>) {
        upsert(project)
        upsertStatuses(statuses)
    }
}
