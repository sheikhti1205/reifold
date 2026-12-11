package dev.reifold.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/**
 * A named group of projects. The folder is its own record so it can be renamed
 * and reordered without touching a project, and a project points at the folder it
 * sits in. Two folders in one workspace cannot share a name, because a directory
 * that shows the same heading twice cannot be read.
 */
@Entity(
    tableName = "folders",
    foreignKeys = [
        ForeignKey(
            entity = WorkspaceEntity::class,
            parentColumns = ["id"],
            childColumns = ["workspaceId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["workspaceId", "name"], unique = true)],
)
data class FolderEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val sortOrder: Int = 0,
    val createdAt: Instant,
    val updatedAt: Instant,
)
