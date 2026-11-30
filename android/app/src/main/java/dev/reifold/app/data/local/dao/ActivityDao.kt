package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import dev.reifold.app.data.local.entity.ActivityEventEntity
import java.time.Instant
import kotlinx.coroutines.flow.Flow

@Dao
interface ActivityDao {

    /**
     * Newest first. Two changes can share a millisecond, so the row itself breaks
     * the tie and the later write stays on top.
     */
    @Query(
        "SELECT * FROM activity_events WHERE workspaceId = :workspaceId " +
            "ORDER BY createdAt DESC, rowid DESC",
    )
    fun observeRecent(workspaceId: String): Flow<List<ActivityEventEntity>>

    @Query(
        "SELECT COUNT(*) FROM activity_events WHERE workspaceId = :workspaceId AND readAt IS NULL",
    )
    fun observeUnreadCount(workspaceId: String): Flow<Int>

    @Upsert
    suspend fun record(event: ActivityEventEntity)

    @Query("UPDATE activity_events SET readAt = :at WHERE workspaceId = :workspaceId AND readAt IS NULL")
    suspend fun markAllRead(workspaceId: String, at: Instant)
}
