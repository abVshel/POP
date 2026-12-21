package com.pop.notes.data.model

data class ParsedNoteLine(
    val index: Int,
    val displayNumber: String,
    val text: String
)

object NoteLineParser {
    private const val MAX_SNIPPET_LENGTH = 84

    /**
     * Splits note body into numbered non-empty lines suitable for attaching line-level reminders.
     * Index is 0-based matching the original line position in the raw content.
     */
    fun parseNonEmptyLines(content: String): List<ParsedNoteLine> {
        if (content.isBlank()) return emptyList()
        return content
            .lines()
            .mapIndexedNotNull { idx, raw ->
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) {
                    null
                } else {
                    ParsedNoteLine(
                        index = idx,
                        displayNumber = formatLineBadge(idx),
                        text = trimmed
                    )
                }
            }
    }

    fun formatLineBadge(lineIndex: Int): String {
        val oneBased = (lineIndex + 1).coerceAtLeast(1)
        return "L${oneBased.toString().padStart(2, '0')}"
    }

    fun snippetForLine(rawLine: String): String {
        val cleaned = rawLine.trim().replace(Regex("\\s+"), " ")
        return if (cleaned.length <= MAX_SNIPPET_LENGTH) {
            cleaned
        } else {
            cleaned.take(MAX_SNIPPET_LENGTH - 1).trimEnd() + "…"
        }
    }

    fun extractSnippetAt(content: String, lineIndex: Int?): String? {
        if (lineIndex == null || lineIndex < 0) return null
        val lines = content.lines()
        if (lineIndex >= lines.size) return null
        val line = lines[lineIndex].trim()
        return if (line.isEmpty()) null else snippetForLine(line)
    }
}
