package com.pop.notes.data.model

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.Month
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

data class ParsedTimeSuggestion(
    val rawMatch: String,
    val suggestedMillis: Long,
    val displayLabel: String,
    val cleanedLabel: String
)

/**
 * Pure offline natural-language Indonesian time parser for single note lines.
 * Supports clock times, periods of day, relative days, Indonesian weekdays (with optional
 * "hari " prefix or "depan" suffix), combined forms (e.g. "besok rabu jam 10"), and
 * relative durations ("+15m", "+2 jam", "15 menit lagi").
 */
object SmartTimeParser {

    private val timeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    // Relative duration: "+15m", "+30 mnt", "+1 jam", "+2j"
    private val plusDurationRegex = Regex(
        pattern = """(?i)(?:^|\s)(\+\s*(\d{1,3})\s*(menit|mnt|m|jam|j))(?=$|[\s.,!?;:)\]])"""
    )

    // Relative duration: "15 menit lagi", "1 jam lagi"
    private val lagiDurationRegex = Regex(
        pattern = """(?i)(?:^|\s)((\d{1,3})\s*(menit|mnt|jam)\s+lagi)(?=$|[\s.,!?;:)\]])"""
    )

    // Explicit clock with keyword: "jam 7", "pukul 14.00", "jam 8 malam", "pkl. 09:30 pagi"
    private val keywordClockRegex = Regex(
        pattern = """(?i)(?:^|\s)((?:pada\s+)?(?:jam|pukul|pkl\.?)\s*(\d{1,2})(?:[:.](\d{2}))?(?:\s+(pagi|siang|sore|petang|malam|mlm))?)(?=$|[\s.,!?;:)\]])"""
    )

    // Bare clock: "09:00", "18.30", "7:30 pagi", avoiding decimals/currencies/versions like 10.000 or v1.20
    private val bareClockRegex = Regex(
        pattern = """(?i)(?<![\d.,a-zA-Z])((\d{1,2})[:.](\d{2})(?:\s+(pagi|siang|sore|petang|malam|mlm))?)(?=$|[\s.,!?;:)\]])(?!\s*(?:kg|km|cm|mm|gb|mb|kb|%|jt|rb)\b)"""
    )

    // Relative day keywords: "hari ini", "besok", "lusa"
    private val relativeDayRegex = Regex(
        pattern = """(?i)(?:^|\s)((?:pada\s+)?(hari\s+ini|besok|lusa))(?=$|[\s.,!?;:)\]])"""
    )

    // Indonesian weekday with optional "hari " prefix and optional "(minggu )?depan" suffix
    private val weekdayRegex = Regex(
        pattern = """(?i)(?:^|\s)((?:pada\s+)?(?:hari\s+)?(senin|selasa|rabu|kamis|jum'?at|sabtu|minggu|ahad)(?:\s+(?:minggu\s+)?depan)?)(?=$|[\s.,!?;:)\]])"""
    )

    // Ambiguous phrases where "minggu" means "week" rather than Sunday
    private val ambiguousMingguPrefixRegex = Regex(
        pattern = """(?i)(?:\d+|akhir|tiap|setiap|per|satu|dua|tiga|empat|beberapa|selama|dalam)\s+$"""
    )
    private val ambiguousMingguSuffixRegex = Regex(
        pattern = """(?i)^\s*(?:lalu|kemarin|kemaren|ini)\b"""
    )

    private val trailingPunctuationRegex = Regex("""[\s.,;:!?\-–—]+$""")
    private val leadingPunctuationRegex = Regex("""^[\s.,;:!?\-–—]+""")
    private val multiSpaceRegex = Regex("""\s+""")

