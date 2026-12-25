package com.pop.notes.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.getSystemService
import com.pop.notes.data.local.ReminderEntity
import com.pop.notes.data.model.ReminderPriorityPolicy
import com.pop.notes.data.model.ReminderStatus

class ReminderScheduler(private val context: Context?) {

    private val alarmManager: AlarmManager?
        get() = context?.getSystemService()

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(reminder: ReminderEntity) {
        val status = ReminderStatus.fromName(reminder.status)
        if (!status.isActive()) {
            cancel(reminder.id)
            return
        }
        val triggerAt = if (reminder.isPriority && status == ReminderStatus.PENDING) {
            ReminderPriorityPolicy.computeInitialTriggerMillis(
                scheduledTriggerMillis = reminder.triggerAtMillis,
                isPriority = true,
                prioritySpamLeadMinutes = reminder.prioritySpamLeadMinutes,
                nowMillis = System.currentTimeMillis()
            )
        } else {
            reminder.triggerAtMillis
        }
        scheduleAt(reminder.id, triggerAt)
    }

    /**
     * Schedules a 5-minute nagging follow-up using the same PendingIntent request code,
     * so marking the reminder DONE, snoozing, or deleting automatically cancels it.
     */
    fun scheduleNagFollowUp(reminderId: Long, nextTriggerAtMillis: Long) {
        scheduleAt(reminderId, nextTriggerAtMillis)
    }

    /**
     * Schedules a 1-minute priority spam follow-up using the same PendingIntent request code,
     * so marking DONE or deleting immediately cancels the next spam trigger.
     */
    fun schedulePrioritySpamFollowUp(reminderId: Long, nextTriggerAtMillis: Long) {
        scheduleAt(reminderId, nextTriggerAtMillis)
    }

    private fun scheduleAt(reminderId: Long, triggerAtMillis: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(reminderId)
        val triggerAt = triggerAtMillis.coerceAtLeast(System.currentTimeMillis() + 1_000L)

        try {
            if (canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAt,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAt,
                pendingIntent
            )
        }
    }

    fun cancel(reminderId: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(reminderId)
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    fun rescheduleAll(reminders: List<ReminderEntity>) {
        val now = System.currentTimeMillis()
        // Reschedule all active future reminders (or slightly overdue ones within 6 hours)
        val cutoff = now - 6L * 60L * 60L * 1000L
        reminders.forEach { reminder ->
            val status = ReminderStatus.fromName(reminder.status)
            if (status.isActive() && reminder.triggerAtMillis >= cutoff) {
                schedule(reminder)
            }
        }
    }

    private fun buildAlarmPendingIntent(reminderId: Long): PendingIntent {
        val ctx = requireNotNull(context) { "Context is required to schedule alarms" }
        val intent = Intent(ctx, ReminderAlarmReceiver::class.java).apply {
            action = ACTION_TRIGGER_REMINDER
            putExtra(EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            ctx,
            reminderId.toRequestCode(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.pop.notes.action.TRIGGER_REMINDER"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_NOTE_ID = "extra_note_id"
        const val EXTRA_LINE_INDEX = "extra_line_index"

        fun Long.toRequestCode(): Int = (this and 0x7FFFFFFFL).toInt()
    }
}
