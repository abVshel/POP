package com.pop.notes

import com.pop.notes.data.model.NoteLineParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class NoteLineParserTest {

    @Test
    fun parsesNonEmptyLinesWithOriginalIndices() {
        val content = """
            Beli kopi biji

              Kirim laporan Q4
            Check revisi desain
        """.trimIndent()

        val parsed = NoteLineParser.parseNonEmptyLines(content)
        assertEquals(3, parsed.size)

        assertEquals(0, parsed[0].index)
        assertEquals("L01", parsed[0].displayNumber)
        assertEquals("Beli kopi biji", parsed[0].text)
        assertFalse(parsed[0].isChecklist)

        assertEquals(2, parsed[1].index)
        assertEquals("L03", parsed[1].displayNumber)
        assertEquals("Kirim laporan Q4", parsed[1].text)

        assertEquals(3, parsed[2].index)
        assertEquals("L04", parsed[2].displayNumber)
        assertEquals("Check revisi desain", parsed[2].text)
    }

    @Test
    fun blankContentReturnsEmptyList() {
        assertTrue(NoteLineParser.parseNonEmptyLines("   \n\n  ").isEmpty())
    }

    @Test
    fun extractSnippetAtValidAndInvalidIndices() {
        val content = "Baris satu\n\nBaris tiga"
        assertEquals("Baris tiga", NoteLineParser.extractSnippetAt(content, 2))
        assertNull(NoteLineParser.extractSnippetAt(content, 1))
        assertNull(NoteLineParser.extractSnippetAt(content, 99))
        assertNull(NoteLineParser.extractSnippetAt(content, null))
    }

    @Test
    fun truncatesVeryLongSnippetGracefully() {
        val longLine = "A".repeat(120)
        val snippet = NoteLineParser.snippetForLine(longLine)
        assertTrue(snippet.length <= 84)
        assertTrue(snippet.endsWith("…"))
    }

    @Test
    fun attachesSmartTimeSuggestionsToParsedLines() {
        val now = LocalDateTime.of(2026, 12, 22, 3, 20).atZone(ZoneId.of("Asia/Jakarta"))
        val content = """
            Beli kopi biji
            foto di dome jam 9 hari rabu.
        """.trimIndent()

        val parsed = NoteLineParser.parseNonEmptyLines(content, now)
        assertEquals(2, parsed.size)
        assertNull(parsed[0].timeSuggestion)
        assertNotNull(parsed[1].timeSuggestion)
        assertEquals("foto di dome", parsed[1].timeSuggestion!!.cleanedLabel)
        assertEquals("Rabu, 23 Des · 09:00", parsed[1].timeSuggestion!!.displayLabel)
    }

    @Test
    fun parsesChecklistPrefixesAndCombinesWithSmartTimeParser() {
        val now = LocalDateTime.of(2026, 12, 22, 3, 20).atZone(ZoneId.of("Asia/Jakarta"))
        val content = """
            [ ] Beli susu besok 08:00
            [x] Bayar listrik
            [X] Kirim invoice hari jumat jam 10
            Catatan biasa tanpa kotak
        """.trimIndent()

        val parsed = NoteLineParser.parseNonEmptyLines(content, now)
        assertEquals(4, parsed.size)

        // Line 0: unchecked + SmartTimeParser parses cleanText without "[ ] "
        assertTrue(parsed[0].isChecklist)
        assertFalse(parsed[0].isChecked)
        assertEquals("Beli susu besok 08:00", parsed[0].cleanText)
        assertNotNull(parsed[0].timeSuggestion)
        assertEquals("Beli susu", parsed[0].timeSuggestion!!.cleanedLabel)
        assertEquals("Besok · 08:00", parsed[0].timeSuggestion!!.displayLabel)
        assertEquals("Beli susu besok 08:00", NoteLineParser.snippetForLine(parsed[0].text))

        // Line 1: lowercase [x]
        assertTrue(parsed[1].isChecklist)
        assertTrue(parsed[1].isChecked)
        assertEquals("Bayar listrik", parsed[1].cleanText)
        assertNull(parsed[1].timeSuggestion)

        // Line 2: uppercase [X] + SmartTimeParser
        assertTrue(parsed[2].isChecklist)
        assertTrue(parsed[2].isChecked)
        assertEquals("Kirim invoice hari jumat jam 10", parsed[2].cleanText)
        assertNotNull(parsed[2].timeSuggestion)
        assertEquals("Kirim invoice", parsed[2].timeSuggestion!!.cleanedLabel)
        assertEquals("Jumat, 25 Des · 10:00", parsed[2].timeSuggestion!!.displayLabel)

        // Line 3: plain line
        assertFalse(parsed[3].isChecklist)
        assertFalse(parsed[3].isChecked)
        assertEquals("Catatan biasa tanpa kotak", parsed[3].cleanText)
    }

    @Test
    fun toggleChecklistLineUpdatesOnlyTargetLine() {
        val original = "Judul daftar\n[ ] Tugas pertama\n\n  [X] Tugas kedua\n[ ] Tugas ketiga"

        // Toggle line index 1: [ ] -> [x]
        val step1 = NoteLineParser.toggleChecklistLine(original, 1)
        assertEquals(
            "Judul daftar\n[x] Tugas pertama\n\n  [X] Tugas kedua\n[ ] Tugas ketiga",
            step1
        )

        // Toggle line index 3 (indented uppercase [X]): [X] -> [ ]
        val step2 = NoteLineParser.toggleChecklistLine(step1, 3)
        assertEquals(
            "Judul daftar\n[x] Tugas pertama\n\n  [ ] Tugas kedua\n[ ] Tugas ketiga",
            step2
        )

        // Toggling a non-checklist line (index 0) or blank line (index 2) leaves body untouched
        assertEquals(step2, NoteLineParser.toggleChecklistLine(step2, 0))
        assertEquals(step2, NoteLineParser.toggleChecklistLine(step2, 2))
    }

    @Test
    fun insertChecklistLineAppendsCleanlyAndCountsProgress() {
        assertEquals("[ ] ", NoteLineParser.insertChecklistLine(""))
        assertEquals("Halo\n[ ] ", NoteLineParser.insertChecklistLine("Halo"))
        assertEquals("Halo\n[ ] ", NoteLineParser.insertChecklistLine("Halo\n"))

        val progress = NoteLineParser.countChecklistProgress("[x] Satu\n[ ] Dua\n[X] Tiga\nBiasa")
        assertEquals(2 to 3, progress)
        assertNull(NoteLineParser.countChecklistProgress("Hanya teks biasa"))
    }

    @Test
    fun toggleChecklistAtCursorAddsOrRemovesPrefixOnCurrentLine() {
        // Plain line -> adds "[ ] "
        val added = NoteLineParser.toggleChecklistAtCursor("Beli kopi\nBayar listrik", cursorIndex = 4)
        assertEquals("[ ] Beli kopi\nBayar listrik", added.text)
        assertEquals(8, added.cursorIndex)

        // Existing checklist line -> removes "[ ] "
        val removed = NoteLineParser.toggleChecklistAtCursor(added.text, cursorIndex = 8)
        assertEquals("Beli kopi\nBayar listrik", removed.text)
        assertEquals(4, removed.cursorIndex)

        // Empty checklist line "[ ] " -> becomes clean empty line
        val clearedEmpty = NoteLineParser.toggleChecklistAtCursor("Judul\n[ ] ", cursorIndex = 10)
        assertEquals("Judul\n", clearedEmpty.text)
        assertEquals(6, clearedEmpty.cursorIndex)

        // Checked line "[x] Selesai" -> removes "[x] "
        val removedChecked = NoteLineParser.toggleChecklistAtCursor("[x] Selesai", cursorIndex = 6)
        assertEquals("Selesai", removedChecked.text)
        assertEquals(2, removedChecked.cursorIndex)
    }

    @Test
    fun smartEnterAutoContinuesNonEmptyChecklistAndExitsEmptyChecklist() {
        // Auto-continue: Enter after "[ ] beli susu" inserts "[ ] " on next line
        val oldText = "[ ] beli susu"
        val afterEnter = "[ ] beli susu\n"
        val continued = NoteLineParser.applySmartChecklistTextChange(
            oldText = oldText,
            oldCursor = oldText.length,
            newText = afterEnter,
            newCursor = afterEnter.length
        )
        assertNotNull(continued)
        assertEquals("[ ] beli susu\n[ ] ", continued!!.text)
        assertEquals(continued.text.length, continued.cursorIndex)

        // Auto-exit: Enter on empty "[ ] " removes prefix and exits checklist mode
        val emptyOld = "[ ] beli susu\n[ ] "
        val emptyAfterEnter = "[ ] beli susu\n[ ] \n"
        val exited = NoteLineParser.applySmartChecklistTextChange(
            oldText = emptyOld,
            oldCursor = emptyOld.length,
            newText = emptyAfterEnter,
            newCursor = emptyAfterEnter.length
        )
        assertNotNull(exited)
        assertEquals("[ ] beli susu\n", exited!!.text)
        assertEquals(exited.text.length, exited.cursorIndex)
    }

    @Test
    fun smartBackspaceRemovesEntireChecklistPrefixAtOnce() {
        // Backspace right after "[ ] " on a line with text
        val oldText = "Catatan\n[ ] beli susu"
        val oldCursor = 12 // right after "[ ] "
        val simulatedBackspace = oldText.removeRange(oldCursor - 1, oldCursor)
        val result = NoteLineParser.applySmartChecklistTextChange(
            oldText = oldText,
            oldCursor = oldCursor,
            newText = simulatedBackspace,
            newCursor = oldCursor - 1
        )
        assertNotNull(result)
        assertEquals("Catatan\nbeli susu", result!!.text)
        assertEquals(8, result.cursorIndex)

        // Backspace right after "[x] " on an empty checked line
        val checkedOld = "[x] "
        val checkedResult = NoteLineParser.applySmartChecklistTextChange(
            oldText = checkedOld,
            oldCursor = 4,
            newText = "[x]",
            newCursor = 3
        )
        assertNotNull(checkedResult)
        assertEquals("", checkedResult!!.text)
        assertEquals(0, checkedResult.cursorIndex)

        // Normal backspace in the middle of item text returns null (no special handling)
        val normal = NoteLineParser.applySmartChecklistTextChange(
            oldText = "[ ] beli",
            oldCursor = 8,
            newText = "[ ] bel",
            newCursor = 7
        )
        assertNull(normal)
    }
}
