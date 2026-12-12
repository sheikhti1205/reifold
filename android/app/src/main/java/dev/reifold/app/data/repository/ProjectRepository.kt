package dev.reifold.app.data.repository

import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.ProjectColour
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.Transactor
import dev.reifold.app.data.local.dao.ProjectDao
import dev.reifold.app.data.local.dao.TaskDao
import dev.reifold.app.data.local.entity.ProjectEntity
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.model.ProjectSummary
import dev.reifold.app.data.model.StatusPosition
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.Flow

/**
 * Projects own their statuses. Archiving keeps every task and can be undone; only
 * an explicit delete removes a project with its tasks and statuses.
 */
class ProjectRepository(
    private val projectDao: ProjectDao,
    private val taskDao: TaskDao,
    private val activity: ActivityRecorder,
    private val defaultStatuses: List<DefaultStatus>,
    private val transactor: Transactor,
    private val clock: Clock = Clock.systemUTC(),
) {

    fun observeActiveProjects(): Flow<List<ProjectEntity>> = projectDao.observeActive()

    fun observeArchivedProjects(): Flow<List<ProjectEntity>> = projectDao.observeArchived()

    fun observeActiveSummaries(): Flow<List<ProjectSummary>> = projectDao.observeActiveSummaries()

    fun observeArchivedSummaries(): Flow<List<ProjectSummary>> = projectDao.observeArchivedSummaries()

    fun observeProject(projectId: String): Flow<ProjectEntity?> = projectDao.observeProject(projectId)

    fun observeStatuses(projectId: String): Flow<List<ProjectStatusEntity>> =
        projectDao.observeStatuses(projectId)

    /** The status a quick capture lands in, before any task exists to choose one. */
    suspend fun firstStatus(projectId: String): ProjectStatusEntity? =
        projectDao.firstStatus(projectId)

    /** The same choice for new work: a capture never lands in a finished status. */
    suspend fun firstOpenStatus(projectId: String): ProjectStatusEntity? =
        projectDao.firstOpenStatus(projectId)

    suspend fun createProject(workspaceId: String, name: String): ProjectEntity {
        val cleanName = validateName(name)
        val now = clock.instant()
        val projectId = UUID.randomUUID().toString()
        val project = ProjectEntity(
            id = projectId,
            workspaceId = workspaceId,
            name = cleanName,
            sortKey = projectDao.maxSortKey() + 1.0,
            createdAt = now,
            updatedAt = now,
        )
        val statuses = defaultStatuses.mapIndexed { index, status ->
            ProjectStatusEntity(
                id = UUID.randomUUID().toString(),
                projectId = projectId,
                name = status.name,
                category = status.category,
                sortOrder = index,
            )
        }
        activity.record(
            type = ActivityEventType.CREATED,
            entityType = ActivityRecorder.ENTITY_PROJECT,
            entityId = projectId,
            workspaceId = workspaceId,
            subject = cleanName,
        ) {
            projectDao.create(project, statuses)
        }
        return project
    }

    suspend fun renameProject(project: ProjectEntity, name: String) {
        updateProject(
            project = project,
            name = name,
            description = project.description,
            colour = ProjectColour.fromStoredName(project.colour),
            isStarred = project.isStarred,
        )
    }

    /**
     * The project's own facts, edited in one place. A name is required and bounded,
     * a description is trimmed and bounded, and the colour is one of the stored
     * markers or none. Asking for the state the project already has writes nothing
     * and records nothing.
     */
    suspend fun updateProject(
        project: ProjectEntity,
        name: String,
        description: String?,
        colour: ProjectColour?,
        isStarred: Boolean,
        folderId: String? = project.folderId,
    ) {
        val cleanName = validateName(name)
        val cleanDescription = description?.trim()?.takeIf { it.isNotEmpty() }
        require(cleanDescription == null || cleanDescription.length <= MAX_DESCRIPTION_LENGTH) {
            "A description is limited to $MAX_DESCRIPTION_LENGTH characters"
        }
        val updated = project.copy(
            name = cleanName,
            description = cleanDescription,
            folderId = folderId,
            colour = colour?.name,
            isStarred = isStarred,
            updatedAt = clock.instant(),
        )
        if (updated.copy(updatedAt = project.updatedAt) == project) return
        activity.record(
            type = ActivityEventType.UPDATED,
            entityType = ActivityRecorder.ENTITY_PROJECT,
            entityId = project.id,
            workspaceId = project.workspaceId,
            subject = cleanName,
        ) {
            projectDao.upsert(updated)
        }
    }

    suspend fun archiveProject(projectId: String) {
        val project = requireProject(projectId)
        activity.record(
            type = ActivityEventType.ARCHIVED,
            entityType = ActivityRecorder.ENTITY_PROJECT,
            entityId = project.id,
            workspaceId = project.workspaceId,
            subject = project.name,
        ) {
            projectDao.archive(projectId, clock.instant())
        }
    }

    suspend fun restoreProject(projectId: String) {
        val project = requireProject(projectId)
        activity.record(
            type = ActivityEventType.RESTORED,
            entityType = ActivityRecorder.ENTITY_PROJECT,
            entityId = project.id,
            workspaceId = project.workspaceId,
            subject = project.name,
        ) {
            projectDao.restore(projectId, clock.instant())
        }
    }

    suspend fun deleteProject(projectId: String) {
        val project = requireProject(projectId)
        activity.record(
            type = ActivityEventType.DELETED,
            entityType = ActivityRecorder.ENTITY_PROJECT,
            entityId = project.id,
            workspaceId = project.workspaceId,
            subject = project.name,
        ) {
            projectDao.delete(projectId)
        }
    }

    /**
     * A status that still holds tasks is refused, and so is the last status that
     * can take new work or the last one that can finish it. Moving the tasks is
     * the user's decision, and a project without either kind of status has a
     * checkbox that cannot work. A finished task that came from this status keeps
     * no memory of it, so reopening it lands in the fallback the screen gives.
     */
    suspend fun deleteStatus(statusId: String) {
        // The checks and the writes share one transaction, so two deletes cannot
        // each pass against the same siblings and remove the last column of a
        // kind between them.
        transactor.inTransaction {
            val status = requireStatus(statusId)
            if (taskDao.countForStatus(statusId) > 0) {
                throw IllegalStateException("Move the tasks in this status before deleting it")
            }
            val siblings = projectDao.statuses(status.projectId)
            check(siblings.size > 1) {
                "A project keeps at least one status"
            }
            check(
                siblings.any { it.id != statusId && it.category != StatusCategory.DONE },
            ) {
                "A project keeps a status for new work"
            }
            check(
                siblings.any { it.id != statusId && it.category == StatusCategory.DONE },
            ) {
                "A project keeps a status for finished work"
            }
            taskDao.forgetPreviousStatus(statusId, clock.instant())
            projectDao.deleteStatus(statusId)
        }
    }

    /** A new status lands after the ones the project already has. */
    suspend fun addStatus(projectId: String, name: String, category: StatusCategory) {
        addStatus(projectId, name, category, colour = null)
    }

    suspend fun addStatus(
        projectId: String,
        name: String,
        category: StatusCategory,
        colour: ProjectColour?,
    ) {
        // Positions are a sort key, not data the person set. A file can bring one
        // outside the band the board writes, so renumber the columns before
        // adding instead of leaving a project that can never take another one.
        // The name is checked first so a rejected one cannot renumber anything,
        // and the read and the write share a transaction so two adds cannot pick
        // the same position or overwrite each other's renumber.
        val cleanName = validateName(name)
        transactor.inTransaction {
            val statuses = projectDao.statuses(projectId)
            val ordered = if (statuses.any { it.sortOrder !in 0 until StatusPosition.MAX }) {
                statuses.mapIndexed { index, status -> status.copy(sortOrder = index) }
                    .also { projectDao.upsertStatuses(it) }
            } else {
                statuses
            }
            projectDao.upsertStatus(
                ProjectStatusEntity(
                    id = UUID.randomUUID().toString(),
                    projectId = projectId,
                    name = cleanName,
                    category = category,
                    sortOrder = (ordered.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                    colour = colour?.name,
                ),
            )
        }
    }

    /**
     * A status's label and marker are written together, so a rename and a colour
     * change can never race each other and put the old label back. The category is
     * kept, so progress never moves because of a label.
     */
    suspend fun updateStatus(statusId: String, name: String, colour: ProjectColour?) {
        val status = requireStatus(statusId)
        val cleanName = validateName(name)
        val stored = colour?.name
        if (cleanName == status.name && stored == status.colour) return
        projectDao.upsertStatus(status.copy(name = cleanName, colour = stored))
    }

    /**
     * Moves one status past its neighbour and writes the order the list now shows,
     * so a swap never leaves two statuses claiming the same place. The read and
     * the write share one transaction: two moves racing on the same project would
     * otherwise each order the list before the other's write lands, and leave two
     * columns on one position.
     */
    suspend fun moveStatus(statusId: String, up: Boolean) {
        transactor.inTransaction {
            val status = requireStatus(statusId)
            val ordered = projectDao.statuses(status.projectId)
            val index = ordered.indexOfFirst { it.id == statusId }
            if (index < 0) return@inTransaction
            val target = if (up) index - 1 else index + 1
            if (target !in ordered.indices) return@inTransaction
            val reordered = ordered.toMutableList().apply { add(target, removeAt(index)) }
            val changed = reordered.mapIndexedNotNull { position, item ->
                if (item.sortOrder == position) null else item.copy(sortOrder = position)
            }
            if (changed.isNotEmpty()) projectDao.upsertStatuses(changed)
        }
    }

    private suspend fun requireStatus(statusId: String): ProjectStatusEntity =
        projectDao.findStatus(statusId) ?: throw IllegalArgumentException("Unknown status")

    private suspend fun requireProject(projectId: String): ProjectEntity =
        projectDao.find(projectId) ?: throw IllegalArgumentException("Unknown project")

    private fun validateName(name: String): String {
        val cleanName = name.trim().takeIf { it.isNotEmpty() }
            ?: throw IllegalArgumentException("A name is required")
        require(cleanName.length <= MAX_NAME_LENGTH) {
            "A name is limited to $MAX_NAME_LENGTH characters"
        }
        return cleanName
    }

    companion object {
        const val MAX_NAME_LENGTH = 120
        const val MAX_DESCRIPTION_LENGTH = 500
    }
}
