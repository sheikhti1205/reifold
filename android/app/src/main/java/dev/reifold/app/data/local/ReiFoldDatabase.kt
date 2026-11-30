package dev.reifold.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import dev.reifold.app.data.local.dao.ActivityDao
import dev.reifold.app.data.local.dao.ChecklistDao
import dev.reifold.app.data.local.dao.ProjectDao
import dev.reifold.app.data.local.dao.ReminderDao
import dev.reifold.app.data.local.dao.SavedViewDao
import dev.reifold.app.data.local.dao.TagDao
import dev.reifold.app.data.local.dao.TaskDao
import dev.reifold.app.data.local.dao.WorkspaceDao
import dev.reifold.app.data.local.entity.ActivityEventEntity
import dev.reifold.app.data.local.entity.ChecklistItemEntity
import dev.reifold.app.data.local.entity.CustomFieldDefinitionEntity
import dev.reifold.app.data.local.entity.CustomFieldValueEntity
import dev.reifold.app.data.local.entity.ProjectEntity
import dev.reifold.app.data.local.entity.ProjectStatusEntity
import dev.reifold.app.data.local.entity.ReminderEntity
import dev.reifold.app.data.local.entity.SavedViewEntity
import dev.reifold.app.data.local.entity.TagEntity
import dev.reifold.app.data.local.entity.TaskEntity
import dev.reifold.app.data.local.entity.TaskTagEntity
import dev.reifold.app.data.local.entity.WorkspaceEntity

/**
 * The local source of truth for tasks, projects and their configuration.
 *
 * Data is device-local: there is no remote copy and no privileged key in the app.
 */
@Database(
    entities = [
        WorkspaceEntity::class,
        ProjectEntity::class,
        ProjectStatusEntity::class,
        TaskEntity::class,
        ChecklistItemEntity::class,
        TagEntity::class,
        TaskTagEntity::class,
        CustomFieldDefinitionEntity::class,
        CustomFieldValueEntity::class,
        SavedViewEntity::class,
        ActivityEventEntity::class,
        ReminderEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ReiFoldDatabase : RoomDatabase() {

    abstract fun workspaceDao(): WorkspaceDao

    abstract fun projectDao(): ProjectDao

    abstract fun taskDao(): TaskDao

    abstract fun checklistDao(): ChecklistDao

    abstract fun tagDao(): TagDao

    abstract fun savedViewDao(): SavedViewDao

    abstract fun activityDao(): ActivityDao

    abstract fun reminderDao(): ReminderDao

    companion object {
        const val NAME = "reifold.db"

        fun build(context: Context): ReiFoldDatabase =
            Room.databaseBuilder(context, ReiFoldDatabase::class.java, NAME).build()
    }
}