    fun parse(
        line: String,
        now: ZonedDateTime = ZonedDateTime.now()
    ): ParsedTimeSuggestion? {
        val trimmed = line.trim()
        if (trimmed.isEmpty()) return null

        // 1. Check relative duration first ("+15m", "+2 jam", "15 menit lagi", "1 jam lagi")
        parseRelativeDuration(trimmed, now)?.let { return it }

        val matchedSpans = mutableListOf<IntRange>()

        // 2. Parse clock time (prefer explicit "jam/pukul" over bare HH:MM/HH.MM)
        val clockMatch = parseClockTime(trimmed)
        if (clockMatch != null) {
            matchedSpans.add(clockMatch.span)
        }

        // 3. Parse relative day ("hari ini", "besok", "lusa")
        val relDayMatch = parseRelativeDay(trimmed)
        if (relDayMatch != null) {
            matchedSpans.add(relDayMatch.span)
        }

        // 4. Parse Indonesian weekday ("senin".."minggu", optional "hari " / "depan")
        val weekdayMatch = parseWeekday(trimmed, matchedSpans)
        if (weekdayMatch != null) {
            matchedSpans.add(weekdayMatch.span)
        }

        // Must match at least a clock time OR a date expression
        if (clockMatch == null && relDayMatch == null && weekdayMatch == null) {
            return null
        }

        val today = now.toLocalDate()
        val resolvedTime = clockMatch?.time ?: LocalTime.of(9, 0)
        val hasExplicitTime = clockMatch != null

        val targetDateTime: ZonedDateTime = resolveDateTime(
            now = now,
            today = today,
            time = resolvedTime,
            hasExplicitTime = hasExplicitTime,
            relDay = relDayMatch,
            weekday = weekdayMatch
        )

        val displayLabel = formatDisplayLabel(
            target = targetDateTime,
            today = today,
            preferWeekdayFormat = weekdayMatch != null
        )

        val cleaned = buildCleanedLabel(trimmed, matchedSpans)
        val rawMatch = matchedSpans
            .sortedBy { it.first }
            .joinToString(" ") { trimmed.substring(it.first, it.last + 1).trim() }

        return ParsedTimeSuggestion(
            rawMatch = rawMatch,
            suggestedMillis = targetDateTime.toInstant().toEpochMilli(),
            displayLabel = displayLabel,
            cleanedLabel = cleaned
        )
    }

    private data class ClockMatch(
        val time: LocalTime,
        val span: IntRange
    )

    private data class RelativeDayMatch(
        val offsetDays: Long,
        val span: IntRange
    )

    private data class WeekdayMatch(
        val dayOfWeek: DayOfWeek,
        val nextWeek: Boolean,
        val span: IntRange
    )

    private fun parseRelativeDuration(
        text: String,
        now: ZonedDateTime
    ): ParsedTimeSuggestion? {
        val plusMatch = plusDurationRegex.find(text)
        if (plusMatch != null) {
            val fullGroup = plusMatch.groups[1] ?: return null
            val amount = plusMatch.groupValues[2].toLongOrNull() ?: return null
            val unitRaw = plusMatch.groupValues[3].lowercase()
            if (amount <= 0L) return null
            return buildDurationSuggestion(
                text = text,
                span = fullGroup.range,
                rawMatch = fullGroup.value.trim(),
                amount = amount,
                isHours = unitRaw.startsWith("j"),
                now = now
            )
        }

        val lagiMatch = lagiDurationRegex.find(text)
        if (lagiMatch != null) {
            val fullGroup = lagiMatch.groups[1] ?: return null
            val amount = lagiMatch.groupValues[2].toLongOrNull() ?: return null
            val unitRaw = lagiMatch.groupValues[3].lowercase()
            if (amount <= 0L) return null
            return buildDurationSuggestion(
                text = text,
                span = fullGroup.range,
                rawMatch = fullGroup.value.trim(),
                amount = amount,
                isHours = unitRaw.startsWith("j"),
                now = now
            )
        }

        return null
    }

    private fun buildDurationSuggestion(
        text: String,
        span: IntRange,
        rawMatch: String,
        amount: Long,
        isHours: Boolean,
        now: ZonedDateTime
    ): ParsedTimeSuggestion {
        val target = if (isHours) {
            now.plusHours(amount).withNano(0)
        } else {
            now.plusMinutes(amount).withNano(0)
        }
        val formattedClock = target.format(timeFmt)
        val displayLabel = if (isHours) {
            "+$amount jam ($formattedClock)"
        } else {
            "+${amount}m ($formattedClock)"
        }
        val cleaned = buildCleanedLabel(text, listOf(span))
        return ParsedTimeSuggestion(
            rawMatch = rawMatch,
            suggestedMillis = target.toInstant().toEpochMilli(),
            displayLabel = displayLabel,
            cleanedLabel = cleaned
        )
    }

    private fun parseClockTime(text: String): ClockMatch? {
        for (match in keywordClockRegex.findAll(text)) {
            val group = match.groups[1] ?: continue
            val rawHour = match.groupValues[2].toIntOrNull() ?: continue
            val rawMinute = match.groupValues[3].takeIf { it.isNotEmpty() }?.toIntOrNull() ?: 0
            val period = match.groupValues[4].lowercase().ifEmpty { null }
            val converted = convertTo24Hour(rawHour, rawMinute, period) ?: continue
            return ClockMatch(time = converted, span = group.range)
        }

        for (match in bareClockRegex.findAll(text)) {
            val group = match.groups[1] ?: continue
            val rawHour = match.groupValues[2].toIntOrNull() ?: continue
            val rawMinute = match.groupValues[3].toIntOrNull() ?: continue
            val period = match.groupValues[4].lowercase().ifEmpty { null }
            val converted = convertTo24Hour(rawHour, rawMinute, period) ?: continue
            return ClockMatch(time = converted, span = group.range)
        }

        return null
    }

