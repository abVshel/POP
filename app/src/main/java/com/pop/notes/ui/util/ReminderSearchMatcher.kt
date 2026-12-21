package com.pop.notes.ui.util

import com.pop.notes.data.local.ReminderWithNote
import java.time.Instant
import java.time.ZoneId
import java.util.Locale

object ReminderSearchMatcher {
    private val localeId = Locale.forLanguageTag("id-ID")

    /**
     * Matches a reminder against a search query by checking:
     * - Reminder label (title)
     * - Linked line snippet or note title / note content
     * - Formatted trigger date & time strings (e.g. "Hari ini", "Besok", "Rabu", "23 Des", "14:30")
     */
    fun matches(
        item: ReminderWithNote,
        rawQuery: String,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        val needle = rawQuery.trim().lowercase(localeId)
        if (needle.isEmpty()) return true

        val reminder = item.reminder
        val note = item.note

        if (reminder.title.lowercase(localeId).contains(needle)) return true
        if (reminder.lineSnippet?.lowercase(localeId)?.contains(needle) == true) return true
        if (note.title.lowercase(localeId).contains(needle)) return true
        if (note.content.lowercase(localeId).contains(needle)) return true

        val relativeLabel = PopDateFormatters.formatRelativeDateTime(reminder.triggerAtMillis, zoneId)
        if (relativeLabel.lowercase(localeId).contains(needle)) return true

        val triggerDate = Instant.ofEpochMilli(reminder.triggerAtMillis).atZone(zoneId).toLocalDate()
        val fullDateLabel = PopDateFormatters.formatFullDate(triggerDate)
        if (fullDateLabel.lowercase(localeId).contains(needle)) return true

        val weekdayLabel = PopDateFormatters.formatMastheadDate(triggerDate)
        if (weekdayLabel.lowercase(localeId).contains(needle)) return true

        return false
    }
}
