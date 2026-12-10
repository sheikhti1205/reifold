package dev.reifold.app.data.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import dev.reifold.app.data.local.entity.ProjectEntity

/**
 * A project with the number of its tasks that are not archived or trashed, and of
 * those, the number sitting in a status whose category is done. Progress comes from
 * the status category, never from a status name, so renaming a column cannot move
 * the number.
 */
data class ProjectSummary(
    @Embedded val project: ProjectEntity,
    @ColumnInfo(name = "activeTaskCount") val activeTaskCount: Int,
    @ColumnInfo(name = "doneTaskCount") val doneTaskCount: Int = 0,
)