    private fun convertTo24Hour(hour: Int, minute: Int, period: String?): LocalTime? {
        if (minute !in 0..59) return null
        val adjustedHour = when (period) {
            null -> if (hour in 0..23) hour else return null
            "pagi" -> when (hour) {
                12 -> 0
                in 1..11 -> hour
                0 -> 0
                else -> return null
            }
            "siang" -> when (hour) {
                in 1..5 -> hour + 12
                in 11..15 -> hour
                else -> return null
            }
            "sore", "petang" -> when (hour) {
                in 1..11 -> hour + 12
                in 12..19 -> hour
                else -> return null
            }
            "malam", "mlm" -> when (hour) {
                12 -> 0
                in 1..11 -> hour + 12
                in 18..23 -> hour
                else -> return null
            }
            else -> if (hour in 0..23) hour else return null
        }
        return LocalTime.of(adjustedHour, minute)
    }

    private fun parseRelativeDay(text: String): RelativeDayMatch? {
        val match = relativeDayRegex.find(text) ?: return null
        val group = match.groups[1] ?: return null
        val keyword = match.groupValues[2].lowercase().replace(multiSpaceRegex, " ")
        val offset = when (keyword) {
            "hari ini" -> 0L
            "besok" -> 1L
            "lusa" -> 2L
            else -> return null
        }
        return RelativeDayMatch(offsetDays = offset, span = group.range)
    }

    private fun parseWeekday(
        text: String,
        existingSpans: List<IntRange>
    ): WeekdayMatch? {
        for (match in weekdayRegex.findAll(text)) {
            val group = match.groups[1] ?: continue
            val span = group.range
            if (existingSpans.any { it.overlaps(span) }) continue

            val rawPhrase = group.value.lowercase()
            val dayToken = match.groupValues[2].lowercase().replace("'", "")
            val hasDepan = rawPhrase.endsWith("depan")
            val hasHariPrefix = rawPhrase.contains("hari ")

            // Avoid false positives when "minggu" means "week" ("2 minggu", "minggu lalu", "akhir minggu")
            if (dayToken == "minggu" && !hasHariPrefix && !hasDepan) {
                val before = text.substring(0, span.first)
                val after = text.substring((span.last + 1).coerceAtMost(text.length))
                if (ambiguousMingguPrefixRegex.containsMatchIn(before) ||
                    ambiguousMingguSuffixRegex.containsMatchIn(after)
                ) {
                    continue
                }
            }

            val dow = when (dayToken) {
                "senin" -> DayOfWeek.MONDAY
                "selasa" -> DayOfWeek.TUESDAY
                "rabu" -> DayOfWeek.WEDNESDAY
                "kamis" -> DayOfWeek.THURSDAY
                "jumat" -> DayOfWeek.FRIDAY
                "sabtu" -> DayOfWeek.SATURDAY
                "minggu", "ahad" -> DayOfWeek.SUNDAY
                else -> continue
            }

            return WeekdayMatch(
                dayOfWeek = dow,
                nextWeek = hasDepan,
                span = span
            )
        }
        return null
    }

    private fun resolveDateTime(
        now: ZonedDateTime,
        today: LocalDate,
        time: LocalTime,
        hasExplicitTime: Boolean,
        relDay: RelativeDayMatch?,
        weekday: WeekdayMatch?
    ): ZonedDateTime {
        val zone = now.zone

        // Case A: Combination of relative day + weekday (e.g. "besok rabu jam 10")
        if (relDay != null && weekday != null) {
            val relDate = today.plusDays(relDay.offsetDays)
            if (relDate.dayOfWeek == weekday.dayOfWeek) {
                val candidate = relDate.atTime(time).atZone(zone)
                return if (!candidate.isAfter(now) && relDay.offsetDays == 0L) {
                    candidate.plusWeeks(1)
                } else {
                    candidate
                }
            }
            // If relative day doesn't match the named weekday, fall back to the named weekday
            return resolveWeekdayDateTime(now, today, time, weekday)
        }

        // Case B: Weekday only (e.g. "hari rabu jam 9", "minggu jam 7", "senin depan")
        if (weekday != null) {
            return resolveWeekdayDateTime(now, today, time, weekday)
        }

        // Case C: Relative day only (e.g. "besok 09:00", "lusa jam 14.00", "hari ini 18.30")
        if (relDay != null) {
            val candidate = today.plusDays(relDay.offsetDays).atTime(time).atZone(zone)
            return if (relDay.offsetDays == 0L && !candidate.isAfter(now)) {
                candidate.plusDays(1)
            } else {
                candidate
            }
        }

        // Case D: Clock time only (if already passed today, automatically move to tomorrow)
        val todayCandidate = today.atTime(time).atZone(zone)
        return if (hasExplicitTime && !todayCandidate.isAfter(now)) {
            todayCandidate.plusDays(1)
        } else {
            todayCandidate
        }
    }

