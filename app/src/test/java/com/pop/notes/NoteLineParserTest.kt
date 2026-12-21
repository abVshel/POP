package com.pop.notes

import com.pop.notes.data.model.NoteLineParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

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
}
