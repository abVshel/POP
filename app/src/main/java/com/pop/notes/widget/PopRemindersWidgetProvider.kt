package com.pop.notes.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import com.pop.notes.MainActivity
import com.pop.notes.R
import com.pop.notes.alarm.ReminderScheduler
import com.pop.notes.data.local.PopDatabase
import com.pop.notes.data.local.ReminderEntity
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.ui.util.PopDateFormatters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class PopRemindersWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        if (appWidgetIds.isEmpty()) return
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val dao = PopDatabase.getInstance(appContext).popDao()
                val upcoming = dao.getUpcomingActiveReminders(limit = MAX_WIDGET_ROWS)
                val standaloneNoteIds = upcoming
                    .mapNotNull { dao.getNoteById(it.noteId) }
                    .filter { it.isStandaloneReminder }
                    .map { it.id }
                    .toSet()
                val views = buildRemoteViews(appContext, upcoming, standaloneNoteIds)
                appWidgetIds.forEach { widgetId ->
                    appWidgetManager.updateAppWidget(widgetId, views)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    private fun buildRemoteViews(
        context: Context,
        reminders: List<ReminderEntity>,
        standaloneNoteIds: Set<Long>
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_pop_reminders)
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)

        // Header date/status subtitle
        val subtitle = "· ${PopDateFormatters.formatShortDate(now, zone)}"
        views.setTextViewText(R.id.widget_subtitle, subtitle)

        // Header tap -> open Reminders tab
        views.setOnClickPendingIntent(
            R.id.widget_header_area,
            createOpenRemindersPendingIntent(context, requestCode = 40_001)
        )

        // '+' button -> open Reminders tab + New Reminder dialog
        views.setOnClickPendingIntent(
            R.id.widget_btn_add,
            createNewReminderPendingIntent(context, requestCode = 40_002)
        )

        // Empty state tap -> open New Reminder dialog directly
        views.setOnClickPendingIntent(
            R.id.widget_empty_container,
            createNewReminderPendingIntent(context, requestCode = 40_003)
        )

        if (reminders.isEmpty()) {
            views.setViewVisibility(R.id.widget_list_container, View.GONE)
            views.setViewVisibility(R.id.widget_empty_container, View.VISIBLE)
        } else {
            views.setViewVisibility(R.id.widget_list_container, View.VISIBLE)
            views.setViewVisibility(R.id.widget_empty_container, View.GONE)

            val rowSpecs = listOf(
                RowViewIds(R.id.widget_row_1, R.id.widget_row_1_glyph, R.id.widget_row_1_title, R.id.widget_row_1_time),
                RowViewIds(R.id.widget_row_2, R.id.widget_row_2_glyph, R.id.widget_row_2_title, R.id.widget_row_2_time),
                RowViewIds(R.id.widget_row_3, R.id.widget_row_3_glyph, R.id.widget_row_3_title, R.id.widget_row_3_time)
            )

            val colorPrimary = ContextCompat.getColor(context, R.color.pop_widget_text_primary)
            val colorSecondary = ContextCompat.getColor(context, R.color.pop_widget_text_secondary)
            val colorMuted = ContextCompat.getColor(context, R.color.pop_widget_text_muted)
            val colorOverdue = ContextCompat.getColor(context, R.color.pop_widget_status_overdue)
            val colorSnoozed = ContextCompat.getColor(context, R.color.pop_widget_status_snoozed)
            val colorDanger = ContextCompat.getColor(context, R.color.pop_widget_danger)

            rowSpecs.forEachIndexed { idx, spec ->
                val item = reminders.getOrNull(idx)
                if (item == null) {
                    views.setViewVisibility(spec.containerId, View.GONE)
                } else {
                    views.setViewVisibility(spec.containerId, View.VISIBLE)
                    val isOverdue = item.triggerAtMillis < now
                    val isSnoozed = ReminderStatus.fromName(item.status) == ReminderStatus.SNOOZED

                    val glyph = when {
                        item.isPriority -> "!"
                        idx == 0 || isOverdue || item.lineIndex != null -> "◈"
                        else -> "·"
                    }
                    val glyphColor = when {
                        item.isPriority -> colorDanger
                        isOverdue -> colorOverdue
                        isSnoozed -> colorSnoozed
                        idx == 0 -> colorPrimary
                        else -> colorMuted
                    }
                    val timeColor = when {
                        item.isPriority -> colorDanger
                        isOverdue -> colorOverdue
                        isSnoozed -> colorSnoozed
                        else -> colorSecondary
                    }

                    views.setTextViewText(spec.glyphId, glyph)
                    views.setTextColor(spec.glyphId, glyphColor)
                    views.setTextViewText(spec.titleId, item.title.ifBlank { "Pengingat" })
                    views.setTextViewText(spec.timeId, formatCompactTime(item.triggerAtMillis, today, zone))
                    views.setTextColor(spec.timeId, timeColor)

                    views.setOnClickPendingIntent(
                        spec.containerId,
                        createOpenNoteOrRemindersPendingIntent(
                            context = context,
                            reminder = item,
                            isStandalone = item.noteId in standaloneNoteIds,
                            requestCode = 40_100 + idx
                        )
                    )
                }
            }
        }

        return views
    }

    private fun formatCompactTime(
        triggerAtMillis: Long,
        today: LocalDate,
        zone: ZoneId
    ): String {
        val dateTime = Instant.ofEpochMilli(triggerAtMillis).atZone(zone)
        val date = dateTime.toLocalDate()
        val clock = PopDateFormatters.formatTime(triggerAtMillis, zone)
        return when (date) {
            today -> clock
            today.plusDays(1) -> "Besok $clock"
            today.minusDays(1) -> "Kemarin $clock"
            else -> "${PopDateFormatters.formatShortDate(triggerAtMillis, zone)} $clock"
        }
    }

    private fun createOpenRemindersPendingIntent(
        context: Context,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_REMINDERS)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNewReminderPendingIntent(
        context: Context,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_TAB, TAB_REMINDERS)
            putExtra(EXTRA_OPEN_NEW_REMINDER, true)
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createOpenNoteOrRemindersPendingIntent(
        context: Context,
        reminder: ReminderEntity,
        isStandalone: Boolean,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!isStandalone && reminder.noteId > 0L) {
                putExtra(ReminderScheduler.EXTRA_NOTE_ID, reminder.noteId)
                if (reminder.lineIndex != null) {
                    putExtra(ReminderScheduler.EXTRA_LINE_INDEX, reminder.lineIndex)
                }
            } else {
                putExtra(EXTRA_OPEN_TAB, TAB_REMINDERS)
            }
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private data class RowViewIds(
        val containerId: Int,
        val glyphId: Int,
        val titleId: Int,
        val timeId: Int
    )

    companion object {
        private const val MAX_WIDGET_ROWS = 3

        const val EXTRA_OPEN_TAB = "extra_widget_open_tab"
        const val EXTRA_OPEN_NEW_REMINDER = "extra_widget_open_new_reminder"
        const val TAB_REMINDERS = "REMINDERS"

        fun requestRefresh(context: Context) {
            val appContext = context.applicationContext
            val manager = AppWidgetManager.getInstance(appContext)
            val component = ComponentName(appContext, PopRemindersWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isEmpty()) return

            val intent = Intent(appContext, PopRemindersWidgetProvider::class.java).apply {
                action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
            }
            appContext.sendBroadcast(intent)
        }
    }
}
