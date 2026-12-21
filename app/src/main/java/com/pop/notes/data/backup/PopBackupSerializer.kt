package com.pop.notes.data.backup

import com.pop.notes.data.local.NoteEntity
import com.pop.notes.data.local.ReminderEntity
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.data.model.RepeatRule
import com.pop.notes.ui.util.PopDateFormatters
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class PopBackupPayload(
    val schemaVersion: Int,
    val exportedAtMillis: Long,
    val notes: List<NoteEntity>,
    val reminders: List<ReminderEntity>
)

data class PopBackupRestoreResult(
    val restoredNotes: Int,
    val restoredReminders: Int,
    val skippedNotes: Int,
    val skippedReminders: Int
)

object PopBackupSerializer {

    const val SCHEMA_VERSION: Int = 1

    private const val KEY_APP = "app"
    private const val KEY_SCHEMA_VERSION = "schemaVersion"
    private const val KEY_EXPORTED_AT = "exportedAt"
    private const val KEY_NOTES = "notes"
    private const val KEY_REMINDERS = "reminders"

    private val backupFileDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun defaultBackupFileName(
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val datePart = Instant.ofEpochMilli(nowMillis)
            .atZone(zoneId)
            .toLocalDate()
            .format(backupFileDateFormatter)
        return "pop-backup-$datePart.json"
    }

    fun defaultNoteFileName(title: String): String {
        val slug = title.trim()
            .lowercase()
            .replace(Regex("[^a-z0-9\\s-]"), "")
            .replace(Regex("\\s+"), "-")
            .trim('-')
            .take(40)
        return if (slug.isNotEmpty()) "$slug.txt" else "catatan-pop.txt"
    }

    fun serialize(
        notes: List<NoteEntity>,
        reminders: List<ReminderEntity>,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val root = JSONObject()
        root.put(KEY_APP, "com.pop.notes")
        root.put(KEY_SCHEMA_VERSION, SCHEMA_VERSION)
        root.put(KEY_EXPORTED_AT, exportedAtMillis)

        val notesArray = JSONArray()
        notes.forEach { note ->
            notesArray.put(
                JSONObject().apply {
                    put("id", note.id)
                    put("title", note.title)
                    put("content", note.content)
                    put("isPinned", note.isPinned)
                    put("isArchived", note.isArchived)
                    put("createdAt", note.createdAt)
                    put("updatedAt", note.updatedAt)
                }
            )
        }
        root.put(KEY_NOTES, notesArray)

        val remindersArray = JSONArray()
        reminders.forEach { reminder ->
            remindersArray.put(
                JSONObject().apply {
                    put("id", reminder.id)
                    put("noteId", reminder.noteId)
                    put("lineIndex", reminder.lineIndex ?: JSONObject.NULL)
                    put("lineSnippet", reminder.lineSnippet ?: JSONObject.NULL)
                    put("title", reminder.title)
                    put("scheduledAt", reminder.triggerAtMillis)
                    put("repeatRule", reminder.repeatRule)
                    put("status", reminder.status)
                    put("snoozedUntilMillis", reminder.snoozedUntilMillis ?: JSONObject.NULL)
                    put("createdAt", reminder.createdAt)
                    put("updatedAt", reminder.updatedAt)
                }
            )
        }
        root.put(KEY_REMINDERS, remindersArray)

        return root.toString(2)
    }

