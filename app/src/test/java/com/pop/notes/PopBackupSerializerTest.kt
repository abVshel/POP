package com.pop.notes

import com.pop.notes.data.backup.PopBackupSerializer
import com.pop.notes.data.local.NoteEntity
import com.pop.notes.data.local.ReminderEntity
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.data.model.RepeatRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class PopBackupSerializerTest {

    @Test
    fun `round trip serialize and deserialize preserves notes and reminders intact`() {
        val notes = listOf(
            NoteEntity(
                id = 10L,
                title = "Belanja Mingguan",
                content = "[ ] Beli susu besok 08:00\n[x] Kopi tubruk",
                isPinned = true,
                isArchived = false,
                createdAt = 1_700_000_000_000L,
                updatedAt = 1_700_000_050_000L
            ),
            NoteEntity(
                id = 20L,
                title = "Arsip Proyek",
                content = "Ringkasan rapat selesai.",
                isPinned = false,
                isArchived = true,
                createdAt = 1_700_000_100_000L,
                updatedAt = 1_700_000_200_000L
            )
        )
        val reminders = listOf(
            ReminderEntity(
                id = 101L,
                noteId = 10L,
                lineIndex = 0,
                lineSnippet = "Beli susu besok 08:00",
                title = "Beli susu",
                triggerAtMillis = 1_700_086_400_000L,
                repeatRule = RepeatRule.WEEKLY.name,
                status = ReminderStatus.PENDING.name,
                snoozedUntilMillis = null,
                createdAt = 1_700_000_010_000L,
                updatedAt = 1_700_000_010_000L
            ),
            ReminderEntity(
                id = 102L,
                noteId = 20L,
                lineIndex = null,
                lineSnippet = null,
                title = "Kirim ringkasan",
                triggerAtMillis = 1_700_090_000_000L,
                repeatRule = RepeatRule.NONE.name,
                status = ReminderStatus.SNOOZED.name,
                snoozedUntilMillis = 1_700_090_900_000L,
                createdAt = 1_700_000_120_000L,
                updatedAt = 1_700_000_150_000L
            )
        )

        val exportedAt = 1_700_100_000_000L
        val json = PopBackupSerializer.serialize(notes, reminders, exportedAtMillis = exportedAt)
        val decoded = PopBackupSerializer.deserialize(json)

        assertTrue(decoded.isSuccess)
        val payload = decoded.getOrThrow()
        assertEquals(PopBackupSerializer.SCHEMA_VERSION, payload.schemaVersion)
        assertEquals(exportedAt, payload.exportedAtMillis)
        assertEquals(notes, payload.notes)
        assertEquals(reminders, payload.reminders)
        assertNull(payload.reminders[1].lineIndex)
        assertEquals(1_700_090_900_000L, payload.reminders[1].snoozedUntilMillis)
    }

    @Test
    fun `deserialize rejects malformed json safely`() {
        val result = PopBackupSerializer.deserialize("{not valid json")
        assertTrue(result.isFailure)
    }

    @Test
    fun `deserialize rejects empty string safely`() {
        val result = PopBackupSerializer.deserialize("   ")
        assertTrue(result.isFailure)
    }

    @Test
    fun `deserialize rejects unsupported schema version safely`() {
        val json = """
            {
              "app": "com.pop.notes",
              "schemaVersion": 99,
              "exportedAt": 1700000000000,
              "notes": [],
              "reminders": []
            }
        """.trimIndent()
        val result = PopBackupSerializer.deserialize(json)
        assertTrue(result.isFailure)
        assertTrue(result.exceptionOrNull()?.message?.contains("99") == true)
    }

    @Test
    fun `deserialize rejects missing required arrays safely`() {
        val json = """
            {
              "schemaVersion": 1,
              "notes": []
            }
        """.trimIndent()
        val result = PopBackupSerializer.deserialize(json)
        assertTrue(result.isFailure)
    }

    @Test
    fun `formatNoteAsPlainText and filename helpers produce clean editorial output`() {
        val zone = ZoneId.of("Asia/Jakarta")
        val millis = ZonedDateTime.of(2026, 12, 22, 9, 30, 0, 0, zone).toInstant().toEpochMilli()

        assertEquals("pop-backup-2026-12-22.json", PopBackupSerializer.defaultBackupFileName(millis, zone))
        assertEquals("rencana-liburan.txt", PopBackupSerializer.defaultNoteFileName("Rencana Liburan!!"))
        assertEquals("catatan-pop.txt", PopBackupSerializer.defaultNoteFileName("   "))

        val txt = PopBackupSerializer.formatNoteAsPlainText(
            title = "Rencana",
            content = "[ ] Pesan tiket",
            reminders = listOf(
                ReminderEntity(
                    id = 1L,
                    noteId = 1L,
                    title = "Pesan tiket",
                    triggerAtMillis = millis,
                    repeatRule = RepeatRule.DAILY.name,
                    status = ReminderStatus.PENDING.name
                )
            ),
            zoneId = zone
        )
        assertTrue(txt.contains("Rencana"))
        assertTrue(txt.contains("[ ] Pesan tiket"))
        assertTrue(txt.contains("Pengingat:"))
        assertTrue(txt.contains("[·] Pesan tiket"))
        assertTrue(txt.contains("(Harian)"))
    }
}
