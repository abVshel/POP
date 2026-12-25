package com.pop.notes

import com.pop.notes.alarm.ReminderScheduler
import com.pop.notes.data.local.NoteEntity
import com.pop.notes.data.local.NoteWithReminders
import com.pop.notes.data.local.PopDao
import com.pop.notes.data.local.ReminderEntity
import com.pop.notes.data.local.ReminderWithNote
import com.pop.notes.data.repository.PopRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PopNoteSaveFlowTest {

    private class FakePopDao : PopDao {
        private var nextNoteId = 1L
        private var nextReminderId = 1L
        private val notesFlow = MutableStateFlow<List<NoteEntity>>(emptyList())
        private val remindersFlow = MutableStateFlow<List<ReminderEntity>>(emptyList())

        var insertCount = 0
        var updateCount = 0

        override fun observeActiveNotes(query: String): Flow<List<NoteWithReminders>> =
            notesFlow.map { notes ->
                notes
                    .filter { !it.isArchived && !it.isStandaloneReminder }
                    .filter {
                        query.isBlank() ||
                            it.title.contains(query, ignoreCase = true) ||
                            it.content.contains(query, ignoreCase = true)
                    }
                    .sortedWith(compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.updatedAt })
                    .map { note ->
                        NoteWithReminders(
                            note = note,
                            reminders = remindersFlow.value.filter { it.noteId == note.id }
                        )
                    }
            }

        override fun observeArchivedNotes(query: String): Flow<List<NoteWithReminders>> =
            notesFlow.map { notes ->
                notes
                    .filter { it.isArchived && !it.isStandaloneReminder }
                    .map { note ->
                        NoteWithReminders(
                            note = note,
                            reminders = remindersFlow.value.filter { it.noteId == note.id }
                        )
                    }
            }

        override fun observeNoteWithReminders(noteId: Long): Flow<NoteWithReminders?> =
            notesFlow.map { notes ->
                notes.firstOrNull { it.id == noteId }?.let { note ->
                    NoteWithReminders(
                        note = note,
                        reminders = remindersFlow.value.filter { it.noteId == note.id }
                    )
                }
            }

        override fun observeAllRemindersWithNotes(): Flow<List<ReminderWithNote>> =
            remindersFlow.map { emptyList() }

        override suspend fun getReminderWithNoteById(reminderId: Long): ReminderWithNote? = null
        override suspend fun getActiveRemindersForScheduling(): List<ReminderEntity> = emptyList()
        override suspend fun getUpcomingActiveReminders(limit: Int): List<ReminderEntity> = emptyList()
        override suspend fun getRemindersForNote(noteId: Long): List<ReminderEntity> =
            remindersFlow.value.filter { it.noteId == noteId }

        override suspend fun getNoteById(noteId: Long): NoteEntity? =
            notesFlow.value.firstOrNull { it.id == noteId }

        override suspend fun insertNote(note: NoteEntity): Long {
            insertCount++
            val assignedId = if (note.id > 0L) note.id else nextNoteId++
            val stored = note.copy(id = assignedId)
            notesFlow.value = notesFlow.value + stored
            return assignedId
        }

        override suspend fun updateNote(note: NoteEntity) {
            updateCount++
            notesFlow.value = notesFlow.value.map { if (it.id == note.id) note else it }
        }

        override suspend fun setPinned(noteId: Long, pinned: Boolean, updatedAt: Long) {
            notesFlow.value = notesFlow.value.map {
                if (it.id == noteId) it.copy(isPinned = pinned, updatedAt = updatedAt) else it
            }
        }

        override suspend fun setArchived(noteId: Long, archived: Boolean, updatedAt: Long) {
            notesFlow.value = notesFlow.value.map {
                if (it.id == noteId) it.copy(isArchived = archived, updatedAt = updatedAt) else it
            }
        }

        override suspend fun deleteNoteById(noteId: Long) {
            notesFlow.value = notesFlow.value.filterNot { it.id == noteId }
        }

        override suspend fun insertReminder(reminder: ReminderEntity): Long {
            val assignedId = if (reminder.id > 0L) reminder.id else nextReminderId++
            remindersFlow.value = remindersFlow.value + reminder.copy(id = assignedId)
            return assignedId
        }

        override suspend fun updateReminder(reminder: ReminderEntity) {
            remindersFlow.value = remindersFlow.value.map { if (it.id == reminder.id) reminder else it }
        }

        override suspend fun deleteReminderById(reminderId: Long) {
            remindersFlow.value = remindersFlow.value.filterNot { it.id == reminderId }
        }

        override suspend fun deleteCompletedReminders(): Int = 0

        override suspend fun updateReminderState(
            reminderId: Long,
            status: String,
            triggerAtMillis: Long,
            snoozedUntilMillis: Long?,
            updatedAt: Long
        ) = Unit
    }

    @Test
    fun saveNewLongNoteExitAndReopenPreservesFullContent() = runTest {
        val dao = FakePopDao()
        val repository = PopRepository(dao = dao, scheduler = ReminderScheduler(null))

        val longParagraphs = (1..120).joinToString("\n") { idx ->
            "Paragraf $idx — Catatan panjang pengujian penyimpanan POP yang harus tetap utuh 100%."
        }

        // 1. Save new note (noteId = null) -> inserts and returns valid ID
        val savedId = repository.saveNote(
            noteId = null,
            title = "Catatan Riset Panjang",
            content = longParagraphs,
            isPinned = false
        )
        assertTrue(savedId > 0L)
        assertEquals(1, dao.insertCount)
        assertEquals(0, dao.updateCount)

        // 2. Active Notes tab observes the saved note (not filtered by isStandaloneReminder = 0)
        val activeNotes = repository.observeActiveNotes("").first()
        assertEquals(1, activeNotes.size)
        assertEquals("Catatan Riset Panjang", activeNotes.first().note.title)
        assertFalse(activeNotes.first().note.isStandaloneReminder)

        // 3. Reopen note by savedId -> full long content is intact
        val reopened = repository.observeNoteWithReminders(savedId).first()
        assertNotNull(reopened)
        assertEquals(longParagraphs, reopened!!.note.content)

        // 4. Subsequent edit updates the same row (no duplicate insert)
        val appendedContent = "$longParagraphs\n[ ] Tindak lanjut besok 09:00"
        val updatedId = repository.saveNote(
            noteId = savedId,
            title = "Catatan Riset Panjang (Revisi)",
            content = appendedContent,
            isPinned = true
        )
        assertEquals(savedId, updatedId)
        assertEquals(1, dao.insertCount)
        assertEquals(1, dao.updateCount)

        val reopenedAfterEdit = repository.observeNoteWithReminders(savedId).first()
        assertEquals("Catatan Riset Panjang (Revisi)", reopenedAfterEdit!!.note.title)
        assertEquals(appendedContent, reopenedAfterEdit.note.content)
        assertTrue(reopenedAfterEdit.note.isPinned)
        assertEquals(1, repository.observeActiveNotes("").first().size)
    }

    @Test
    fun editorSaveAlwaysMarksNoteAsNonStandaloneSoItStaysVisibleInNotesTab() = runTest {
        val dao = FakePopDao()
        val repository = PopRepository(dao = dao, scheduler = ReminderScheduler(null))

        // Standalone backing note starts hidden from Notes tab
        val standaloneId = repository.saveNote(
            noteId = null,
            title = "Pengingat Cepat",
            content = "",
            isStandaloneReminder = true
        )
        assertEquals(0, repository.observeActiveNotes("").first().size)

        // Editing and saving from editor promotes it with isStandaloneReminder = false
        repository.saveNote(
            noteId = standaloneId,
            title = "Pengingat Cepat",
            content = "Ditambahkan detail panjang dari editor.",
            isStandaloneReminder = false
        )

        val visibleNotes = repository.observeActiveNotes("").first()
        assertEquals(1, visibleNotes.size)
        assertEquals("Ditambahkan detail panjang dari editor.", visibleNotes.first().note.content)
        assertFalse(visibleNotes.first().note.isStandaloneReminder)
    }
}
