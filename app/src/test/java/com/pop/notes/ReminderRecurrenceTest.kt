package com.pop.notes

import com.pop.notes.data.model.RepeatRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderRecurrenceTest {

    private val zone = ZoneId.of("Asia/Jakarta")

    private fun millisOf(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun noneRuleReturnsNull() {
        val current = millisOf(2026, 12, 22, 9, 0)
        val now = millisOf(2026, 12, 22, 9, 5)
        assertNull(RepeatRule.NONE.computeNextTriggerMillis(current, now, zone))
    }

    @Test
    fun dailyRuleAdvancesPastNow() {
        val current = millisOf(2026, 12, 20, 8, 30)
        val now = millisOf(2026, 12, 22, 10, 0)
        val next = RepeatRule.DAILY.computeNextTriggerMillis(current, now, zone)!!
        val nextDt = Instant.ofEpochMilli(next).atZone(zone).toLocalDateTime()
        assertEquals(2026, nextDt.year)
        assertEquals(12, nextDt.monthValue)
        assertEquals(23, nextDt.dayOfMonth)
        assertEquals(8, nextDt.hour)
        assertEquals(30, nextDt.minute)
    }

    @Test
    fun dailyRuleStillAdvancesWhenCompletedEarly() {
        val current = millisOf(2026, 12, 22, 18, 0)
        val now = millisOf(2026, 12, 22, 12, 0)
        val next = RepeatRule.DAILY.computeNextTriggerMillis(current, now, zone)!!
        val nextDt = Instant.ofEpochMilli(next).atZone(zone).toLocalDateTime()
        assertEquals(23, nextDt.dayOfMonth)
        assertEquals(18, nextDt.hour)
    }

    @Test
    fun weeklyRuleAdvancesBySevenDays() {
        val current = millisOf(2026, 12, 22, 9, 0)
        val now = millisOf(2026, 12, 22, 9, 1)
        val next = RepeatRule.WEEKLY.computeNextTriggerMillis(current, now, zone)!!
        val nextDt = Instant.ofEpochMilli(next).atZone(zone).toLocalDateTime()
        assertEquals(29, nextDt.dayOfMonth)
        assertEquals(12, nextDt.monthValue)
    }

    @Test
    fun monthlyRuleHandlesMonthEndSafely() {
        val current = millisOf(2026, 1, 31, 10, 0)
        val now = millisOf(2026, 1, 31, 11, 0)
        val next = RepeatRule.MONTHLY.computeNextTriggerMillis(current, now, zone)!!
        val nextDt = Instant.ofEpochMilli(next).atZone(zone).toLocalDateTime()
        assertEquals(2026, nextDt.year)
        assertEquals(2, nextDt.monthValue)
        assertEquals(28, nextDt.dayOfMonth)
        assertTrue(next > now)
    }
}
