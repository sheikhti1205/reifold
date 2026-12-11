package dev.reifold.app.data.repository

import dev.reifold.app.core.model.LayoutType
import dev.reifold.app.data.Transactor
import dev.reifold.app.data.local.dao.ProjectDao
import dev.reifold.app.data.local.dao.SavedViewDao
import dev.reifold.app.data.local.entity.SavedViewEntity
import dev.reifold.app.data.view.TaskFilter
import dev.reifold.app.data.view.GroupBy
import dev.reifold.app.data.view.TaskProperty
import dev.reifold.app.data.view.TaskSort
import dev.reifold.app.data.view.ViewConfig
import dev.reifold.app.data.view.ViewConfigCodec
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * The views of a project. A view is a query and a presentation definition over the
 * one task record, never a copy of the tasks.
 *
 * The first look at a project creates its default view, so a screen always has a
 * layout to draw instead of inventing one. Creating it is idempotent: a second
 * look finds the view that the first one wrote.
 */
class SavedViewRepository(
    private val savedViewDao: SavedViewDao,
    private val projectDao: ProjectDao,
    private val transactor: Transactor,
    private val defaultViewName: String,
    private val workspaceViewName: String = defaultViewName,
    private val clock: Clock = Clock.systemUTC(),
) {

    /** Serialises creating the default view, so a first screen and a first tap
     * cannot each write one. */
    private val lock = Mutex()

    fun observeViews(projectId: String): Flow<List<SavedViewEntity>> =
        savedViewDao.observeForProject(projectId)

    /** The workspace's own views, which describe the list across every project. */
    fun observeWorkspaceViews(workspaceId: String): Flow<List<SavedViewEntity>> =
        savedViewDao.observeWorkspaceViews(workspaceId)

    suspend fun ensureView(projectId: String): SavedViewEntity = lock.withLock {
        transactor.inTransaction {
            savedViewDao.findForProject(projectId)?.let { return@inTransaction it }

            val project = projectDao.find(projectId)
                ?: throw IllegalArgumentException("Unknown project")
            val now = clock.instant()
            val view = SavedViewEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = project.workspaceId,
                projectId = projectId,
                name = defaultViewName,
                layoutType = LayoutType.LIST,
                configJson = ViewConfigCodec.encode(ViewConfig(LayoutType.LIST)),
                isDefault = true,
                sortOrder = 0,
                createdAt = now,
                updatedAt = now,
            )
            savedViewDao.upsert(view)
            view
        }
    }

    /**
     * The workspace keeps its own view for the flat list across projects. It is
     * created on first use for the same reason a project's is: a screen needs a
     * layout to draw instead of inventing one.
     */
    suspend fun ensureWorkspaceView(workspaceId: String): SavedViewEntity = lock.withLock {
        transactor.inTransaction {
            savedViewDao.findForWorkspace(workspaceId)?.let { return@inTransaction it }

            val now = clock.instant()
            val view = SavedViewEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = workspaceId,
                projectId = null,
                name = workspaceViewName,
                layoutType = LayoutType.LIST,
                configJson = ViewConfigCodec.encode(ViewConfig(LayoutType.LIST)),
                isDefault = true,
                sortOrder = 0,
                createdAt = now,
                updatedAt = now,
            )
            savedViewDao.upsert(view)
            view
        }
    }

    suspend fun setLayout(viewId: String, layout: LayoutType) {
        transactor.inTransaction {
            val view = savedViewDao.find(viewId)
                ?: throw IllegalArgumentException("Unknown view")
            if (view.layoutType == layout) return@inTransaction
            savedViewDao.upsert(
                view.copy(
                    layoutType = layout,
                    configJson = ViewConfigCodec.encode(
                        ViewConfigCodec.decode(view.configJson).copy(layout = layout),
                    ),
                    updatedAt = clock.instant(),
                ),
            )
        }
    }

    /** The filter is stored with the view, so closing the project does not drop it. */
    suspend fun setFilter(viewId: String, filter: TaskFilter) {
        transactor.inTransaction {
            val view = savedViewDao.find(viewId)
                ?: throw IllegalArgumentException("Unknown view")
            val config = ViewConfigCodec.decode(view.configJson)
            if (config.filter == filter) return@inTransaction
            savedViewDao.upsert(
                view.copy(
                    configJson = ViewConfigCodec.encode(config.copy(filter = filter)),
                    updatedAt = clock.instant(),
                ),
            )
        }
    }

    /**
     * Sorts, groups and visible properties apply together, so the sheet writes one
     * consistent configuration instead of three half-states.
     */
    suspend fun setPresentation(
        viewId: String,
        sort: TaskSort,
        group: GroupBy,
        visible: Set<TaskProperty>,
    ) {
        transactor.inTransaction {
            val view = savedViewDao.find(viewId)
                ?: throw IllegalArgumentException("Unknown view")
            val config = ViewConfigCodec.decode(view.configJson)
            if (config.sort == sort && config.group == group && config.visible == visible) {
                return@inTransaction
            }
            savedViewDao.upsert(
                view.copy(
                    configJson = ViewConfigCodec.encode(
                        config.copy(sort = sort, group = group, visible = visible),
                    ),
                    updatedAt = clock.instant(),
                ),
            )
        }
    }

    /**
     * A new view starts from the one in use, so naming a variation does not mean
     * choosing everything again. It becomes the view the project opens with, which
     * is what the person just asked for.
     */
    suspend fun createView(projectId: String, name: String): SavedViewEntity =
        transactor.inTransaction {
            val project = projectDao.find(projectId)
                ?: throw IllegalArgumentException("Unknown project")
            insertView(project.workspaceId, projectId, name)
        }

    /** The same for the workspace's flat list, which belongs to no project. */
    suspend fun createWorkspaceView(workspaceId: String, name: String): SavedViewEntity =
        transactor.inTransaction { insertView(workspaceId, null, name) }

    private suspend fun insertView(
        workspaceId: String,
        projectId: String?,
        name: String,
    ): SavedViewEntity {
        val clean = cleanName(name)
        val existing = if (projectId == null) {
            savedViewDao.listForWorkspace(workspaceId)
        } else {
            savedViewDao.listForProject(projectId)
        }
        val source = existing.firstOrNull { it.isDefault } ?: existing.firstOrNull()
        val now = clock.instant()
        val view = SavedViewEntity(
            id = UUID.randomUUID().toString(),
            workspaceId = workspaceId,
            projectId = projectId,
            name = clean,
            layoutType = source?.layoutType ?: LayoutType.LIST,
            configJson = source?.configJson
                ?: ViewConfigCodec.encode(ViewConfig(LayoutType.LIST)),
            isDefault = true,
            sortOrder = (existing.maxOfOrNull { it.sortOrder } ?: 0) + 1,
            createdAt = now,
            updatedAt = now,
        )
        if (projectId == null) {
            savedViewDao.clearDefaultForWorkspace(workspaceId)
        } else {
            savedViewDao.clearDefaultForProject(projectId)
        }
        savedViewDao.upsert(view)
        return view
    }

    /** Switching views changes which one the project opens with, nothing else. */
    suspend fun selectView(projectId: String, viewId: String) {
        transactor.inTransaction {
            val view = savedViewDao.find(viewId)
                ?: throw IllegalArgumentException("Unknown view")
            if (view.projectId != projectId) throw IllegalArgumentException("View belongs elsewhere")
            if (view.isDefault) return@inTransaction
            savedViewDao.clearDefaultForProject(projectId)
            savedViewDao.upsert(view.copy(isDefault = true, updatedAt = clock.instant()))
        }
    }

    /** The same for the workspace's own views. */
    suspend fun selectWorkspaceView(workspaceId: String, viewId: String) {
        transactor.inTransaction {
            val view = savedViewDao.find(viewId)
                ?: throw IllegalArgumentException("Unknown view")
            if (view.projectId != null || view.workspaceId != workspaceId) {
                throw IllegalArgumentException("View belongs elsewhere")
            }
            if (view.isDefault) return@inTransaction
            savedViewDao.clearDefaultForWorkspace(workspaceId)
            savedViewDao.upsert(view.copy(isDefault = true, updatedAt = clock.instant()))
        }
    }

    suspend fun renameView(viewId: String, name: String) {
        val clean = cleanName(name)
        transactor.inTransaction {
            val view = savedViewDao.find(viewId)
                ?: throw IllegalArgumentException("Unknown view")
            if (view.name == clean) return@inTransaction
            savedViewDao.upsert(view.copy(name = clean, updatedAt = clock.instant()))
        }
    }

    /**
     * Reset removes the settings this release can change and keeps the layout, so
     * a board stays a board and only its filter, order, grouping and row details
     * return to what a new view starts with.
     */
    suspend fun resetView(viewId: String) {
        transactor.inTransaction {
            val view = savedViewDao.find(viewId)
                ?: throw IllegalArgumentException("Unknown view")
            savedViewDao.upsert(
                view.copy(
                    configJson = ViewConfigCodec.encode(ViewConfig(layout = view.layoutType)),
                    updatedAt = clock.instant(),
                ),
            )
        }
    }

    /**
     * A screen keeps at least one view, because a screen with no view has nothing
     * to draw. Deleting the view in use makes the first remaining one current.
     */
    suspend fun deleteView(viewId: String) {
        transactor.inTransaction {
            val view = savedViewDao.find(viewId)
                ?: throw IllegalArgumentException("Unknown view")
            val siblings = if (view.projectId == null) {
                savedViewDao.listForWorkspace(view.workspaceId)
            } else {
                savedViewDao.listForProject(view.projectId)
            }
            require(siblings.size > 1) { "A screen keeps at least one view" }
            if (view.isDefault) {
                val next = siblings.first { it.id != view.id }
                savedViewDao.upsert(next.copy(isDefault = true, updatedAt = clock.instant()))
            }
            savedViewDao.delete(view.id)
        }
    }

    private fun cleanName(name: String): String {
        val clean = name.trim()
        require(clean.isNotEmpty()) { "A view needs a name" }
        require(clean.length <= MAX_NAME_LENGTH) {
            "A view name is at most $MAX_NAME_LENGTH characters"
        }
        require(clean.none { it.isISOControl() }) {
            "A view name cannot carry control characters"
        }
        return clean
    }

    companion object {
        const val MAX_NAME_LENGTH = 40
    }
}
