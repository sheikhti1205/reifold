package dev.reifold.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.reifold.app.core.model.ReminderState
import java.time.Instant

/**
 * A pending reminder for a task. [notificationId] is the id handed to the Android
 * notification manager so a reminder can be cancelled after it is delivered.
 */
@Entity(
    tableName = "reminders",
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
        Index(value = ["state", "triggerAt"]),
    ],
)
data class ReminderEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val triggerAt: Instant,
    val state: ReminderState = ReminderState.PENDING,
    val notificationId: Int? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
)
