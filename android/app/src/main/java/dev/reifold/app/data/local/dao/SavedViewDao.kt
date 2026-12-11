package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.reifold.app.data.local.entity.SavedViewEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedViewDao {

    @Query(
        "SELECT * FROM saved_views " +
            "WHERE (:projectId IS NULL AND projectId IS NULL) OR projectId = :projectId " +
            "ORDER BY isDefault DESC, sortOrder, name",
    )
    fun observeForProject(projectId: String?): Flow<List<SavedViewEntity>>

    @Query("SELECT * FROM saved_views WHERE workspaceId = :workspaceId ORDER BY sortOrder, name")
    fun observeForWorkspace(workspaceId: String): Flow<List<SavedViewEntity>>

    /** The workspace's own views, the ones that belong to no project. */
    @Query(
        "SELECT * FROM saved_views WHERE workspaceId = :workspaceId AND projectId IS NULL " +
            "ORDER BY isDefault DESC, sortOrder, name",
    )
    fun observeWorkspaceViews(workspaceId: String): Flow<List<SavedViewEntity>>

    @Query("SELECT * FROM saved_views WHERE id = :id")
    suspend fun find(id: String): SavedViewEntity?

    @Query(
        "SELECT * FROM saved_views WHERE projectId = :projectId " +
            "ORDER BY isDefault DESC, sortOrder, name LIMIT 1",
    )
    suspend fun findForProject(projectId: String): SavedViewEntity?

    @Query(
        "SELECT * FROM saved_views WHERE projectId = :projectId " +
            "ORDER BY isDefault DESC, sortOrder, name",
    )
    suspend fun listForProject(projectId: String): List<SavedViewEntity>

    /** The view the workspace opens with, which belongs to no project. */
    @Query(
        "SELECT * FROM saved_views WHERE workspaceId = :workspaceId AND projectId IS NULL " +
            "ORDER BY isDefault DESC, sortOrder, name LIMIT 1",
    )
    suspend fun findForWorkspace(workspaceId: String): SavedViewEntity?

    @Query(
        "SELECT * FROM saved_views WHERE workspaceId = :workspaceId AND projectId IS NULL " +
            "ORDER BY isDefault DESC, sortOrder, name",
    )
    suspend fun listForWorkspace(workspaceId: String): List<SavedViewEntity>

    @Upsert
    suspend fun upsert(view: SavedViewEntity)

    @Query("DELETE FROM saved_views WHERE id = :id")
    suspend fun delete(id: String)

    @Query(
        "UPDATE saved_views SET isDefault = 0 " +
            "WHERE (:projectId IS NULL AND projectId IS NULL) OR projectId = :projectId",
    )
    suspend fun clearDefaultForProject(projectId: String?)

    @Query(
        "UPDATE saved_views SET isDefault = 0 " +
            "WHERE workspaceId = :workspaceId AND projectId IS NULL",
    )
    suspend fun clearDefaultForWorkspace(workspaceId: String)
}
