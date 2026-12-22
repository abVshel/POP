package com.pop.notes.data.model

import java.time.Instant
import java.time.ZoneId

/**
 * Pure policy for 5-minute nagging reminders ("Ingatkan ulang tiap 5 menit").
 * Re-fires every 5 minutes until the reminder is marked DONE or the calendar day rolls over.
 */
object ReminderNaggingPolicy {
    const val NAG_INTERVAL_MILLIS: Long = 5L * 60L * 1000L

    /**
     * Computes the next 5-minute alarm timestamp in epoch millis.
     *
     * Returns `null` when:
     * - [nagEvery5Min] is false
     * - [status] is not active (e.g. DONE)
     * - `nowMillis + 5 minutes` crosses midnight into a different calendar day than [scheduledTriggerMillis]
     */
    fun computeNextNagTriggerMillis(
        scheduledTriggerMillis: Long,
        nagEvery5Min: Boolean,
        status: ReminderStatus,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (!nagEvery5Min || !status.isActive()) return null
        val scheduledDate = Instant.ofEpochMilli(scheduledTriggerMillis).atZone(zoneId).toLocalDate()
        val nextNagMillis = nowMillis + NAG_INTERVAL_MILLIS
        val nextNagDate = Instant.ofEpochMilli(nextNagMillis).atZone(zoneId).toLocalDate()
        return if (nextNagDate == scheduledDate) nextNagMillis else null
    }
}
