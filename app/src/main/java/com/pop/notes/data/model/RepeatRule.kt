package com.pop.notes.data.model

import java.time.Instant
import java.time.ZoneId

enum class RepeatRule(
    val displayLabel: String,
    val shortBadge: String
) {
    NONE("Sekali", "SEKALI"),
    DAILY("Harian", "RPT:HARI"),
    WEEKLY("Mingguan", "RPT:MINGGU"),
    MONTHLY("Bulanan", "RPT:BULAN");

    fun computeNextTriggerMillis(
        currentTriggerMillis: Long,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (this == NONE) return null
        var candidate = Instant.ofEpochMilli(currentTriggerMillis).atZone(zoneId)
        val reference = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        // Always advance at least one cycle, and keep advancing until strictly in the future.
        var safety = 0
        do {
            candidate = when (this) {
                NONE -> return null
                DAILY -> candidate.plusDays(1)
                WEEKLY -> candidate.plusWeeks(1)
                MONTHLY -> candidate.plusMonths(1)
            }
            safety++
        } while (!candidate.isAfter(reference) && safety < 1200)
        return candidate.toInstant().toEpochMilli()
    }

    companion object {
        fun fromName(raw: String?): RepeatRule {
            if (raw.isNullOrBlank()) return NONE
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: NONE
        }
    }
}
