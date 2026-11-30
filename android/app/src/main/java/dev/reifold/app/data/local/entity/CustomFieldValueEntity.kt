package dev.reifold.app.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.LocalDate

/**
 * Typed value columns. Exactly one of them is populated, matching the
 * definition's type; the repository refuses a mismatch rather than storing an
 * unreadable value.
 */
@Entity(
    tableName = "custom_field_values",
    foreignKeys = [
        ForeignKey(
            entity = TaskEntity::class,
            parentColumns = ["id"],
            childColumns = ["taskId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = CustomFieldDefinitionEntity::class,
            parentColumns = ["id"],
            childColumns = ["fieldDefinitionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("taskId"),
        Index("fieldDefinitionId"),
        Index(value = ["taskId", "fieldDefinitionId"], unique = true),
    ],
)
data class CustomFieldValueEntity(
    @PrimaryKey val id: String,
    val taskId: String,
    val fieldDefinitionId: String,
    val textValue: String? = null,
    val numberValue: Double? = null,
    val dateValue: LocalDate? = null,
    val booleanValue: Boolean? = null,
    val jsonValue: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
)
