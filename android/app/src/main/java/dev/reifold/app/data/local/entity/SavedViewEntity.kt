package dev.reifold.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.reifold.app.core.model.LayoutType
import java.time.Instant

/**
 * A saved view is a query and presentation definition over canonical tasks, never
 * a copy of them. Deleting a project clears the link instead of deleting the view.
 */
@Entity(
    tableName = "saved_views",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [
        Index("workspaceId"),
        Index("projectId"),
    ],
)
data class SavedViewEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val projectId: String? = null,
    /** Null for a private view owned by the local profile. */
    val ownerId: String? = null,
    val name: String,
    val layoutType: LayoutType,
    val configJson: String,
    val schemaVersion: Int = 1,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Instant,
    val updatedAt: Instant,
)
