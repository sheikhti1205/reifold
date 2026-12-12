package dev.reifold.app.app

import android.content.Context
import android.util.Log
import dev.reifold.app.R
import dev.reifold.app.core.model.DefaultStatus
import dev.reifold.app.core.model.StatusCategory
import dev.reifold.app.data.StoreRepair
import dev.reifold.app.data.local.ReiFoldDatabase
import dev.reifold.app.data.local.RoomTransactor
import dev.reifold.app.data.repository.ActivityRecorder
import dev.reifold.app.data.repository.ActivityRepository
import dev.reifold.app.data.repository.BackupRepository
import dev.reifold.app.data.repository.ChecklistRepository
import dev.reifold.app.data.repository.CustomFieldRepository
import dev.reifold.app.data.repository.FolderRepository
import dev.reifold.app.data.repository.ProjectRepository
import dev.reifold.app.data.repository.ReminderRepository
import dev.reifold.app.data.repository.SavedViewRepository
import dev.reifold.app.data.repository.TagRepository
import dev.reifold.app.data.repository.TaskRepository
import dev.reifold.app.data.repository.WorkspaceRepository
import dev.reifold.app.reminder.AlarmReminderScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Owns the objects that live as long as the process: the database and the
 * repositories over it. Screens receive repositories through their ViewModels and
 * never touch a DAO.
 */
class AppContainer(context: Context) {

    private companion object {
        const val TAG = "ReiFold"
    }

    private val applicationContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val database = ReiFoldDatabase.build(applicationContext)
    private val transactor = RoomTransactor(database)
    private val activityRecorder = ActivityRecorder(
        activityDao = database.activityDao(),
        transactor = transactor,
    )

    private val storeRepair = StoreRepair(
        projectDao = database.projectDao(),
        taskDao = database.taskDao(),
        transactor = transactor,
    )

    val workspaceRepository = WorkspaceRepository(
        workspaceDao = database.workspaceDao(),
        personalWorkspaceName = applicationContext.getString(R.string.workspace_personal),
    )

    val projectRepository = ProjectRepository(
        projectDao = database.projectDao(),
        taskDao = database.taskDao(),
        activity = activityRecorder,
        defaultStatuses = defaultStatuses(),
        transactor = transactor,
    )

    val folderRepository = FolderRepository(
        folderDao = database.folderDao(),
        transactor = RoomTransactor(database),
    )

    val savedViewRepository = SavedViewRepository(
        savedViewDao = database.savedViewDao(),
        projectDao = database.projectDao(),
        transactor = RoomTransactor(database),
        defaultViewName = applicationContext.getString(R.string.project_tasks),
        workspaceViewName = applicationContext.getString(R.string.my_tasks_all),
    )

    val taskRepository = TaskRepository(
        taskDao = database.taskDao(),
        projectDao = database.projectDao(),
        activity = activityRecorder,
    )

    val activityRepository = ActivityRepository(database.activityDao())

    val reminderRepository = ReminderRepository(
        reminderDao = database.reminderDao(),
        scheduler = AlarmReminderScheduler(applicationContext),
        activity = activityRecorder,
    )

    val tagRepository = TagRepository(
        tagDao = database.tagDao(),
        taskDao = database.taskDao(),
        activity = activityRecorder,
    )

    val checklistRepository = ChecklistRepository(
        checklistDao = database.checklistDao(),
        taskDao = database.taskDao(),
        activity = activityRecorder,
    )

    val customFieldRepository = CustomFieldRepository(
        fieldDao = database.customFieldDao(),
        projectDao = database.projectDao(),
        taskDao = database.taskDao(),
        activity = activityRecorder,
    )

    val backupRepository = BackupRepository(
        backupDao = database.backupDao(),
        transactor = RoomTransactor(database),
    )

    /** Creates the personal workspace before any screen asks for its projects. */
    fun start() {
        // Each step gets its own launch and its own guard: a failing workspace
        // creation, alarm re-arm or repair must not take the process or the other
        // two down with it.
        scope.launch {
            housekeeping("workspace") { workspaceRepository.ensurePersonalWorkspace() }
        }
        scope.launch {
            housekeeping("reminders") { reminderRepository.reschedulePending() }
        }
        scope.launch {
            housekeeping("store repair") {
                storeRepair.repair(
                    openName = applicationContext.getString(R.string.status_todo),
                    doneName = applicationContext.getString(R.string.status_done),
                )
            }
        }
    }

    private suspend fun housekeeping(step: String, block: suspend () -> Unit) {
        try {
            block()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            // Nothing to show: the step runs again on the next launch. The log
            // line is the only trace, so a store that keeps failing the repair
            // is at least visible in a bug report.
            Log.w(TAG, "Startup step failed: $step", error)
        }
    }

    private fun defaultStatuses(): List<DefaultStatus> = listOf(
        DefaultStatus(applicationContext.getString(R.string.status_backlog), StatusCategory.NOT_STARTED),
        DefaultStatus(applicationContext.getString(R.string.status_todo), StatusCategory.NOT_STARTED),
        DefaultStatus(applicationContext.getString(R.string.status_in_progress), StatusCategory.ACTIVE),
        DefaultStatus(applicationContext.getString(R.string.status_blocked), StatusCategory.ACTIVE),
        DefaultStatus(applicationContext.getString(R.string.status_in_review), StatusCategory.ACTIVE),
        DefaultStatus(applicationContext.getString(R.string.status_done), StatusCategory.DONE),
    )
}
