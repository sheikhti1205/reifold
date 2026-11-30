package dev.reifold.app.data.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import dev.reifold.app.data.local.entity.ProjectEntity

/** A project with the number of its tasks that are not archived. */
data class ProjectSummary(
    @Embedded val project: ProjectEntity,
    @ColumnInfo(name = "activeTaskCount") val activeTaskCount: Int,
)
