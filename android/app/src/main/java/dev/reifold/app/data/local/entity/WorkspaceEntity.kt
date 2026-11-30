package dev.reifold.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import dev.reifold.app.core.model.WorkspaceKind
import java.time.Instant

/**
 * Team workspaces arrive with the team release; the personal workspace is the
 * only one the local build creates.
 */
@Entity(tableName = "workspaces")
data class WorkspaceEntity(
    @PrimaryKey val id: String,
    val kind: WorkspaceKind,
    val name: String,
    val createdAt: Instant,
    val updatedAt: Instant,
)
