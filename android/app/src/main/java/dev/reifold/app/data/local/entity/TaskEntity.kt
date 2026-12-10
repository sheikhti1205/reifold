package dev.reifold.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.reifold.app.core.model.Priority
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

/**
 * The single task record every view reads.
 *
 * A date-only deadline lives in [dueDate]. [dueTime] and [timeZoneId] are
 * populated only when the user explicitly chooses a timed deadline, so a plain
 * deadline never shifts when the time zone changes.
 */
@Entity(
    tableName = "tasks",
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
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = ProjectStatusEntity::class,
            parentColumns = ["id"],
            childColumns = ["statusId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [
        Index("workspaceId"),
        Index("projectId"),
        Index("statusId"),
        Index(value = ["projectId", "archivedAt"]),
        Index(value = ["projectId", "completedAt"]),
        Index(value = ["workspaceId", "dueDate"]),
    ],
)
data class TaskEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    val projectId: String,
    val statusId: String,
    /** The status a completed task returns to when it is reopened. */
    val previousStatusId: String? = null,
    val title: String,
    val description: String? = null,
    val priority: Priority = Priority.NONE,
    val startDate: LocalDate? = null,
    val plannedDate: LocalDate? = null,
    val dueDate: LocalDate? = null,
    val dueTime: LocalTime? = null,
    val timeZoneId: String? = null,
    val estimateMinutes: Int? = null,
    val sortKey: Double = 0.0,
    /** Presentation only. */
    val markerColour: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
    val completedAt: Instant? = null,
    val archivedAt: Instant? = null,
    /**
     * Set when the task is deleted. A deleted task leaves every list and waits in
     * its project's trash until it is restored or deleted for good, so a wrong tap
     * never costs the work.
     */
    val deletedAt: Instant? = null,
)
