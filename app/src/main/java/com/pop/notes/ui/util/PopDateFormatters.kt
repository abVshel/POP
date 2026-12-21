package com.pop.notes.ui.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object PopDateFormatters {
    private val localeId = Locale.forLanguageTag("id-ID")
    private val timeFmt = DateTimeFormatter.ofPattern("HH:mm", localeId)
    private val dateShortFmt = DateTimeFormatter.ofPattern("d MMM", localeId)
    private val dateFullFmt = DateTimeFormatter.ofPattern("EEE, d MMM yyyy", localeId)
    private val mastheadFmt = DateTimeFormatter.ofPattern("EEEE, d MMM", localeId)

    private fun String.capitalizeFirst(): String =
        replaceFirstChar { if (it.isLowerCase()) it.titlecase(localeId) else it.toString() }

    fun formatTime(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).format(timeFmt)

    fun formatShortDate(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).format(dateShortFmt)

    fun formatFullDate(date: LocalDate): String =
        date.format(dateFullFmt).capitalizeFirst()

    fun formatTime(time: LocalTime): String =
        time.format(timeFmt)

    fun formatMastheadDate(today: LocalDate = LocalDate.now()): String =
        today.format(mastheadFmt).capitalizeFirst()

    fun formatSavedStatus(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        "Tersimpan ${formatTime(millis, zoneId)}"

    fun formatRelativeDateTime(
        millis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val dateTime = Instant.ofEpochMilli(millis).atZone(zoneId)
        val date = dateTime.toLocalDate()
        val today = LocalDate.now(zoneId)
        val dayPrefix = when (date) {
            today -> "Hari ini"
            today.plusDays(1) -> "Besok"
            today.minusDays(1) -> "Kemarin"
            else -> date.format(dateShortFmt)
        }
        return "$dayPrefix · ${dateTime.format(timeFmt)}"
    }

    fun formatNoteTimestamp(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val dateTime = Instant.ofEpochMilli(millis).atZone(zoneId)
        val date = dateTime.toLocalDate()
        val today = LocalDate.now(zoneId)
        return when (date) {
            today -> "Hari ini, ${dateTime.format(timeFmt)}"
            today.minusDays(1) -> "Kemarin, ${dateTime.format(timeFmt)}"
            else -> "${date.format(dateShortFmt)}, ${dateTime.format(timeFmt)}"
        }
    }
}
