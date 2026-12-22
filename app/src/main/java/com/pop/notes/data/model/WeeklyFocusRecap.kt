package com.pop.notes.data.model

import com.pop.notes.data.local.ReminderEntity
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZonedDateTime
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt

data class WeeklyFocusRecap(
    val totalCount: Int = 0,
    val completedCount: Int = 0,
    val priorityCount: Int = 0,
    val percentage: Int = 0,
    val filledBlocks: Int = 0,
    val asciiBar: String = "[░░░░░░░░] 0%"
) {
    companion object {
        const val TOTAL_BLOCKS: Int = 8
        private const val FILLED_CHAR: Char = '▓'
        private const val EMPTY_CHAR: Char = '░'

        fun buildAsciiBar(filledBlocks: Int, totalBlocks: Int = TOTAL_BLOCKS): String {
            val clamped = filledBlocks.coerceIn(0, totalBlocks)
            return buildString(totalBlocks + 2) {
                append('[')
                repeat(clamped) { append(FILLED_CHAR) }
                repeat(totalBlocks - clamped) { append(EMPTY_CHAR) }
                append(']')
            }
        }

        /**
         * Computes weekly completion stats for the current Monday..Sunday window around [now].
         */
        fun compute(
            reminders: List<ReminderEntity>,
            now: ZonedDateTime = ZonedDateTime.now()
        ): WeeklyFocusRecap {
            val zone = now.zone
            val weekStart = now.toLocalDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            val weekEnd = weekStart.plusDays(6)

            val inWeek = reminders.filter { reminder ->
                val triggerDate = Instant.ofEpochMilli(reminder.triggerAtMillis).atZone(zone).toLocalDate()
                val inTriggerWeek = !triggerDate.isBefore(weekStart) && !triggerDate.isAfter(weekEnd)
                if (inTriggerWeek) {
                    true
                } else if (ReminderStatus.fromName(reminder.status) == ReminderStatus.DONE) {
                    val doneDate = Instant.ofEpochMilli(reminder.updatedAt).atZone(zone).toLocalDate()
                    !doneDate.isBefore(weekStart) && !doneDate.isAfter(weekEnd)
                } else {
                    false
                }
            }

            val total = inWeek.size
            val completed = inWeek.count { ReminderStatus.fromName(it.status) == ReminderStatus.DONE }
            val priority = inWeek.count { it.isPriority }
            val percentage = if (total == 0) {
                0
            } else {
                ((completed * 100.0) / total).roundToInt().coerceIn(0, 100)
            }
            val filled = if (total == 0) {
                0
            } else {
                ((completed * TOTAL_BLOCKS.toDouble()) / total).roundToInt().coerceIn(0, TOTAL_BLOCKS)
            }
            val bar = "${buildAsciiBar(filled, TOTAL_BLOCKS)} $percentage%"

            return WeeklyFocusRecap(
                totalCount = total,
                completedCount = completed,
                priorityCount = priority,
                percentage = percentage,
                filledBlocks = filled,
                asciiBar = bar
            )
        }
    }
}
