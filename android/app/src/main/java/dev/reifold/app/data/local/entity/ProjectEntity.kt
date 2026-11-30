package dev.reifold.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "projects",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("workspaceId"),
        Index(value = ["workspaceId", "archivedAt"]),
    ],
)
data class ProjectEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val name: String,
    val description: String? = null,
    val folderId: String? = null,
    /** Presentation only. Text colours are derived for contrast, never stored here. */
    val colour: String? = null,
    val isStarred: Boolean = false,
    val sortKey: Double = 0.0,
    val createdAt: Instant,
    val updatedAt: Instant,
    val archivedAt: Instant? = null,
)
