package dev.reifold.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL
import dev.reifold.app.data.local.dao.ActivityDao
import dev.reifold.app.data.local.dao.BackupDao
import dev.reifold.app.data.local.dao.ChecklistDao
import dev.reifold.app.data.local.dao.CustomFieldDao
import dev.reifold.app.data.local.dao.FolderDao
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
import dev.reifold.app.data.local.entity.FolderEntity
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
        FolderEntity::class,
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
    version = 3,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ReiFoldDatabase : RoomDatabase() {

    abstract fun workspaceDao(): WorkspaceDao

    abstract fun projectDao(): ProjectDao

    abstract fun folderDao(): FolderDao

    abstract fun taskDao(): TaskDao

    abstract fun checklistDao(): ChecklistDao

    abstract fun customFieldDao(): CustomFieldDao

    abstract fun tagDao(): TagDao

    abstract fun savedViewDao(): SavedViewDao

    abstract fun activityDao(): ActivityDao

    abstract fun reminderDao(): ReminderDao

    abstract fun backupDao(): BackupDao

    companion object {
        const val NAME = "reifold.db"

        /**
         * Version 2 adds the trash. A deleted task keeps its row and sets
         * [TaskEntity.deletedAt], so restoring needs no copy of the data.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL("ALTER TABLE tasks ADD COLUMN deletedAt INTEGER DEFAULT NULL")
            }
        }

        /**
         * Version 3 adds folders. A project already carries a nullable folder id,
         * so the migration only adds the table the id will point at; every
         * existing project stays ungrouped.
         */
        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(connection: SQLiteConnection) {
                connection.execSQL(
                    "CREATE TABLE IF NOT EXISTS `folders` (" +
                        "`id` TEXT NOT NULL, " +
                        "`workspaceId` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL COLLATE NOCASE, " +
                        "`sortOrder` INTEGER NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`), " +
                        "FOREIGN KEY(`workspaceId`) REFERENCES `workspaces`(`id`) " +
                        "ON UPDATE NO ACTION ON DELETE CASCADE )",
                )
                connection.execSQL(
                    "CREATE UNIQUE INDEX IF NOT EXISTS " +
                        "`index_folders_workspaceId_name` ON `folders` (`workspaceId`, `name`)",
                )
            }
        }

        fun build(context: Context): ReiFoldDatabase =
            Room.databaseBuilder(context, ReiFoldDatabase::class.java, NAME)
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build()
    }
}
