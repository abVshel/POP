package com.pop.notes.data.model

import java.time.ZonedDateTime

data class ParsedNoteLine(
    val index: Int,
    val displayNumber: String,
    val text: String,
    val cleanText: String = text,
    val isChecklist: Boolean = false,
    val isChecked: Boolean = false,
    val timeSuggestion: ParsedTimeSuggestion? = null
)

object NoteLineParser {
    private const val MAX_SNIPPET_LENGTH = 84

    // Matches optional bullet "- " or "* " followed by "[ ]" / "[x]" / "[X]" and item text.
    private val checklistParseRegex = Regex("""^(?:[-*]\s+)?\[([ xX])](?:\s+(.*)|\s*)$""")

    // Preserves leading indentation and optional bullet when toggling "[ ]" <-> "[x]" in raw body.
    private val checklistToggleRegex = Regex("""^(\s*(?:[-*]\s+)?)\[([ xX])](\s*.*)$""")

    /**
     * Splits note body into numbered non-empty lines suitable for attaching line-level reminders
     * and interactive checklists, enriching each line's [cleanText] with an optional
     * [ParsedTimeSuggestion] from [SmartTimeParser].
     * Index is 0-based matching the original line position in the raw content.
     */
    fun parseNonEmptyLines(
        content: String,
        now: ZonedDateTime = ZonedDateTime.now()
    ): List<ParsedNoteLine> {
        if (content.isBlank()) return emptyList()
        return content
            .lines()
            .mapIndexedNotNull { idx, raw ->
                val trimmed = raw.trim()
                if (trimmed.isEmpty()) {
                    null
                } else {
                    val checklistMatch = checklistParseRegex.matchEntire(trimmed)
                    val isChecklist = checklistMatch != null
                    val isChecked = checklistMatch?.groupValues?.get(1)
                        ?.equals("x", ignoreCase = true) == true
                    val extractedClean = if (checklistMatch != null) {
                        checklistMatch.groupValues[2].trim()
                    } else {
                        trimmed
                    }

                    ParsedNoteLine(
                        index = idx,
                        displayNumber = formatLineBadge(idx),
                        text = trimmed,
                        cleanText = extractedClean,
                        isChecklist = isChecklist,
                        isChecked = isChecked,
                        timeSuggestion = if (extractedClean.isNotEmpty()) {
                            SmartTimeParser.parse(extractedClean, now)
                        } else {
                            null
                        }
                    )
                }
            }
    }

    /**
     * Toggles `[ ]` <-> `[x]` at [lineIndex] (0-based) in [rawBody] without altering any other line.
     */
    fun toggleChecklistLine(rawBody: String, lineIndex: Int): String {
        if (rawBody.isEmpty() || lineIndex < 0) return rawBody
        val lines = rawBody.split('\n').toMutableList()
        if (lineIndex >= lines.size) return rawBody

        val target = lines[lineIndex]
        val hasCarriageReturn = target.endsWith('\r')
        val cleanLine = if (hasCarriageReturn) target.dropLast(1) else target

        val match = checklistToggleRegex.matchEntire(cleanLine) ?: return rawBody
        val prefix = match.groupValues[1]
        val currentMark = match.groupValues[2]
        val suffix = match.groupValues[3]
        val nextMark = if (currentMark.equals("x", ignoreCase = true)) " " else "x"

        val rebuilt = "$prefix[$nextMark]$suffix" + if (hasCarriageReturn) "\r" else ""
        lines[lineIndex] = rebuilt
        return lines.joinToString("\n")
    }

    /**
     * Appends a ready-to-type `[ ] ` checklist item line to [rawBody].
     */
    fun insertChecklistLine(rawBody: String): String {
        return when {
            rawBody.isBlank() -> "[ ] "
            rawBody.endsWith("\n") -> "${rawBody}[ ] "
            else -> "$rawBody\n[ ] "
        }
    }

    /**
     * Lightweight O(N) checklist counter (checkedCount to totalCount) without running time parsing,
     * safe for LazyColumn card previews. Returns null when the note has no checklist items.
     */
    fun countChecklistProgress(content: String): Pair<Int, Int>? {
        if (!content.contains('[')) return null
        var total = 0
        var checked = 0
        for (raw in content.lines()) {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) continue
            val match = checklistParseRegex.matchEntire(trimmed) ?: continue
            if (match.groupValues[2].isBlank()) continue
            total++
            if (match.groupValues[1].equals("x", ignoreCase = true)) {
                checked++
            }
        }
        return if (total > 0) checked to total else null
    }

    fun stripChecklistPrefix(rawLine: String): String {
        val trimmed = rawLine.trim()
        val match = checklistParseRegex.matchEntire(trimmed) ?: return trimmed
        return match.groupValues[2].trim().ifEmpty { trimmed }
    }

    fun formatLineBadge(lineIndex: Int): String {
        val oneBased = (lineIndex + 1).coerceAtLeast(1)
        return "L${oneBased.toString().padStart(2, '0')}"
    }

    fun snippetForLine(rawLine: String): String {
        val withoutChecklist = stripChecklistPrefix(rawLine)
        val cleaned = withoutChecklist.replace(Regex("\\s+"), " ")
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
