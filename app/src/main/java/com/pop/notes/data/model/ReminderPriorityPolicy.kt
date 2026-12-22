package com.pop.notes.data.model

import java.time.Instant
import java.time.ZoneId

/**
 * Pure policy for High-Priority Reminders ("Prioritas Tinggi").
 * Begins alerting at `scheduledTriggerMillis - prioritySpamLeadMinutes` (default 180m / 3h before),
 * then repeats every 1 minute until marked DONE or after the scheduled calendar day rolls over.
 */
object ReminderPriorityPolicy {
    const val SPAM_INTERVAL_MILLIS: Long = 60L * 1000L
    const val DEFAULT_LEAD_MINUTES: Int = 180
    val LEAD_TIME_OPTIONS_MINUTES: List<Int> = listOf(0, 60, 120, 180)

    /**
     * Computes when the first alarm should fire for a reminder.
     * For non-priority reminders or leadMinutes == 0, fires at [scheduledTriggerMillis].
     * For priority reminders with leadMinutes > 0, fires at `scheduled - leadMinutes`
     * (clamped to `nowMillis + 1s` if already inside the lead window).
     */
    fun computeInitialTriggerMillis(
        scheduledTriggerMillis: Long,
        isPriority: Boolean,
        prioritySpamLeadMinutes: Int,
        nowMillis: Long
    ): Long {
        if (!isPriority || prioritySpamLeadMinutes <= 0) {
            return scheduledTriggerMillis
        }
        val leadTrigger = scheduledTriggerMillis - prioritySpamLeadMinutes.toLong() * 60_000L
        return if (leadTrigger > nowMillis) {
            leadTrigger
        } else if (scheduledTriggerMillis > nowMillis) {
            nowMillis + 1_000L
        } else {
            scheduledTriggerMillis
        }
    }

    /**
     * Computes the next 1-minute spam alarm timestamp.
     * Returns `null` when priority is disabled, reminder is no longer active (e.g. DONE),
     * or `nowMillis + 1 minute` crosses into a calendar day after [scheduledTriggerMillis].
     */
    fun computeNextSpamTriggerMillis(
        scheduledTriggerMillis: Long,
        isPriority: Boolean,
        status: ReminderStatus,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!isPriority || !status.isActive()) return null
        val scheduledDate = Instant.ofEpochMilli(scheduledTriggerMillis).atZone(zoneId).toLocalDate()
        val nextSpamMillis = nowMillis + SPAM_INTERVAL_MILLIS
        val nextSpamDate = Instant.ofEpochMilli(nextSpamMillis).atZone(zoneId).toLocalDate()
        return if (!nextSpamDate.isAfter(scheduledDate)) nextSpamMillis else null
    }

    /**
     * Formats remaining time until [scheduledTriggerMillis] for priority notification titles.
     * Examples: "2j 14m lagi", "45m lagi", "Sekarang".
     */
    fun formatCountdownLabel(
        scheduledTriggerMillis: Long,
        nowMillis: Long
    ): String {
        val diffMillis = scheduledTriggerMillis - nowMillis
        if (diffMillis <= 30_000L) return "Sekarang"
        val totalMinutes = ((diffMillis + 30_000L) / 60_000L).toInt().coerceAtLeast(1)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        return when {
            hours > 0 && minutes > 0 -> "${hours}j ${minutes}m lagi"
            hours > 0 -> "${hours}j lagi"
            else -> "${minutes}m lagi"
        }
    }

    fun formatLeadOptionLabel(leadMinutes: Int): String = when (leadMinutes) {
        0 -> "Pas jam"
        60 -> "1j"
        120 -> "2j"
        180 -> "3j"
        else -> "${leadMinutes}m"
    }

    /**
     * Formats the clean priority notification title: "! <title> · <countdown>".
     */
    fun formatNotificationTitle(
        reminderTitle: String,
        linePrefix: String = "",
        scheduledTriggerMillis: Long,
        nowMillis: Long
    ): String {
        val countdown = formatCountdownLabel(scheduledTriggerMillis, nowMillis)
        return "! $linePrefix$reminderTitle · $countdown"
    }

    /**
     * Formats clean priority notification content text without technical suffixes like "Prioritas 1m".
     */
    fun formatPriorityNotificationBody(
        reminderTitle: String,
        noteTitle: String?,
        lineSnippet: String?,
        isStandaloneNote: Boolean
    ): String {
        val cleanSnippet = lineSnippet?.trim()?.takeIf { it.isNotEmpty() }
        if (cleanSnippet != null) return cleanSnippet
        if (!isStandaloneNote) {
            val cleanNoteTitle = noteTitle?.trim()?.takeIf { it.isNotEmpty() }
            if (cleanNoteTitle != null) return cleanNoteTitle
        }
        return reminderTitle.trim().ifEmpty { "Pengingat" }
    }
}
