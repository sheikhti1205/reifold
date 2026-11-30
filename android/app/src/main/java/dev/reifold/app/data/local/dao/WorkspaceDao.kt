package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.reifold.app.data.local.entity.WorkspaceEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WorkspaceDao {

    @Query("SELECT * FROM workspaces WHERE kind = 'PERSONAL' LIMIT 1")
    suspend fun personalWorkspace(): WorkspaceEntity?

    @Query("SELECT * FROM workspaces WHERE kind = 'PERSONAL' LIMIT 1")
    fun observePersonalWorkspace(): Flow<WorkspaceEntity?>

    @Query("SELECT COUNT(*) FROM workspaces")
    suspend fun count(): Int

    @Upsert
    suspend fun upsert(workspace: WorkspaceEntity)
}
