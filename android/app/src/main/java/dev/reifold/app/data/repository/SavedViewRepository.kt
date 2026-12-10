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
    private val clock: Clock = Clock.systemUTC(),
) {

    /** Serialises creating the default view, so a first screen and a first tap
     * cannot each write one. */
    private val lock = Mutex()

    fun observeViews(projectId: String): Flow<List<SavedViewEntity>> =
        savedViewDao.observeForProject(projectId)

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
     * Ordering, grouping and the visible properties are applied together, so the
     * sheet writes one consistent configuration instead of three half-states.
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
}
