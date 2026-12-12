package dev.reifold.app.data

import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.local.dao.ProjectDao
import dev.reifold.app.data.local.dao.TaskDao
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.model.StatusPosition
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
                val positions = statuses.map { it.sortOrder }
                val missing = buildList {
                    if (statuses.none { it.category == StatusCategory.DONE }) {
                        // Clamped at both ends: a tampered position at either
                        // extreme still produces one inside the band the file
                        // format accepts, instead of a step that wraps or lands
                        // outside it.
                        add(
                            newStatus(
                                projectId = project.id,
                                name = doneName,
                                category = StatusCategory.DONE,
                                position = (positions.maxOrNull() ?: -1)
                                    .coerceIn(-StatusPosition.MAX, StatusPosition.MAX - 1) + 1,
                            ),
                        )
                    }
                    if (statuses.none { it.category != StatusCategory.DONE }) {
                        add(
                            newStatus(
                                projectId = project.id,
                                name = openName,
                                category = StatusCategory.NOT_STARTED,
                                position = (positions.minOrNull() ?: 0)
                                    .coerceIn(-StatusPosition.MAX + 1, StatusPosition.MAX) - 1,
                            ),
                        )
                    }
                }
                if (missing.isEmpty()) return@forEach
                val taken = positions.toSet()
                val clash = missing.any { it.sortOrder in taken } ||
                    missing.map { it.sortOrder }.toSet().size != missing.size
                if (clash) {
                    // A position at the edge leaves no free slot beside it, and
                    // two columns sharing a position would put the finished one
                    // wherever its name sorts. Positions are the store's own
                    // ordering, so renumber and append the missing columns.
                    val kept = statuses.sortedBy { it.sortOrder }
                        .mapIndexed { index, status -> status.copy(sortOrder = index) }
                    projectDao.upsertStatuses(
                        kept + missing.mapIndexed { index, status ->
                            status.copy(sortOrder = kept.size + index)
                        },
                    )
                } else {
                    projectDao.upsertStatuses(missing)
                }
            }
            taskDao.forgetDanglingPreviousStatuses(clock.instant())
        }
    }

    private fun newStatus(
        projectId: String,
        name: String,
        category: StatusCategory,
        position: Int,
    ) = ProjectStatusEntity(
        id = UUID.randomUUID().toString(),
        projectId = projectId,
        name = name,
        category = category,
        sortOrder = position,
    )
}
