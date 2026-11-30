package dev.reifold.app.data.model

import androidx.room.ColumnInfo
import androidx.room.Embedded
import dev.reifold.app.data.local.entity.TaskEntity

/** A task with its project's name, for lists that span more than one project. */
data class TaskSummary(
    @Embedded val task: TaskEntity,
    @ColumnInfo(name = "projectName") val projectName: String,
)
