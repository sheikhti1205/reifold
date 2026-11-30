package dev.reifold.app.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

@Entity(
    tableName = "tags",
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
data class TagEntity(
    @PrimaryKey val id: String,
    val workspaceId: String,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val colour: String? = null,
    val createdAt: Instant,
    val updatedAt: Instant,
)
