package dev.reifold.app.data.repository

import dev.reifold.app.data.Transactor
import dev.reifold.app.data.local.dao.FolderDao
import dev.reifold.app.data.local.entity.FolderEntity
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/**
 * Folders group projects in the directory. A folder is a name and a place; the
 * projects inside it keep their own identity, so deleting a folder is not a
 * destructive act and never takes work with it.
 */
class FolderRepository(
    private val folderDao: FolderDao,
    private val transactor: Transactor,
    private val clock: Clock = Clock.systemUTC(),
) {

    fun observeFolders(workspaceId: String): Flow<List<FolderEntity>> =
        folderDao.observe(workspaceId)

    /** A new folder lands after the ones the workspace already has. */
    suspend fun createFolder(workspaceId: String, name: String): FolderEntity {
        val cleanName = validateName(name)
        if (folderDao.findByName(workspaceId, cleanName) != null) {
            throw IllegalStateException("A folder with that name already exists")
        }
        val now = clock.instant()
        val folder = FolderEntity(
            id = UUID.randomUUID().toString(),
            workspaceId = workspaceId,
            name = cleanName,
            sortOrder = folderDao.maxSortOrder(workspaceId) + 1,
            createdAt = now,
            updatedAt = now,
        )
        folderDao.upsert(folder)
        return folder
    }

    suspend fun renameFolder(folderId: String, name: String) {
        val folder = requireFolder(folderId)
        val cleanName = validateName(name)
        if (cleanName == folder.name) return
        val clash = folderDao.findByName(folder.workspaceId, cleanName)
        if (clash != null && clash.id != folder.id) {
            throw IllegalStateException("A folder with that name already exists")
        }
        folderDao.upsert(folder.copy(name = cleanName, updatedAt = clock.instant()))
    }

    /**
     * Taking a folder away leaves its projects in the directory, ungrouped, which
     * is why this asks for nothing more than the folder's id.
     */
    suspend fun deleteFolder(folderId: String) {
        requireFolder(folderId)
        transactor.inTransaction {
            folderDao.releaseProjects(folderId, clock.instant())
            folderDao.delete(folderId)
        }
    }

    private suspend fun requireFolder(folderId: String): FolderEntity =
        folderDao.find(folderId) ?: throw IllegalArgumentException("Unknown folder")

    private fun validateName(name: String): String {
        val cleanName = name.trim().takeIf { it.isNotEmpty() }
            ?: throw IllegalArgumentException("A name is required")
        require(cleanName.length <= MAX_NAME_LENGTH) {
            "A folder name is limited to $MAX_NAME_LENGTH characters"
        }
        return cleanName
    }

    companion object {
        const val MAX_NAME_LENGTH = 80
    }
}