    fun deserialize(rawJson: String): Result<PopBackupPayload> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("File backup kosong."))
        }

        return try {
            val root = JSONObject(trimmed)

            if (!root.has(KEY_SCHEMA_VERSION) || root.isNull(KEY_SCHEMA_VERSION)) {
                return Result.failure(IllegalArgumentException("File backup tidak memiliki versi schema."))
            }
            val schemaVersion = root.getInt(KEY_SCHEMA_VERSION)
            if (schemaVersion != SCHEMA_VERSION) {
                return Result.failure(
                    IllegalArgumentException("Versi backup ($schemaVersion) tidak didukung.")
                )
            }

            if (!root.has(KEY_NOTES) || !root.has(KEY_REMINDERS)) {
                return Result.failure(IllegalArgumentException("Struktur file backup tidak lengkap."))
            }

            val notesArray = root.getJSONArray(KEY_NOTES)
            val remindersArray = root.getJSONArray(KEY_REMINDERS)
            val exportedAt = root.optLong(KEY_EXPORTED_AT, System.currentTimeMillis())

            val parsedNotes = mutableListOf<NoteEntity>()
            for (i in 0 until notesArray.length()) {
                val obj = notesArray.getJSONObject(i)
                val now = System.currentTimeMillis()
                parsedNotes.add(
                    NoteEntity(
                        id = obj.getLong("id"),
                        title = obj.optString("title", ""),
                        content = obj.optString("content", ""),
                        isPinned = obj.optBoolean("isPinned", false),
                        isArchived = obj.optBoolean("isArchived", false),
                        createdAt = obj.optLong("createdAt", now),
                        updatedAt = obj.optLong("updatedAt", now)
                    )
                )
            }

            val parsedReminders = mutableListOf<ReminderEntity>()
            for (i in 0 until remindersArray.length()) {
                val obj = remindersArray.getJSONObject(i)
                val now = System.currentTimeMillis()
                val scheduledAt = when {
                    obj.has("scheduledAt") && !obj.isNull("scheduledAt") -> obj.getLong("scheduledAt")
                    obj.has("triggerAtMillis") && !obj.isNull("triggerAtMillis") -> obj.getLong("triggerAtMillis")
                    else -> return Result.failure(
                        IllegalArgumentException("Data pengingat pada backup tidak memiliki jadwal.")
                    )
                }
                val repeatRule = RepeatRule.fromName(obj.optString("repeatRule", RepeatRule.NONE.name)).name
                val status = ReminderStatus.fromName(obj.optString("status", ReminderStatus.PENDING.name)).name
                val lineIndex = if (obj.has("lineIndex") && !obj.isNull("lineIndex")) {
                    obj.getInt("lineIndex")
                } else {
                    null
                }
                val lineSnippet = if (obj.has("lineSnippet") && !obj.isNull("lineSnippet")) {
                    obj.getString("lineSnippet")
                } else {
                    null
                }
                val snoozedUntil = if (obj.has("snoozedUntilMillis") && !obj.isNull("snoozedUntilMillis")) {
                    obj.getLong("snoozedUntilMillis")
                } else {
                    null
                }

                parsedReminders.add(
                    ReminderEntity(
                        id = obj.optLong("id", 0L),
                        noteId = obj.getLong("noteId"),
                        lineIndex = lineIndex,
                        lineSnippet = lineSnippet,
                        title = obj.optString("title", ""),
                        triggerAtMillis = scheduledAt,
                        repeatRule = repeatRule,
                        status = status,
                        snoozedUntilMillis = snoozedUntil,
                        createdAt = obj.optLong("createdAt", now),
                        updatedAt = obj.optLong("updatedAt", now)
                    )
                )
            }

            Result.success(
                PopBackupPayload(
                    schemaVersion = schemaVersion,
                    exportedAtMillis = exportedAt,
                    notes = parsedNotes,
                    reminders = parsedReminders
                )
            )
        } catch (_: JSONException) {
            Result.failure(IllegalArgumentException("File backup tidak valid atau rusak."))
        } catch (_: Exception) {
            Result.failure(IllegalArgumentException("Gagal membaca file backup."))
        }
    }

    fun formatNoteAsPlainText(
        title: String,
        content: String,
        reminders: List<ReminderEntity>,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val sb = StringBuilder()
        val cleanTitle = title.trim().ifEmpty { "Catatan tanpa judul" }
        sb.appendLine(cleanTitle)
        sb.appendLine("-".repeat(cleanTitle.length.coerceIn(12, 40)))
        if (content.isNotBlank()) {
            sb.appendLine()
            sb.appendLine(content.trimEnd())
        }
        if (reminders.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("Pengingat:")
            reminders.forEach { reminder ->
                val statusPrefix = if (ReminderStatus.fromName(reminder.status) == ReminderStatus.DONE) "[✓]" else "[·]"
                val timeLabel = "${PopDateFormatters.formatShortDate(reminder.triggerAtMillis, zoneId)} · ${PopDateFormatters.formatTime(reminder.triggerAtMillis, zoneId)}"
                val repeatRule = RepeatRule.fromName(reminder.repeatRule)
                val repeatSuffix = if (repeatRule != RepeatRule.NONE) " (${repeatRule.displayLabel})" else ""
                sb.appendLine("$statusPrefix ${reminder.title} — $timeLabel$repeatSuffix")
            }
        }
        return sb.toString().trimEnd() + "\n"
    }
}
