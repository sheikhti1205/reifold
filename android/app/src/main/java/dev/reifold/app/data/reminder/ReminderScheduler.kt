package dev.reifold.app.data.reminder

import dev.reifold.app.data.local.entity.ReminderEntity

/**
 * The one place that puts a reminder in the system's hands. The repository owns
 * what is stored; this only arranges for it to be delivered and, when a reminder
 * is replaced, takes the old arrangement back.
 */
interface ReminderScheduler {

    fun schedule(reminder: ReminderEntity)

    fun cancel(notificationId: Int)
}
