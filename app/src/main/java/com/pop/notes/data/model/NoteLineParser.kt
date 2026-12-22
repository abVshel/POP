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

data class ChecklistEditResult(
    val text: String,
    val cursorIndex: Int
)

object NoteLineParser {
    private const val MAX_SNIPPET_LENGTH = 84

    // Matches optional bullet "- " or "* " followed by "[ ]" / "[x]" / "[X]" and item text.
    private val checklistParseRegex = Regex("""^(?:[-*]\s+)?\[([ xX])](?:\s+(.*)|\s*)$""")

    // Preserves leading indentation and optional bullet when toggling "[ ]" <-> "[x]" in raw body.
    private val checklistToggleRegex = Regex("""^(\s*(?:[-*]\s+)?)\[([ xX])](\s*.*)$""")

    // Captures leading indentation (group 1) and item text after "[ ] " / "[x] " / "[ ]" (group 2).
    private val checklistPrefixEditRegex = Regex("""^(\s*)(?:[-*]\s+)?\[[ xX]] ?(.*)$""")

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
     * Toggles checklist mode on the line containing [cursorIndex]:
     * - Plain line -> adds `[ ] ` prefix (preserving indentation).
     * - Existing checklist line (`[ ]`, `[ ] text`, `[x] text`) -> removes prefix cleanly.
     */
    fun toggleChecklistAtCursor(rawBody: String, cursorIndex: Int): ChecklistEditResult {
        val clampedCursor = cursorIndex.coerceIn(0, rawBody.length)
        val lineStart = findLineStart(rawBody, clampedCursor)
        val lineEnd = findLineEnd(rawBody, clampedCursor)
        val line = rawBody.substring(lineStart, lineEnd)

        val match = checklistPrefixEditRegex.matchEntire(line)
        return if (match != null) {
            val indent = match.groupValues[1]
            val rest = match.groupValues[2]
            val removedLen = line.length - indent.length - rest.length
            val rebuiltLine = indent + rest
            val updatedText = rawBody.substring(0, lineStart) + rebuiltLine + rawBody.substring(lineEnd)
            val relativeCursor = (clampedCursor - lineStart - removedLen).coerceAtLeast(indent.length)
            ChecklistEditResult(
                text = updatedText,
                cursorIndex = (lineStart + relativeCursor).coerceIn(0, updatedText.length)
            )
        } else {
            val indent = line.takeWhile { it == ' ' || it == '\t' }
            val body = line.drop(indent.length)
            val prefix = "[ ] "
            val rebuiltLine = indent + prefix + body
            val updatedText = rawBody.substring(0, lineStart) + rebuiltLine + rawBody.substring(lineEnd)
            val indentEnd = lineStart + indent.length
            val nextCursor = if (clampedCursor <= indentEnd) {
                indentEnd + prefix.length
            } else {
                clampedCursor + prefix.length
            }
            ChecklistEditResult(
                text = updatedText,
                cursorIndex = nextCursor.coerceIn(0, updatedText.length)
            )
        }
    }

    /**
     * Handles smart Enter (auto-continue / auto-exit) and smart Backspace (remove full checklist prefix)
     * during single-character edits in the note editor.
     * Returns null when the edit should be accepted verbatim without checklist transformation.
     */
    fun applySmartChecklistTextChange(
        oldText: String,
        oldCursor: Int,
        newText: String,
        newCursor: Int
    ): ChecklistEditResult? {
        if (oldCursor !in 0..oldText.length || newCursor !in 0..newText.length) return null

        // Case 1: Single newline inserted (Enter key)
        if (newText.length == oldText.length + 1 && newCursor > 0 && newText[newCursor - 1] == '\n') {
            val insertPos = newCursor - 1
            if (oldText == newText.removeRange(insertPos, insertPos + 1)) {
                val lineStart = findLineStart(oldText, insertPos)
                val lineEnd = findLineEnd(oldText, insertPos)
                val currentLine = oldText.substring(lineStart, lineEnd)
                val match = checklistPrefixEditRegex.matchEntire(currentLine) ?: return null

                val indent = match.groupValues[1]
                val itemText = match.groupValues[2]
                val prefixEnd = lineStart + (currentLine.length - itemText.length)

                // Empty checklist line ("[ ] " or "[ ]") -> auto-exit checklist mode
                if (itemText.isBlank()) {
                    val updatedText = oldText.substring(0, lineStart) + indent + oldText.substring(lineEnd)
                    return ChecklistEditResult(
                        text = updatedText,
                        cursorIndex = (lineStart + indent.length).coerceIn(0, updatedText.length)
                    )
                }

                // Non-empty checklist line -> auto-continue with "[ ] " on next line
                if (insertPos >= prefixEnd) {
                    val continuation = "$indent[ ] "
                    val updatedText = newText.substring(0, newCursor) + continuation + newText.substring(newCursor)
                    return ChecklistEditResult(
                        text = updatedText,
                        cursorIndex = (newCursor + continuation.length).coerceIn(0, updatedText.length)
                    )
                }
            }
        }

        // Case 2: Single character deleted backwards (Backspace right after "[ ] " or "[x] " or "[ ]")
        if (newText.length == oldText.length - 1 && oldCursor == newCursor + 1) {
            if (newText == oldText.removeRange(newCursor, oldCursor)) {
                val lineStart = findLineStart(oldText, oldCursor)
                val lineEnd = findLineEnd(oldText, oldCursor)
                val oldLine = oldText.substring(lineStart, lineEnd)
                val match = checklistPrefixEditRegex.matchEntire(oldLine) ?: return null

                val indent = match.groupValues[1]
                val itemText = match.groupValues[2]
                val prefixEnd = lineStart + (oldLine.length - itemText.length)

                if (oldCursor == prefixEnd) {
                    val updatedText = oldText.substring(0, lineStart) + indent + itemText + oldText.substring(lineEnd)
                    return ChecklistEditResult(
                        text = updatedText,
                        cursorIndex = (lineStart + indent.length).coerceIn(0, updatedText.length)
                    )
                }
            }
        }

        return null
    }

    private fun findLineStart(text: String, cursor: Int): Int {
        if (cursor <= 0) return 0
        val prevNewline = text.lastIndexOf('\n', cursor - 1)
        return if (prevNewline < 0) 0 else prevNewline + 1
    }

    private fun findLineEnd(text: String, cursor: Int): Int {
        val nextNewline = text.indexOf('\n', cursor)
        return if (nextNewline < 0) text.length else nextNewline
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