    private fun resolveWeekdayDateTime(
        now: ZonedDateTime,
        today: LocalDate,
        time: LocalTime,
        weekday: WeekdayMatch
    ): ZonedDateTime {
        val zone = now.zone
        val daysAhead = (weekday.dayOfWeek.value - today.dayOfWeek.value + 7) % 7

        val targetDate = if (weekday.nextWeek) {
            when {
                daysAhead == 0 -> today.plusDays(7)
                today.dayOfWeek.value < weekday.dayOfWeek.value -> today.plusDays(daysAhead.toLong() + 7L)
                else -> today.plusDays(daysAhead.toLong())
            }
        } else {
            if (daysAhead == 0) {
                val todayCandidate = today.atTime(time).atZone(zone)
                if (todayCandidate.isAfter(now)) today else today.plusDays(7)
            } else {
                today.plusDays(daysAhead.toLong())
            }
        }

        return targetDate.atTime(time).atZone(zone)
    }

    private fun formatDisplayLabel(
        target: ZonedDateTime,
        today: LocalDate,
        preferWeekdayFormat: Boolean
    ): String {
        val date = target.toLocalDate()
        val clock = target.format(timeFmt)

        if (!preferWeekdayFormat) {
            if (date == today) return "Hari ini · $clock"
            if (date == today.plusDays(1)) return "Besok · $clock"
        }

        val dayName = indonesianDayName(date.dayOfWeek)
        val monthShort = indonesianMonthShort(date.month)
        return "$dayName, ${date.dayOfMonth} $monthShort · $clock"
    }

    private fun buildCleanedLabel(original: String, spans: List<IntRange>): String {
        if (spans.isEmpty()) return original.replace(trailingPunctuationRegex, "").trim()

        val sorted = spans.sortedBy { it.first }
        val sb = StringBuilder()
        var cursor = 0
        for (span in sorted) {
            val start = span.first.coerceAtLeast(cursor)
            if (start > cursor) {
                sb.append(original, cursor, start)
            }
            sb.append(' ')
            cursor = (span.last + 1).coerceAtLeast(cursor)
        }
        if (cursor < original.length) {
            sb.append(original, cursor, original.length)
        }

        var cleaned = sb.toString()
            .replace(multiSpaceRegex, " ")
            .replace(leadingPunctuationRegex, "")
            .replace(trailingPunctuationRegex, "")
            .trim()

        // Strip dangling trailing prepositions left behind after removing time/day expressions
        val danglingTailRegex = Regex("""(?i)\s+(?:pada|di\s+jam|jam|pukul|pkl\.?|hari)$""")
        cleaned = cleaned.replace(danglingTailRegex, "")
            .replace(trailingPunctuationRegex, "")
            .trim()

        return if (cleaned.isNotEmpty()) {
            cleaned
        } else {
            original.replace(trailingPunctuationRegex, "").trim().ifEmpty { original }
        }
    }

    private fun IntRange.overlaps(other: IntRange): Boolean =
        this.first <= other.last && other.first <= this.last

    private fun indonesianDayName(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Senin"
        DayOfWeek.TUESDAY -> "Selasa"
        DayOfWeek.WEDNESDAY -> "Rabu"
        DayOfWeek.THURSDAY -> "Kamis"
        DayOfWeek.FRIDAY -> "Jumat"
        DayOfWeek.SATURDAY -> "Sabtu"
        DayOfWeek.SUNDAY -> "Minggu"
    }

    private fun indonesianMonthShort(month: Month): String = when (month) {
        Month.JANUARY -> "Jan"
        Month.FEBRUARY -> "Feb"
        Month.MARCH -> "Mar"
        Month.APRIL -> "Apr"
        Month.MAY -> "Mei"
        Month.JUNE -> "Jun"
        Month.JULY -> "Jul"
        Month.AUGUST -> "Agu"
        Month.SEPTEMBER -> "Sep"
        Month.OCTOBER -> "Okt"
        Month.NOVEMBER -> "Nov"
        Month.DECEMBER -> "Des"
    }
}
