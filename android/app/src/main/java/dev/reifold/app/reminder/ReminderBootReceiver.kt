package dev.reifold.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dev.reifold.app.ReiFoldApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Puts the pending reminders back after a restart or an update, because alarms do
 * not survive either. The rows are the truth, so nothing is lost if this never
 * runs; the reminder simply waits for the next start.
 */
class ReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val application = context.applicationContext as? ReiFoldApplication ?: return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                application.container.reminderRepository.reschedulePending()
            } finally {
                pending.finish()
            }
        }
    }
}
