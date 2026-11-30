package dev.reifold.app.data.repository

import dev.reifold.app.core.model.ActivityEventType
import dev.reifold.app.data.Transactor
import dev.reifold.app.data.local.dao.ActivityDao
import dev.reifold.app.data.local.entity.ActivityEventEntity
import java.time.Clock
import java.util.UUID

/**
 * Writes the line the Inbox shows, together with the change it describes, so the
 * two commit or fail as one.
 *
 * The line keeps the subject as it read at the time. The verb is interface copy
 * and is chosen when the line is drawn, which keeps the list readable after a
 * rename and keeps the wording in the string resources.
 */
class ActivityRecorder(
    private val activityDao: ActivityDao,
    private val transactor: Transactor,
    private val clock: Clock = Clock.systemUTC(),
) {

    suspend fun <T> record(
        type: ActivityEventType,
        entityType: String,
        entityId: String,
        workspaceId: String,
        subject: String,
        change: suspend () -> T,
    ): T = transactor.inTransaction {
        val result = change()
        activityDao.record(
            ActivityEventEntity(
                id = UUID.randomUUID().toString(),
                workspaceId = workspaceId,
                entityType = entityType,
                entityId = entityId,
                type = type,
                subject = subject,
                createdAt = clock.instant(),
            ),
        )
        result
    }

    companion object {
        const val ENTITY_TASK = "task"
        const val ENTITY_PROJECT = "project"
    }
}
