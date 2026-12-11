package dev.reifold.app.data

import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.dao.ProjectDao
import dev.reifold.app.data.local.dao.TaskDao
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import java.time.Clock
import java.util.UUID

/**
 * Carries a database written by an earlier build up to the state the screens
 * require. Such a build could delete a project's last column that takes work or
 * its last column that finishes it, and a finished task could keep the id of a
 * column that was gone. This adds only what is missing and forgets only a
 * reference with nothing behind it; values, order and labels stay as they are.
 */
class StoreRepair(
    private val projectDao: ProjectDao,
    private val taskDao: TaskDao,
    private val transactor: Transactor,
    private val clock: Clock = Clock.systemUTC(),
) {

    suspend fun repair(openName: String, doneName: String) {
        transactor.inTransaction {
            projectDao.all().forEach { project ->
                val statuses = projectDao.statuses(project.id)
                val missing = buildList {
                    if (statuses.none { it.category == StatusCategory.DONE }) {
                        add(
                            ProjectStatusEntity(
                                id = UUID.randomUUID().toString(),
                                projectId = project.id,
                                name = doneName,
                                category = StatusCategory.DONE,
                                sortOrder = (statuses.maxOfOrNull { it.sortOrder } ?: -1) + 1,
                            ),
                        )
                    }
                    if (statuses.none { it.category != StatusCategory.DONE }) {
                        add(
                            ProjectStatusEntity(
                                id = UUID.randomUUID().toString(),
                                projectId = project.id,
                                name = openName,
                                category = StatusCategory.NOT_STARTED,
                                sortOrder = (statuses.minOfOrNull { it.sortOrder } ?: 0) - 1,
                            ),
                        )
                    }
                }
                if (missing.isNotEmpty()) projectDao.upsertStatuses(missing)
            }
            taskDao.forgetDanglingPreviousStatuses(clock.instant())
        }
    }
}
