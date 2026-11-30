package dev.reifold.app.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import dev.reifold.app.core.model.CustomFieldScope
import dev.reifold.app.core.model.CustomFieldType
import java.time.Instant

/**
 * Definitions carry stable IDs, so renaming a field never breaks the values that
 * point at it. Options and validation are JSON because their shape depends on the
 * type; they are parsed and validated in the repository, never concatenated into
 * SQL.
 */
@Entity(
    tableName = "custom_field_definitions",
    indices = [
        Index(value = ["scopeType", "scopeId"]),
        Index(value = ["scopeType", "scopeId", "sortOrder"]),
    ],
)
data class CustomFieldDefinitionEntity(
    @PrimaryKey val id: String,
    val scopeType: CustomFieldScope,
    val scopeId: String,
    val name: String,
    val type: CustomFieldType,
    val optionsJson: String? = null,
    val validationJson: String? = null,
    val sortOrder: Int = 0,
    val createdAt: Instant,
    val updatedAt: Instant,
)
