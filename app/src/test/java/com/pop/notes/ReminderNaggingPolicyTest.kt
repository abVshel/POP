package com.pop.notes

import com.pop.notes.data.model.ReminderNaggingPolicy
import com.pop.notes.data.model.ReminderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderNaggingPolicyTest {

    private val zone = ZoneId.of("Asia/Jakarta")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun schedulesNextFiveMinutesOnSameCalendarDay() {
        val scheduled = millis(2026, 12, 22, 9, 0)
        val firedAt = millis(2026, 12, 22, 9, 0)

        val next = ReminderNaggingPolicy.computeNextNagTriggerMillis(
            scheduledTriggerMillis = scheduled,
            nagEvery5Min = true,
            status = ReminderStatus.PENDING,
            nowMillis = firedAt,
            zoneId = zone
        )

        assertEquals(millis(2026, 12, 22, 9, 5), next)
    }

    @Test
    fun stillSchedulesAt2354Because2359IsSameDay() {
        val scheduled = millis(2026, 12, 22, 20, 0)
        val firedAt = millis(2026, 12, 22, 23, 54)

        val next = ReminderNaggingPolicy.computeNextNagTriggerMillis(
            scheduledTriggerMillis = scheduled,
            nagEvery5Min = true,
            status = ReminderStatus.PENDING,
            nowMillis = firedAt,
            zoneId = zone
        )

        assertEquals(millis(2026, 12, 22, 23, 59), next)
    }

    @Test
    fun stopsWhenNextNagCrossesMidnightIntoNextDay() {
        val scheduled = millis(2026, 12, 22, 20, 0)
        val firedAt = millis(2026, 12, 22, 23, 56)

        val next = ReminderNaggingPolicy.computeNextNagTriggerMillis(
            scheduledTriggerMillis = scheduled,
            nagEvery5Min = true,
            status = ReminderStatus.PENDING,
            nowMillis = firedAt,
            zoneId = zone
        )

        assertNull(next)
    }

    @Test
    fun stopsWhenReminderIsDoneOrNaggingDisabled() {
        val scheduled = millis(2026, 12, 22, 10, 0)
        val firedAt = millis(2026, 12, 22, 10, 0)

        assertNull(
            ReminderNaggingPolicy.computeNextNagTriggerMillis(
                scheduledTriggerMillis = scheduled,
                nagEvery5Min = true,
                status = ReminderStatus.DONE,
                nowMillis = firedAt,
                zoneId = zone
            )
        )
        assertNull(
            ReminderNaggingPolicy.computeNextNagTriggerMillis(
                scheduledTriggerMillis = scheduled,
                nagEvery5Min = false,
                status = ReminderStatus.PENDING,
                nowMillis = firedAt,
                zoneId = zone
            )
        )
    }
}
