package com.pop.notes

import com.pop.notes.data.local.ReminderEntity
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.data.model.WeeklyFocusRecap
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class WeeklyFocusRecapTest {

    private val zone = ZoneId.of("Asia/Jakarta")
    // Tuesday, 22 Dec 2026 -> week window is Mon 21 Dec .. Sun 27 Dec 2026
    private val now = LocalDateTime.of(2026, 12, 22, 10, 0).atZone(zone)

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    private fun reminder(
        id: Long,
        triggerMillis: Long,
        status: ReminderStatus,
        isPriority: Boolean = false
    ) = ReminderEntity(
        id = id,
        noteId = 1L,
        title = "Tugas $id",
        triggerAtMillis = triggerMillis,
        status = status.name,
        isPriority = isPriority,
        createdAt = triggerMillis,
        updatedAt = triggerMillis
    )

    @Test
    fun zeroRemindersProducesEmptyBarAndZeroPercent() {
        val recap = WeeklyFocusRecap.compute(emptyList(), now)
        assertEquals(0, recap.totalCount)
        assertEquals(0, recap.completedCount)
        assertEquals(0, recap.priorityCount)
        assertEquals(0, recap.percentage)
        assertEquals(0, recap.filledBlocks)
        assertEquals("[░░░░░░░░] 0%", recap.asciiBar)
    }

    @Test
    fun partialCompletionComputesExactEightBlockBarAndPriorityCount() {
        val list = listOf(
            reminder(1, millis(2026, 12, 21, 9), ReminderStatus.DONE, isPriority = true),
            reminder(2, millis(2026, 12, 21, 14), ReminderStatus.DONE),
            reminder(3, millis(2026, 12, 22, 8), ReminderStatus.DONE),
            reminder(4, millis(2026, 12, 22, 12), ReminderStatus.DONE),
            reminder(5, millis(2026, 12, 23, 9), ReminderStatus.DONE, isPriority = true),
            reminder(6, millis(2026, 12, 24, 9), ReminderStatus.DONE),
            reminder(7, millis(2026, 12, 25, 9), ReminderStatus.PENDING),
            reminder(8, millis(2026, 12, 27, 18), ReminderStatus.PENDING, isPriority = true),
            // Outside Mon..Sun window (previous Sunday & next Monday) -> ignored
            reminder(9, millis(2026, 12, 20, 23), ReminderStatus.DONE),
            reminder(10, millis(2026, 12, 28, 8), ReminderStatus.PENDING)
        )

        val recap = WeeklyFocusRecap.compute(list, now)
        assertEquals(8, recap.totalCount)
        assertEquals(6, recap.completedCount)
        assertEquals(3, recap.priorityCount)
        assertEquals(75, recap.percentage)
        assertEquals(6, recap.filledBlocks)
        assertEquals("[▓▓▓▓▓▓░░] 75%", recap.asciiBar)
    }

    @Test
    fun fullCompletionProducesFullEightBlockBar() {
        val list = listOf(
            reminder(1, millis(2026, 12, 21, 9), ReminderStatus.DONE),
            reminder(2, millis(2026, 12, 22, 15), ReminderStatus.DONE, isPriority = true)
        )

        val recap = WeeklyFocusRecap.compute(list, now)
        assertEquals(2, recap.totalCount)
        assertEquals(2, recap.completedCount)
        assertEquals(1, recap.priorityCount)
        assertEquals(100, recap.percentage)
        assertEquals(8, recap.filledBlocks)
        assertEquals("[▓▓▓▓▓▓▓▓] 100%", recap.asciiBar)
    }

    @Test
    fun roundsAsciiBlocksCleanlyForNonEvenFractions() {
        // 1/3 -> 33%, 8 * (1/3) = 2.66 -> rounds to 3 blocks
        val list = listOf(
            reminder(1, millis(2026, 12, 22, 9), ReminderStatus.DONE),
            reminder(2, millis(2026, 12, 22, 11), ReminderStatus.PENDING),
            reminder(3, millis(2026, 12, 22, 15), ReminderStatus.PENDING)
        )

        val recap = WeeklyFocusRecap.compute(list, now)
        assertEquals(33, recap.percentage)
        assertEquals(3, recap.filledBlocks)
        assertEquals("[▓▓▓░░░░░] 33%", recap.asciiBar)
    }
}
