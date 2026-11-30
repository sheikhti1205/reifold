package dev.reifold.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.reifold.app.core.model.StatusCategory

@Entity(
    tableName = "project_statuses",
    foreignKeys = [
        ForeignKey(
            entity = ProjectEntity::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("projectId"),
        Index(value = ["projectId", "sortOrder"]),
    ],
)
data class ProjectStatusEntity(
    @PrimaryKey val id: String,
    val projectId: String,
    val name: String,
    val category: StatusCategory,
    val sortOrder: Int,
    val colour: String? = null,
    /** Null means no limit. The board warns rather than blocking work. */
    val wipLimit: Int? = null,
)
