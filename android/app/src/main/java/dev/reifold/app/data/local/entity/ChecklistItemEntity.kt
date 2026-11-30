package dev.reifold.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * Checklist items replace subtasks in the first release. Ticking one does not
 * complete the task or change project counts on its own.
 */
@Entity(
    tableName = "checklist_items",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("taskId"),
        Index(value = ["taskId", "sortKey"]),
    ],
)
data class ChecklistItemEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val title: String,
    val isComplete: Boolean = false,
    val sortKey: Double = 0.0,
    val createdAt: Instant,
    val updatedAt: Instant,
)
