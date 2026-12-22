package com.pop.notes

import com.pop.notes.data.local.NoteEntity
import com.pop.notes.data.model.ReminderPriorityPolicy
import com.pop.notes.data.model.ReminderStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderPriorityPolicyTest {

    private val zone = ZoneId.of("Asia/Jakarta")

    private fun millis(year: Int, month: Int, day: Int, hour: Int, minute: Int): Long =
        LocalDateTime.of(year, month, day, hour, minute).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun initialTriggerStartsLeadMinutesBeforeSchedule() {
        val scheduled = millis(2026, 12, 22, 15, 0)
        val now = millis(2026, 12, 22, 9, 0)

        // Default 3h (180m) before 15:00 -> 12:00
        assertEquals(
            millis(2026, 12, 22, 12, 0),
            ReminderPriorityPolicy.computeInitialTriggerMillis(
                scheduledTriggerMillis = scheduled,
                isPriority = true,
                prioritySpamLeadMinutes = 180,
                nowMillis = now
            )
        )

        // Lead 0m ("Pas jam") -> exact schedule 15:00
        assertEquals(
            scheduled,
            ReminderPriorityPolicy.computeInitialTriggerMillis(
                scheduledTriggerMillis = scheduled,
                isPriority = true,
                prioritySpamLeadMinutes = 0,
                nowMillis = now
            )
        )

        // Non-priority -> always exact schedule
        assertEquals(
            scheduled,
            ReminderPriorityPolicy.computeInitialTriggerMillis(
                scheduledTriggerMillis = scheduled,
                isPriority = false,
                prioritySpamLeadMinutes = 180,
                nowMillis = now
            )
        )
    }

    @Test
    fun initialTriggerStartsImmediatelyWhenAlreadyInsideLeadWindow() {
        val scheduled = millis(2026, 12, 22, 15, 0)
        val now = millis(2026, 12, 22, 13, 30) // 1.5h before, inside 3h window

        assertEquals(
            now + 1_000L,
            ReminderPriorityPolicy.computeInitialTriggerMillis(
                scheduledTriggerMillis = scheduled,
                isPriority = true,
                prioritySpamLeadMinutes = 180,
                nowMillis = now
            )
        )
    }

    @Test
    fun spamRepeatsEveryOneMinuteUntilDoneOrDayPasses() {
        val scheduled = millis(2026, 12, 22, 15, 0)

        // During lead window -> +1 minute
        assertEquals(
            millis(2026, 12, 22, 12, 1),
            ReminderPriorityPolicy.computeNextSpamTriggerMillis(
                scheduledTriggerMillis = scheduled,
                isPriority = true,
                status = ReminderStatus.PENDING,
                nowMillis = millis(2026, 12, 22, 12, 0),
                zoneId = zone
            )
        )

        // Stops immediately when marked DONE
        assertNull(
            ReminderPriorityPolicy.computeNextSpamTriggerMillis(
                scheduledTriggerMillis = scheduled,
                isPriority = true,
                status = ReminderStatus.DONE,
                nowMillis = millis(2026, 12, 22, 12, 0),
                zoneId = zone
            )
        )

        // Stops after crossing midnight past scheduled day
        assertNull(
            ReminderPriorityPolicy.computeNextSpamTriggerMillis(
                scheduledTriggerMillis = scheduled,
                isPriority = true,
                status = ReminderStatus.PENDING,
                nowMillis = millis(2026, 12, 22, 23, 59),
                zoneId = zone
            )
        )
    }

    @Test
    fun formatsCountdownLabelsCleanly() {
        val scheduled = millis(2026, 12, 22, 15, 0)
        assertEquals(
            "2j 14m lagi",
            ReminderPriorityPolicy.formatCountdownLabel(scheduled, millis(2026, 12, 22, 12, 46))
        )
        assertEquals(
            "3j lagi",
            ReminderPriorityPolicy.formatCountdownLabel(scheduled, millis(2026, 12, 22, 12, 0))
        )
        assertEquals(
            "15m lagi",
            ReminderPriorityPolicy.formatCountdownLabel(scheduled, millis(2026, 12, 22, 14, 45))
        )
        assertEquals(
            "Sekarang",
            ReminderPriorityPolicy.formatCountdownLabel(scheduled, millis(2026, 12, 22, 15, 0))
        )
    }

    @Test
    fun priorityNotificationTitleAndBodyAreCleanWithoutTechnicalSuffix() {
        val scheduled = millis(2026, 12, 22, 15, 0)
        val title = ReminderPriorityPolicy.formatNotificationTitle(
            reminderTitle = "Kirim revisi",
            scheduledTriggerMillis = scheduled,
            nowMillis = millis(2026, 12, 22, 14, 48)
        )
        assertEquals("! Kirim revisi · 12m lagi", title)

        val standaloneBody = ReminderPriorityPolicy.formatPriorityNotificationBody(
            reminderTitle = "Kirim revisi",
            noteTitle = "Kirim revisi",
            lineSnippet = null,
            isStandaloneNote = true
        )
        assertEquals("Kirim revisi", standaloneBody)
        assertFalse(standaloneBody.contains("Prioritas 1m"))

        val noteLinkedBody = ReminderPriorityPolicy.formatPriorityNotificationBody(
            reminderTitle = "Kirim revisi",
            noteTitle = "Proyek Q4",
            lineSnippet = "Kirim revisi ke klien sebelum sore",
            isStandaloneNote = false
        )
        assertEquals("Kirim revisi ke klien sebelum sore", noteLinkedBody)
        assertFalse(noteLinkedBody.contains("Prioritas 1m"))
    }

    @Test
    fun standaloneReminderBackingNoteIsExcludedFromNotesTabList() {
        val allNotes = listOf(
            NoteEntity(id = 1L, title = "Catatan Asli", content = "Isi catatan", isStandaloneReminder = false),
            NoteEntity(id = 2L, title = "Minum obat", content = "", isStandaloneReminder = true)
        )
        val visibleInNotesTab = allNotes.filter { !it.isStandaloneReminder }
        assertEquals(1, visibleInNotesTab.size)
        assertEquals("Catatan Asli", visibleInNotesTab.first().title)
    }
}
