package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.reifold.app.data.local.entity.FolderEntity
import java.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface FolderDao {

    @Query("SELECT * FROM folders WHERE workspaceId = :workspaceId ORDER BY sortOrder, name")
    fun observe(workspaceId: String): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders WHERE workspaceId = :workspaceId ORDER BY sortOrder, name")
    suspend fun list(workspaceId: String): List<FolderEntity>

    @Query("SELECT * FROM folders WHERE id = :id")
    suspend fun find(id: String): FolderEntity?

    /** The folder a project sits in, by name, so a duplicate can be refused. */
    @Query("SELECT * FROM folders WHERE workspaceId = :workspaceId AND name = :name")
    suspend fun findByName(workspaceId: String, name: String): FolderEntity?

    @Query("SELECT COALESCE(MAX(sortOrder), -1) FROM folders WHERE workspaceId = :workspaceId")
    suspend fun maxSortOrder(workspaceId: String): Int

    @Upsert
    suspend fun upsert(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE id = :id")
    suspend fun delete(id: String)

    /** Projects outlive their folder: deleting one leaves them without a group. */
    @Query("UPDATE projects SET folderId = NULL, updatedAt = :at WHERE folderId = :folderId")
    suspend fun releaseProjects(folderId: String, at: Instant)
}
