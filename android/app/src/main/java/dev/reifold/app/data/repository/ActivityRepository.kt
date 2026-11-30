package dev.reifold.app.data.repository

import dev.reifold.app.data.local.dao.ActivityDao
import dev.reifold.app.data.local.entity.ActivityEventEntity
import kotlinx.coroutines.flow.Flow

/** Reads the lines the repositories record. Nothing here derives history. */
class ActivityRepository(private val activityDao: ActivityDao) {

    fun observeRecent(workspaceId: String): Flow<List<ActivityEventEntity>> =
        activityDao.observeRecent(workspaceId)
}
