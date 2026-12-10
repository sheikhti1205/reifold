package dev.reifold.app.reminder

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import dev.reifold.app.data.local.entity.ReminderEntity
import dev.reifold.app.data.reminder.ReminderScheduler

/**
 * Hands each reminder to the alarm clock, keyed by its notification id so a
 * replacement overwrites the old alarm instead of adding a second one.
 *
 * Exact alarms are used when the system allows them and an ordinary wake-up alarm
 * otherwise, so a reminder still arrives when exact timing is restricted. The
 * reminder row is what matters; the alarm is only an arrangement made from it and
 * is re-armed whenever the app starts.
 */
class AlarmReminderScheduler(private val context: Context) : ReminderScheduler {

    private val alarmManager: AlarmManager? =
        context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    override fun schedule(reminder: ReminderEntity) {
        val manager = alarmManager ?: return
        val pending = pendingIntent(reminder, PendingIntent.FLAG_UPDATE_CURRENT)
        val triggerAt = reminder.triggerAt.toEpochMilli()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !manager.canScheduleExactAlarms()) {
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        } else {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAt, pending)
        }
    }

    override fun cancel(notificationId: Int) {
        val manager = alarmManager ?: return
        val pending = PendingIntent.getBroadcast(
            context,
            notificationId,
            ReminderReceiver.intent(context, reminderId = "", taskId = ""),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        manager.cancel(pending)
    }

    private fun pendingIntent(reminder: ReminderEntity, flags: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context,
            reminder.notificationId ?: 0,
            ReminderReceiver.intent(context, reminder.id, reminder.taskId),
            flags or PendingIntent.FLAG_IMMUTABLE,
        )
}
