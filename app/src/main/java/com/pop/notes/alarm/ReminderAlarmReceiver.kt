package com.pop.notes.alarm

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pop.notes.MainActivity
import com.pop.notes.PopApplication
import com.pop.notes.R
import com.pop.notes.alarm.ReminderScheduler.Companion.toRequestCode
import com.pop.notes.data.model.NoteLineParser
import com.pop.notes.data.model.ReminderNaggingPolicy
import com.pop.notes.data.model.ReminderPriorityPolicy
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.data.model.RepeatRule
import com.pop.notes.widget.PopRemindersWidgetProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) return

        val pendingResult = goAsync()
        val app = context.applicationContext as PopApplication
        PopNotificationChannels.ensureCreated(context)

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val record = app.container.database.popDao().getReminderWithNoteById(reminderId)
                    ?: return@launch
                val reminder = record.reminder
                val status = ReminderStatus.fromName(reminder.status)
                if (!status.isActive()) return@launch

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!granted) return@launch
                }

                val now = System.currentTimeMillis()
                val repeatRule = RepeatRule.fromName(reminder.repeatRule)
                val linePrefix = reminder.lineIndex?.let { "[${NoteLineParser.formatLineBadge(it)}] " }.orEmpty()
                val isStandaloneNote = record.note.isStandaloneReminder
                val title = if (reminder.isPriority) {
                    ReminderPriorityPolicy.formatNotificationTitle(
                        reminderTitle = reminder.title,
                        linePrefix = linePrefix,
                        scheduledTriggerMillis = reminder.triggerAtMillis,
                        nowMillis = now
                    )
                } else {
                    "$linePrefix${reminder.title}"
                }
                val noteTitle = record.note.title.ifBlank { "Catatan tanpa judul" }
                val contentText = if (reminder.isPriority) {
                    ReminderPriorityPolicy.formatPriorityNotificationBody(
                        reminderTitle = reminder.title,
                        noteTitle = record.note.title,
                        lineSnippet = reminder.lineSnippet,
                        isStandaloneNote = isStandaloneNote
                    )
                } else {
                    buildString {
                        append(if (isStandaloneNote) reminder.title else noteTitle)
                        if (repeatRule != RepeatRule.NONE) {
                            append("  ·  ")
                            append(repeatRule.displayLabel)
                        }
                        if (reminder.nagEvery5Min) {
                            append("  ·  Tiap 5m")
                        }
                    }
                }

                val openIntent = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                    if (isStandaloneNote) {
                        putExtra(PopRemindersWidgetProvider.EXTRA_OPEN_TAB, PopRemindersWidgetProvider.TAB_REMINDERS)
                    } else {
                        putExtra(ReminderScheduler.EXTRA_NOTE_ID, reminder.noteId)
                        if (reminder.lineIndex != null) {
                            putExtra(ReminderScheduler.EXTRA_LINE_INDEX, reminder.lineIndex)
                        }
                    }
                }
                val contentPendingIntent = PendingIntent.getActivity(
                    context,
                    reminderId.toRequestCode() + 10_000,
                    openIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val doneIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                    action = ReminderActionReceiver.ACTION_DONE
                    putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                }
                val donePendingIntent = PendingIntent.getBroadcast(
                    context,
                    reminderId.toRequestCode() + 20_000,
                    doneIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val snoozeIntent = Intent(context, ReminderActionReceiver::class.java).apply {
                    action = ReminderActionReceiver.ACTION_SNOOZE_15M
                    putExtra(ReminderScheduler.EXTRA_REMINDER_ID, reminderId)
                }
                val snoozePendingIntent = PendingIntent.getBroadcast(
                    context,
                    reminderId.toRequestCode() + 30_000,
                    snoozeIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                val notification = NotificationCompat.Builder(
                    context,
                    PopNotificationChannels.REMINDERS_CHANNEL_ID
                )
                    .setSmallIcon(R.drawable.ic_pop_bell)
                    .setContentTitle(title)
                    .setContentText(contentText)
                    .setStyle(
                        NotificationCompat.BigTextStyle()
                            .bigText(
                                buildString {
                                    append(contentText)
                                    val snippet = reminder.lineSnippet
                                    if (!snippet.isNullOrBlank() && snippet != reminder.title) {
                                        append("\n")
                                        append("“")
                                        append(snippet)
                                        append("”")
                                    }
                                }
                            )
                    )
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setOnlyAlertOnce(!reminder.isPriority)
                    .setAutoCancel(true)
                    .setContentIntent(contentPendingIntent)
                    .addAction(
                        R.drawable.ic_pop_check,
                        context.getString(R.string.action_done),
                        donePendingIntent
                    )
                    .addAction(
                        R.drawable.ic_pop_snooze,
                        context.getString(R.string.action_snooze_15m),
                        snoozePendingIntent
                    )
                    .build()

                NotificationManagerCompat.from(context).notify(
                    reminderId.toRequestCode(),
                    notification
                )

                // Handle 1-minute priority spam follow-up (takes precedence over 5-minute nag)
                if (reminder.isPriority) {
                    val nextSpamMillis = ReminderPriorityPolicy.computeNextSpamTriggerMillis(
                        scheduledTriggerMillis = reminder.triggerAtMillis,
                        isPriority = true,
                        status = status,
                        nowMillis = now
                    )
                    if (nextSpamMillis != null) {
                        app.container.scheduler.schedulePrioritySpamFollowUp(reminder.id, nextSpamMillis)
                    } else {
                        app.container.scheduler.cancel(reminder.id)
                        if (repeatRule != RepeatRule.NONE) {
                            app.container.repository.advanceRepeatingReminderAfterDayRollover(reminder.id, now)
                        }
                    }
                } else if (reminder.nagEvery5Min) {
                    val nextNagMillis = ReminderNaggingPolicy.computeNextNagTriggerMillis(
                        scheduledTriggerMillis = reminder.triggerAtMillis,
                        nagEvery5Min = true,
                        status = status,
                        nowMillis = now
                    )
                    if (nextNagMillis != null) {
                        app.container.scheduler.scheduleNagFollowUp(reminder.id, nextNagMillis)
                    } else {
                        app.container.scheduler.cancel(reminder.id)
                        if (repeatRule != RepeatRule.NONE) {
                            app.container.repository.advanceRepeatingReminderAfterDayRollover(reminder.id, now)
                        }
                    }
                }

                PopRemindersWidgetProvider.requestRefresh(context)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
