package com.pop.notes

import com.pop.notes.data.local.NoteEntity
import com.pop.notes.data.local.ReminderEntity
import com.pop.notes.data.local.ReminderWithNote
import com.pop.notes.ui.util.ReminderSearchMatcher
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class ReminderSearchMatcherTest {

    private val zone = ZoneId.of("Asia/Jakarta")

    // Wednesday, 23 Dec 2026 at 14:30 WIB
    private val triggerMillis =
        LocalDateTime.of(2026, 12, 23, 14, 30).atZone(zone).toInstant().toEpochMilli()

    private val sampleItem = ReminderWithNote(
        reminder = ReminderEntity(
            id = 7L,
            noteId = 3L,
            lineIndex = 1,
            lineSnippet = "foto di dome jam 14.30 hari rabu",
            title = "Foto di Dome",
            triggerAtMillis = triggerMillis
        ),
        note = NoteEntity(
            id = 3L,
            title = "Agenda Pekan Ini",
            content = "Beli baterai kamera\nfoto di dome jam 14.30 hari rabu"
        )
    )

    @Test
    fun matchesReminderTitleCaseInsensitively() {
        assertTrue(ReminderSearchMatcher.matches(sampleItem, "dome", zone))
        assertTrue(ReminderSearchMatcher.matches(sampleItem, "FOTO DI", zone))
    }

    @Test
    fun matchesLinkedNoteTitleAndBodyAndSnippet() {
        assertTrue(ReminderSearchMatcher.matches(sampleItem, "Agenda Pekan", zone))
        assertTrue(ReminderSearchMatcher.matches(sampleItem, "baterai kamera", zone))
        assertTrue(ReminderSearchMatcher.matches(sampleItem, "hari rabu", zone))
    }

    @Test
    fun matchesFormattedTimeAndWeekdayAndDate() {
        assertTrue(ReminderSearchMatcher.matches(sampleItem, "14:30", zone))
        assertTrue(ReminderSearchMatcher.matches(sampleItem, "23 Des", zone))
        assertTrue(ReminderSearchMatcher.matches(sampleItem, "Rabu", zone))
    }

    @Test
    fun returnsTrueOnBlankAndFalseOnUnmatchedQuery() {
        assertTrue(ReminderSearchMatcher.matches(sampleItem, "   ", zone))
        assertFalse(ReminderSearchMatcher.matches(sampleItem, "dokter gigi", zone))
    }
}
