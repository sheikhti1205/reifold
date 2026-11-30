package dev.reifold.app.data.repository

import dev.reifold.app.core.model.WorkspaceKind
import dev.reifold.app.data.local.dao.WorkspaceDao
import dev.reifold.app.data.local.entity.WorkspaceEntity
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The personal workspace exists before any project does. Creation is serialised so
 * two startup callers cannot leave two personal workspaces behind.
 */
class WorkspaceRepository(
    private val workspaceDao: WorkspaceDao,
    private val personalWorkspaceName: String,
    private val clock: Clock = Clock.systemUTC(),
) {

    private val creationLock = Mutex()

    fun observePersonalWorkspace(): Flow<WorkspaceEntity?> = workspaceDao.observePersonalWorkspace()

    suspend fun ensurePersonalWorkspace(): WorkspaceEntity = creationLock.withLock {
        workspaceDao.personalWorkspace() ?: createPersonalWorkspace()
    }

    private suspend fun createPersonalWorkspace(): WorkspaceEntity {
        val now = clock.instant()
        val workspace = WorkspaceEntity(
            id = UUID.randomUUID().toString(),
            kind = WorkspaceKind.PERSONAL,
            name = personalWorkspaceName,
            createdAt = now,
            updatedAt = now,
        )
        workspaceDao.upsert(workspace)
        return workspace
    }
}
