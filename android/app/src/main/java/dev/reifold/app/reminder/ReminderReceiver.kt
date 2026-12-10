package dev.reifold.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.reifold.app.ReiFoldApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Delivers one reminder. The alarm carries the reminder and task ids, and the
 * receiver re-reads both before showing anything: work that has since been
 * completed, archived or deleted gets no notification, and the reminder is marked
 * delivered either way so it stops counting as pending.
 */
class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID).orEmpty()
        val taskId = intent.getStringExtra(EXTRA_TASK_ID).orEmpty()
        if (reminderId.isEmpty() || taskId.isEmpty()) return

        val application = context.applicationContext as? ReiFoldApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val container = application.container
                val reminder = container.reminderRepository.find(reminderId)
                val task = container.taskRepository.findTask(taskId)
                if (reminder != null && task != null &&
                    task.completedAt == null &&
                    task.archivedAt == null &&
                    task.deletedAt == null
                ) {
                    Notifications.show(
                        context = context,
                        notificationId = reminder.notificationId ?: 0,
                        taskTitle = task.title,
                    )
                }
                if (reminder != null) {
                    container.reminderRepository.delivered(reminder.id)
                }
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        private const val ACTION = "dev.reifold.app.action.REMIND"
        private const val EXTRA_REMINDER_ID = "reminderId"
        private const val EXTRA_TASK_ID = "taskId"

        fun intent(context: Context, reminderId: String, taskId: String): Intent =
            Intent(context, ReminderReceiver::class.java).apply {
                action = ACTION
                putExtra(EXTRA_REMINDER_ID, reminderId)
                putExtra(EXTRA_TASK_ID, taskId)
            }
    }
}
