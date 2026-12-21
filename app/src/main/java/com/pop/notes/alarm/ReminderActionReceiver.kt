package com.pop.notes.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationManagerCompat
import com.pop.notes.PopApplication
import com.pop.notes.alarm.ReminderScheduler.Companion.toRequestCode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) return

        val action = intent.action ?: return
        val pendingResult = goAsync()
        val app = context.applicationContext as PopApplication

        CoroutineScope(Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_DONE -> app.container.repository.completeReminder(reminderId)
                    ACTION_SNOOZE_15M -> app.container.repository.snoozeReminder(reminderId, 15)
                }
                NotificationManagerCompat.from(context).cancel(reminderId.toRequestCode())
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_DONE = "com.pop.notes.action.NOTIFICATION_DONE"
        const val ACTION_SNOOZE_15M = "com.pop.notes.action.NOTIFICATION_SNOOZE_15M"
    }
}
