package dev.reifold.app.data.backup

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
import java.time.Instant

/** Everything a backup carries, table by table. */
data class BackupData(
    val exportedAt: Instant,
    val workspaces: List<WorkspaceEntity> = emptyList(),
    val folders: List<FolderEntity> = emptyList(),
    val projects: List<ProjectEntity> = emptyList(),
    val statuses: List<ProjectStatusEntity> = emptyList(),
    val tasks: List<TaskEntity> = emptyList(),
    val checklistItems: List<ChecklistItemEntity> = emptyList(),
    val tags: List<TagEntity> = emptyList(),
    val taskTags: List<TaskTagEntity> = emptyList(),
    val customFieldDefinitions: List<CustomFieldDefinitionEntity> = emptyList(),
    val customFieldValues: List<CustomFieldValueEntity> = emptyList(),
    val savedViews: List<SavedViewEntity> = emptyList(),
    val activity: List<ActivityEventEntity> = emptyList(),
    val reminders: List<ReminderEntity> = emptyList(),
) {
    val isEmpty: Boolean
        get() = workspaces.isEmpty() && projects.isEmpty() && tasks.isEmpty()
}

/** Why a file could not be read as a backup. Each maps to one sentence in the UI. */
enum class BackupProblem {
    /** The file is not JSON, or not shaped like a backup. */
    NotABackup,

    /** A backup from a newer app version than this one can restore. */
    UnsupportedVersion,

    /** A field inside the file could not be read. */
    Corrupt,

    /** Rows point at rows that are not in the file. */
    BrokenReferences,
}

/** A decode either produced a whole backup or said exactly what is wrong with it. */
sealed interface BackupDecode {
    data class Valid(val data: BackupData) : BackupDecode
    data class Invalid(val problem: BackupProblem) : BackupDecode
}

/** What a restore did, so the screen can say it without guessing. */
sealed interface RestoreResult {
    data object Restored : RestoreResult
    data class Failed(val problem: BackupProblem) : RestoreResult
    data object WriteFailed : RestoreResult
}
