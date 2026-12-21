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
    private val dateShortFmt = DateTimeFormatter.ofPattern("dd MMM", localeId)
    private val dateFullFmt = DateTimeFormatter.ofPattern("EEE, dd MMM yyyy", localeId)
    private val mastheadFmt = DateTimeFormatter.ofPattern("dd MMM · EEE", localeId)

    fun formatTime(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).format(timeFmt)

    fun formatShortDate(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).format(dateShortFmt).uppercase(localeId)

    fun formatFullDate(date: LocalDate): String =
        date.format(dateFullFmt).uppercase(localeId)

    fun formatTime(time: LocalTime): String =
        time.format(timeFmt)

    fun formatMastheadDate(today: LocalDate = LocalDate.now()): String =
        today.format(mastheadFmt).uppercase(localeId)

    fun formatRelativeDateTime(
        millis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val dateTime = Instant.ofEpochMilli(millis).atZone(zoneId)
        val date = dateTime.toLocalDate()
        val today = LocalDate.now(zoneId)
        val dayPrefix = when (date) {
            today -> "HARI INI"
            today.plusDays(1) -> "BESOK"
            today.minusDays(1) -> "KEMARIN"
            else -> date.format(dateShortFmt).uppercase(localeId)
        }
        return "$dayPrefix · ${dateTime.format(timeFmt)}"
    }

    fun formatNoteTimestamp(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String {
        val dateTime = Instant.ofEpochMilli(millis).atZone(zoneId)
        val date = dateTime.toLocalDate()
        val today = LocalDate.now(zoneId)
        return when (date) {
            today -> "HARI INI ${dateTime.format(timeFmt)}"
            today.minusDays(1) -> "KEMARIN ${dateTime.format(timeFmt)}"
            else -> "${date.format(dateShortFmt).uppercase(localeId)} ${dateTime.format(timeFmt)}"
        }
    }
}
