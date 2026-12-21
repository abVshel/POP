package com.pop.notes

import com.pop.notes.data.model.SmartTimeParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class SmartTimeParserTest {

    private val zone = ZoneId.of("Asia/Jakarta")

    // Fixed reference: Tuesday, 22 Dec 2026 at 03:20 WIB
    private val fixedNow: ZonedDateTime =
        LocalDateTime.of(2026, 12, 22, 3, 20).atZone(zone)

    private fun toLocal(millis: Long): LocalDateTime =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()

    @Test
    fun parsesColonAndDotClockFormats() {
        val colon = SmartTimeParser.parse("Standup tim 09:00", fixedNow)
        assertNotNull(colon)
        assertEquals("Standup tim", colon!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 22, 9, 0), toLocal(colon.suggestedMillis))
        assertEquals("Hari ini · 09:00", colon.displayLabel)

        val dot = SmartTimeParser.parse("Kirim laporan 18.30.", fixedNow)
        assertNotNull(dot)
        assertEquals("Kirim laporan", dot!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 22, 18, 30), toLocal(dot.suggestedMillis))
        assertEquals("Hari ini · 18:30", dot.displayLabel)
    }

    @Test
    fun parsesIndonesianPeriodOfDayConversion() {
        val malam = SmartTimeParser.parse("Telfon ibu jam 8 malam", fixedNow)
        assertNotNull(malam)
        assertEquals("Telfon ibu", malam!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 22, 20, 0), toLocal(malam.suggestedMillis))

        val pukul = SmartTimeParser.parse("Rapat klien pukul 14.00", fixedNow)
        assertNotNull(pukul)
        assertEquals("Rapat klien", pukul!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 22, 14, 0), toLocal(pukul.suggestedMillis))
    }

    @Test
    fun parsesRelativeDaysWithClock() {
        val besok = SmartTimeParser.parse("Review desain besok 09:00", fixedNow)
        assertNotNull(besok)
        assertEquals("Review desain", besok!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 23, 9, 0), toLocal(besok.suggestedMillis))
        assertEquals("Besok · 09:00", besok.displayLabel)

        val lusa = SmartTimeParser.parse("Bayar internet lusa jam 14.00", fixedNow)
        assertNotNull(lusa)
        assertEquals("Bayar internet", lusa!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 24, 14, 0), toLocal(lusa.suggestedMillis))
        assertEquals("Kamis, 24 Des · 14:00", lusa.displayLabel)
    }

    @Test
    fun parsesRealSentenceWithHariRabu() {
        val result = SmartTimeParser.parse("foto di dome jam 9 hari rabu.", fixedNow)
        assertNotNull(result)
        assertEquals("foto di dome", result!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 23, 9, 0), toLocal(result.suggestedMillis))
        assertEquals("Rabu, 23 Des · 09:00", result.displayLabel)
    }

    @Test
    fun parsesRealSentenceWithMingguJam7() {
        val result = SmartTimeParser.parse("jalan pagi minggu jam 7.", fixedNow)
        assertNotNull(result)
        assertEquals("jalan pagi", result!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 27, 7, 0), toLocal(result.suggestedMillis))
        assertEquals("Minggu, 27 Des · 07:00", result.displayLabel)
    }

    @Test
    fun parsesCombinedBesokRabuJam10AndCleansBothTokens() {
        val result = SmartTimeParser.parse("demonstrasi besok rabu jam 10.", fixedNow)
        assertNotNull(result)
        assertEquals("demonstrasi", result!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 23, 10, 0), toLocal(result.suggestedMillis))
        assertEquals("Rabu, 23 Des · 10:00", result.displayLabel)
    }

    @Test
    fun shiftsSameWeekdayToNextWeekIfTimeAlreadyPassedAndHandlesDepan() {
        // Now is Tuesday 22 Dec at 10:30; "selasa jam 9" should roll to Tuesday 29 Dec 09:00
        val lateTuesday = LocalDateTime.of(2026, 12, 22, 10, 30).atZone(zone)
        val sameDayPast = SmartTimeParser.parse("cek server selasa jam 9", lateTuesday)
        assertNotNull(sameDayPast)
        assertEquals("cek server", sameDayPast!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 29, 9, 0), toLocal(sameDayPast.suggestedMillis))

        // On Tuesday 22 Dec, "rabu depan jam 10" shifts to next week's Wednesday 30 Dec 10:00
        val nextWeek = SmartTimeParser.parse("presentasi rabu depan jam 10", fixedNow)
        assertNotNull(nextWeek)
        assertEquals("presentasi", nextWeek!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 30, 10, 0), toLocal(nextWeek.suggestedMillis))
    }

    @Test
    fun parsesRelativeDurations() {
        val mins = SmartTimeParser.parse("Matikan kompor 15 menit lagi.", fixedNow)
        assertNotNull(mins)
        assertEquals("Matikan kompor", mins!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 22, 3, 35), toLocal(mins.suggestedMillis))
        assertEquals("+15m (03:35)", mins.displayLabel)

        val hours = SmartTimeParser.parse("Cek oven +2 jam", fixedNow)
        assertNotNull(hours)
        assertEquals("Cek oven", hours!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 22, 5, 20), toLocal(hours.suggestedMillis))
        assertEquals("+2 jam (05:20)", hours.displayLabel)

        val plusMins = SmartTimeParser.parse("Istirahat +30m", fixedNow)
        assertNotNull(plusMins)
        assertEquals("Istirahat", plusMins!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 22, 3, 50), toLocal(plusMins.suggestedMillis))
    }

    @Test
    fun rollsOverPassedClockTimeTodayToTomorrow() {
        val afternoonNow = LocalDateTime.of(2026, 12, 22, 15, 0).atZone(zone)
        val result = SmartTimeParser.parse("Sarapan bareng 08:30", afternoonNow)
        assertNotNull(result)
        assertEquals("Sarapan bareng", result!!.cleanedLabel)
        assertEquals(LocalDateTime.of(2026, 12, 23, 8, 30), toLocal(result.suggestedMillis))
        assertEquals("Besok · 08:30", result.displayLabel)
    }

    @Test
    fun returnsNullForPlainLinesWithoutTimeExpressions() {
        assertNull(SmartTimeParser.parse("Beli kopi biji dan susu oat", fixedNow))
        assertNull(SmartTimeParser.parse("Harga paket Rp 50.000", fixedNow))
        assertNull(SmartTimeParser.parse("Rilis versi v1.2.0 ke ArtDock", fixedNow))
        assertNull(SmartTimeParser.parse("Liburan selama 2 minggu ke Bali", fixedNow))
        assertNull(SmartTimeParser.parse("Laporan minggu lalu sudah selesai", fixedNow))
        assertNull(SmartTimeParser.parse("Lari santai 5.30 km", fixedNow))
    }
}
