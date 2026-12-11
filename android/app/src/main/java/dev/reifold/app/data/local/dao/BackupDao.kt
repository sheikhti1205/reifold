package dev.reifold.app.data.local.dao

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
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
 * Whole-table reads and writes for backup and restore. It exists so the backup
 * format names every stored table explicitly instead of copying a database file:
 * an export stays readable, and a schema change has to acknowledge the format.
 */
@Dao
interface BackupDao {

    @Query("SELECT * FROM workspaces ORDER BY id")
    suspend fun workspaces(): List<WorkspaceEntity>

    @Query("SELECT * FROM folders ORDER BY workspaceId, sortOrder, id")
    suspend fun folders(): List<FolderEntity>

    @Query("SELECT * FROM projects ORDER BY id")
    suspend fun projects(): List<ProjectEntity>

    @Query("SELECT * FROM project_statuses ORDER BY projectId, sortOrder, id")
    suspend fun statuses(): List<ProjectStatusEntity>

    @Query("SELECT * FROM tasks ORDER BY projectId, sortKey, id")
    suspend fun tasks(): List<TaskEntity>

    @Query("SELECT * FROM checklist_items ORDER BY taskId, sortKey, id")
    suspend fun checklistItems(): List<ChecklistItemEntity>

    @Query("SELECT * FROM tags ORDER BY workspaceId, name")
    suspend fun tags(): List<TagEntity>

    @Query("SELECT * FROM task_tags ORDER BY taskId, tagId")
    suspend fun taskTags(): List<TaskTagEntity>

    @Query("SELECT * FROM custom_field_definitions ORDER BY scopeId, sortOrder, id")
    suspend fun customFieldDefinitions(): List<CustomFieldDefinitionEntity>

    @Query("SELECT * FROM custom_field_values ORDER BY taskId, fieldDefinitionId")
    suspend fun customFieldValues(): List<CustomFieldValueEntity>

    @Query("SELECT * FROM saved_views ORDER BY projectId, sortOrder, id")
    suspend fun savedViews(): List<SavedViewEntity>

    @Query("SELECT * FROM activity_events ORDER BY createdAt, id")
    suspend fun activity(): List<ActivityEventEntity>

    @Query("SELECT * FROM reminders ORDER BY taskId, triggerAt, id")
    suspend fun reminders(): List<ReminderEntity>

    @Upsert
    suspend fun insertWorkspaces(items: List<WorkspaceEntity>)

    @Upsert
    suspend fun insertFolders(items: List<FolderEntity>)

    @Upsert
    suspend fun insertProjects(items: List<ProjectEntity>)

    @Upsert
    suspend fun insertStatuses(items: List<ProjectStatusEntity>)

    @Upsert
    suspend fun insertTasks(items: List<TaskEntity>)

    @Upsert
    suspend fun insertChecklistItems(items: List<ChecklistItemEntity>)

    @Upsert
    suspend fun insertTags(items: List<TagEntity>)

    @Upsert
    suspend fun insertTaskTags(items: List<TaskTagEntity>)

    @Upsert
    suspend fun insertCustomFieldDefinitions(items: List<CustomFieldDefinitionEntity>)

    @Upsert
    suspend fun insertCustomFieldValues(items: List<CustomFieldValueEntity>)

    @Upsert
    suspend fun insertSavedViews(items: List<SavedViewEntity>)

    @Upsert
    suspend fun insertActivity(items: List<ActivityEventEntity>)

    @Upsert
    suspend fun insertReminders(items: List<ReminderEntity>)

    @Query("DELETE FROM activity_events")
    suspend fun clearActivity()

    @Query("DELETE FROM reminders")
    suspend fun clearReminders()

    @Query("DELETE FROM checklist_items")
    suspend fun clearChecklistItems()

    @Query("DELETE FROM task_tags")
    suspend fun clearTaskTags()

    @Query("DELETE FROM custom_field_values")
    suspend fun clearCustomFieldValues()

    @Query("DELETE FROM custom_field_definitions")
    suspend fun clearCustomFieldDefinitions()

    @Query("DELETE FROM tags")
    suspend fun clearTags()

    @Query("DELETE FROM saved_views")
    suspend fun clearSavedViews()

    @Query("DELETE FROM tasks")
    suspend fun clearTasks()

    @Query("DELETE FROM project_statuses")
    suspend fun clearStatuses()

    @Query("DELETE FROM projects")
    suspend fun clearProjects()

    @Query("DELETE FROM folders")
    suspend fun clearFolders()

    @Query("DELETE FROM workspaces")
    suspend fun clearWorkspaces()
}
