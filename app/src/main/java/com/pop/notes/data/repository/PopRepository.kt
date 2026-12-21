package com.pop.notes.data.repository

import com.pop.notes.alarm.ReminderScheduler
import com.pop.notes.data.backup.PopBackupRestoreResult
import com.pop.notes.data.backup.PopBackupSerializer
import com.pop.notes.data.local.NoteEntity
import com.pop.notes.data.local.NoteWithReminders
import com.pop.notes.data.local.PopDao
import com.pop.notes.data.local.ReminderEntity
import com.pop.notes.data.local.ReminderWithNote
import com.pop.notes.data.model.NoteLineParser
import com.pop.notes.data.model.ReminderStatus
import com.pop.notes.data.model.RepeatRule
import kotlinx.coroutines.flow.Flow

data class CompletionResult(
    val repeated: Boolean,
    val nextTriggerAtMillis: Long?
)

class PopRepository(
    private val dao: PopDao,
    private val scheduler: ReminderScheduler,
    private val onRemindersChanged: () -> Unit = {}
) {

    fun observeActiveNotes(query: String): Flow<List<NoteWithReminders>> =
        dao.observeActiveNotes(query.trim())

    fun observeArchivedNotes(query: String): Flow<List<NoteWithReminders>> =
        dao.observeArchivedNotes(query.trim())

    fun observeNoteWithReminders(noteId: Long): Flow<NoteWithReminders?> =
        dao.observeNoteWithReminders(noteId)

    fun observeAllRemindersWithNotes(): Flow<List<ReminderWithNote>> =
        dao.observeAllRemindersWithNotes()

    fun canScheduleExactAlarms(): Boolean = scheduler.canScheduleExactAlarms()

    suspend fun saveNote(
        noteId: Long?,
        title: String,
        content: String,
        isPinned: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val normalizedTitle = title.trim()
        val normalizedContent = content.trimEnd()

        return if (noteId == null || noteId <= 0L) {
            dao.insertNote(
                NoteEntity(
                    title = normalizedTitle,
                    content = normalizedContent,
                    isPinned = isPinned,
                    isArchived = false,
                    createdAt = now,
                    updatedAt = now
                )
            )
        } else {
            val existing = dao.getNoteById(noteId)
            if (existing != null) {
                dao.updateNote(
                    existing.copy(
                        title = normalizedTitle,
                        content = normalizedContent,
                        isPinned = isPinned,
                        updatedAt = now
                    )
                )
                // Keep linked line snippets fresh if note content changed
                val reminders = dao.getRemindersForNote(noteId)
                reminders.forEach { reminder ->
                    if (reminder.lineIndex != null) {
                        val updatedSnippet = NoteLineParser.extractSnippetAt(normalizedContent, reminder.lineIndex)
                        if (updatedSnippet != null && updatedSnippet != reminder.lineSnippet) {
                            dao.updateReminder(
                                reminder.copy(
                                    lineSnippet = updatedSnippet,
                                    updatedAt = now
                                )
                            )
                        }
                    }
                }
                noteId
            } else {
                dao.insertNote(
                    NoteEntity(
                        title = normalizedTitle,
                        content = normalizedContent,
                        isPinned = isPinned,
                        isArchived = false,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
        }
    }

    suspend fun setNotePinned(noteId: Long, pinned: Boolean) {
        dao.setPinned(noteId, pinned, System.currentTimeMillis())
    }

    suspend fun setNoteArchived(noteId: Long, archived: Boolean) {
        dao.setArchived(noteId, archived, System.currentTimeMillis())
    }

    suspend fun deleteNote(noteId: Long) {
        val reminders = dao.getRemindersForNote(noteId)
        reminders.forEach { scheduler.cancel(it.id) }
        dao.deleteNoteById(noteId)
        if (reminders.isNotEmpty()) {
            onRemindersChanged()
        }
    }

    suspend fun saveReminder(
        reminderId: Long?,
        noteId: Long,
        lineIndex: Int?,
        lineSnippet: String?,
        title: String,
        triggerAtMillis: Long,
        repeatRule: RepeatRule
    ): Long {
        val now = System.currentTimeMillis()
        val cleanTitle = title.trim()
        val entity = if (reminderId == null || reminderId <= 0L) {
            ReminderEntity(
                noteId = noteId,
                lineIndex = lineIndex,
                lineSnippet = lineSnippet,
                title = cleanTitle,
                triggerAtMillis = triggerAtMillis,
                repeatRule = repeatRule.name,
                status = ReminderStatus.PENDING.name,
                snoozedUntilMillis = null,
                createdAt = now,
                updatedAt = now
            )
        } else {
            val existing = dao.getReminderWithNoteById(reminderId)?.reminder
            ReminderEntity(
                id = reminderId,
                noteId = noteId,
                lineIndex = lineIndex,
                lineSnippet = lineSnippet ?: existing?.lineSnippet,
                title = cleanTitle,
                triggerAtMillis = triggerAtMillis,
                repeatRule = repeatRule.name,
                status = ReminderStatus.PENDING.name,
                snoozedUntilMillis = null,
                createdAt = existing?.createdAt ?: now,
                updatedAt = now
            )
        }

        val savedId = if (entity.id == 0L) {
            dao.insertReminder(entity)
        } else {
            dao.updateReminder(entity)
            entity.id
        }
        scheduler.schedule(entity.copy(id = savedId))
        onRemindersChanged()
        return savedId
    }

    suspend fun completeReminder(reminderId: Long): CompletionResult {
        val record = dao.getReminderWithNoteById(reminderId) ?: return CompletionResult(false, null)
        val reminder = record.reminder
        val now = System.currentTimeMillis()
        val repeatRule = RepeatRule.fromName(reminder.repeatRule)
        val nextTrigger = repeatRule.computeNextTriggerMillis(reminder.triggerAtMillis, now)

        return if (nextTrigger != null) {
            dao.updateReminderState(
                reminderId = reminderId,
                status = ReminderStatus.PENDING.name,
                triggerAtMillis = nextTrigger,
                snoozedUntilMillis = null,
                updatedAt = now
            )
            scheduler.schedule(
                reminder.copy(
                    status = ReminderStatus.PENDING.name,
                    triggerAtMillis = nextTrigger,
                    snoozedUntilMillis = null,
                    updatedAt = now
                )
            )
            CompletionResult(repeated = true, nextTriggerAtMillis = nextTrigger)
        } else {
            dao.updateReminderState(
                reminderId = reminderId,
                status = ReminderStatus.DONE.name,
                triggerAtMillis = reminder.triggerAtMillis,
                snoozedUntilMillis = null,
                updatedAt = now
            )
            scheduler.cancel(reminderId)
            CompletionResult(repeated = false, nextTriggerAtMillis = null)
        }.also {
            onRemindersChanged()
        }
    }

    suspend fun reopenReminder(reminderId: Long) {
        val record = dao.getReminderWithNoteById(reminderId) ?: return
        val reminder = record.reminder
        val now = System.currentTimeMillis()
        val targetTrigger = if (reminder.triggerAtMillis > now) {
            reminder.triggerAtMillis
        } else {
            now + 60L * 60L * 1000L
        }
        dao.updateReminderState(
            reminderId = reminderId,
            status = ReminderStatus.PENDING.name,
            triggerAtMillis = targetTrigger,
            snoozedUntilMillis = null,
            updatedAt = now
        )
        scheduler.schedule(
            reminder.copy(
                status = ReminderStatus.PENDING.name,
                triggerAtMillis = targetTrigger,
                snoozedUntilMillis = null,
                updatedAt = now
            )
        )
        onRemindersChanged()
    }

    suspend fun snoozeReminder(reminderId: Long, snoozeMinutes: Int): Long? {
        val record = dao.getReminderWithNoteById(reminderId) ?: return null
        val reminder = record.reminder
        val now = System.currentTimeMillis()
        val nextTrigger = now + snoozeMinutes.toLong() * 60L * 1000L
        dao.updateReminderState(
            reminderId = reminderId,
            status = ReminderStatus.SNOOZED.name,
            triggerAtMillis = nextTrigger,
            snoozedUntilMillis = nextTrigger,
            updatedAt = now
        )
        scheduler.schedule(
            reminder.copy(
                status = ReminderStatus.SNOOZED.name,
                triggerAtMillis = nextTrigger,
                snoozedUntilMillis = nextTrigger,
                updatedAt = now
            )
        )
        onRemindersChanged()
        return nextTrigger
    }

    suspend fun deleteReminder(reminderId: Long) {
        scheduler.cancel(reminderId)
        dao.deleteReminderById(reminderId)
        onRemindersChanged()
    }

    suspend fun clearCompletedReminders(): Int {
        return dao.deleteCompletedReminders().also {
            onRemindersChanged()
        }
    }

    suspend fun rescheduleAllActiveReminders() {
        val active = dao.getActiveRemindersForScheduling()
        scheduler.rescheduleAll(active)
        onRemindersChanged()
    }

    suspend fun exportBackupJson(): String {
        val notes = dao.getAllNotes()
        val reminders = dao.getAllReminders()
        return PopBackupSerializer.serialize(notes = notes, reminders = reminders)
    }

    suspend fun restoreBackupJson(rawJson: String): Result<PopBackupRestoreResult> {
        val payload = PopBackupSerializer.deserialize(rawJson).getOrElse { error ->
            return Result.failure(error)
        }

        val existingNotes = dao.getAllNotes().toMutableList()
        val existingReminders = dao.getAllReminders().toMutableList()
        val noteIdMap = mutableMapOf<Long, Long>()

        var restoredNotes = 0
        var skippedNotes = 0

        payload.notes.forEach { backupNote ->
            val duplicate = existingNotes.firstOrNull { existing ->
                existing.title == backupNote.title &&
                    existing.content == backupNote.content &&
                    existing.createdAt == backupNote.createdAt
            }
            if (duplicate != null) {
                noteIdMap[backupNote.id] = duplicate.id
                skippedNotes++
            } else {
                val insertedId = dao.insertNote(backupNote.copy(id = 0L))
                noteIdMap[backupNote.id] = insertedId
                existingNotes.add(backupNote.copy(id = insertedId))
                restoredNotes++
            }
        }

        var restoredReminders = 0
        var skippedReminders = 0

        payload.reminders.forEach { backupReminder ->
            val mappedNoteId = noteIdMap[backupReminder.noteId] ?: return@forEach
            val duplicate = existingReminders.firstOrNull { existing ->
                existing.noteId == mappedNoteId &&
                    existing.title == backupReminder.title &&
                    existing.triggerAtMillis == backupReminder.triggerAtMillis &&
                    existing.lineIndex == backupReminder.lineIndex
            }
            if (duplicate != null) {
                skippedReminders++
            } else {
                val toInsert = backupReminder.copy(id = 0L, noteId = mappedNoteId)
                val insertedId = dao.insertReminder(toInsert)
                existingReminders.add(toInsert.copy(id = insertedId))
                restoredReminders++
            }
        }

        rescheduleAllActiveReminders()

        return Result.success(
            PopBackupRestoreResult(
                restoredNotes = restoredNotes,
                restoredReminders = restoredReminders,
                skippedNotes = skippedNotes,
                skippedReminders = skippedReminders
            )
        )
    }
}
