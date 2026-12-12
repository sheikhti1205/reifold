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
 * column that was gone. This adds only what is missing, numbers a project's
 * columns again when a position has left the band or two share one, and forgets
 * only a reference with nothing behind it; labels, kinds and ids stay as they
 * are, so a task's column still resolves.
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
                // A position at either edge leaves no free slot beside it, two
                // columns sharing a position put the finished one wherever its
                // name sorts, and a value outside the band is one the backup
                // format refuses, so the app would export a file it cannot read
                // back. Positions are the store's own ordering, so number the
                // whole project again and append what is missing. That runs even
                // when nothing is missing, which is what clears out-of-band
                // values left by an earlier build.
                val written = positions + missing.map { it.sortOrder }
                val needsNumbering = written.size != written.distinct().size ||
                    written.any { it !in -StatusPosition.MAX..StatusPosition.MAX }
                if (!needsNumbering) {
                    if (missing.isNotEmpty()) projectDao.upsertStatuses(missing)
                    return@forEach
                }
                val kept = statuses.sortedBy { it.sortOrder }
                    .mapIndexed { index, status -> status.copy(sortOrder = index) }
                // A missing column keeps its place on the board: one that takes
                // work stands before the existing columns, one that finishes it
                // after them.
                val front = missing.filter { it.category != StatusCategory.DONE }
                    .mapIndexed { index, status ->
                        status.copy(sortOrder = index - missing.size)
                    }
                val back = missing.filter { it.category == StatusCategory.DONE }
                    .mapIndexed { index, status ->
                        status.copy(sortOrder = kept.size + index)
                    }
                projectDao.upsertStatuses(front + kept + back)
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
