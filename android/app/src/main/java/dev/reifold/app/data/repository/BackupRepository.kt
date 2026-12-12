package dev.reifold.app.data.repository

import dev.reifold.app.data.Transactor
import dev.reifold.app.data.backup.BackupCodec
import dev.reifold.app.data.backup.BackupData
import dev.reifold.app.data.local.dao.BackupDao
import java.time.Clock

/**
 * Reads the whole store into one backup and replaces the whole store from one.
 *
 * A restore is one transaction: every table is cleared and rewritten inside it, so
 * a failure halfway through leaves the device exactly as it was. It only runs on
 * data that already passed the codec's validation.
 */
class BackupRepository(
    private val backupDao: BackupDao,
    private val transactor: Transactor,
    private val clock: Clock = Clock.systemUTC(),
) {

    suspend fun snapshot(): BackupData = transactor.inTransaction {
        BackupData(
            exportedAt = clock.instant(),
            workspaces = backupDao.workspaces(),
            folders = backupDao.folders(),
            projects = backupDao.projects(),
            statuses = backupDao.statuses(),
            tasks = backupDao.tasks(),
            checklistItems = backupDao.checklistItems(),
            tags = backupDao.tags(),
            taskTags = backupDao.taskTags(),
            customFieldDefinitions = backupDao.customFieldDefinitions(),
            customFieldValues = backupDao.customFieldValues(),
            savedViews = backupDao.savedViews(),
            activity = backupDao.activity(),
            reminders = backupDao.reminders(),
        )
    }

    suspend fun replaceWith(data: BackupData) {
        // The screen only passes decoded data, but the store keeps the rule too:
        // a write that leaves a project without both kinds of column is refused
        // here rather than repaired on the next launch.
        BackupCodec.validate(data)?.let {
            throw IllegalArgumentException("A backup has to be valid before it is written")
        }
        transactor.inTransaction {
            // Children go first, so no foreign key is left pointing at a row that
            // has already been cleared.
            backupDao.clearActivity()
            backupDao.clearReminders()
            backupDao.clearChecklistItems()
            backupDao.clearTaskTags()
            backupDao.clearCustomFieldValues()
            backupDao.clearTags()
            backupDao.clearSavedViews()
            backupDao.clearTasks()
            backupDao.clearCustomFieldDefinitions()
            backupDao.clearStatuses()
            backupDao.clearProjects()
            backupDao.clearFolders()
            backupDao.clearWorkspaces()

            backupDao.insertWorkspaces(data.workspaces)
            backupDao.insertFolders(data.folders)
            backupDao.insertProjects(data.projects)
            backupDao.insertStatuses(data.statuses)
            backupDao.insertTasks(data.tasks)
            backupDao.insertChecklistItems(data.checklistItems)
            backupDao.insertTags(data.tags)
            backupDao.insertTaskTags(data.taskTags)
            backupDao.insertCustomFieldDefinitions(data.customFieldDefinitions)
            backupDao.insertCustomFieldValues(data.customFieldValues)
            backupDao.insertSavedViews(data.savedViews)
            backupDao.insertActivity(data.activity)
            backupDao.insertReminders(data.reminders)
        }
    }
}
