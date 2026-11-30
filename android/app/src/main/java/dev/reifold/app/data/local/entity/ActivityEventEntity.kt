package dev.reifold.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.reifold.app.core.model.ActivityEventType
import java.time.Instant

/**
 * What changed, written by the repository in the same transaction as the change.
 * The Inbox reads these rows; it never derives history from the current state.
 */
@Entity(
    tableName = "activity_events",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["workspaceId", "createdAt"]),
        Index(value = ["entityType", "entityId"]),
    ],
)
data class ActivityEventEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val entityType: String,
    val entityId: String,
    val type: ActivityEventType,
    val summary: String,
    val createdAt: Instant,
    val readAt: Instant? = null,
)
