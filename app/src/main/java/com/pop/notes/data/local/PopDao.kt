package com.pop.notes.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface PopDao {

    @Transaction
    @Query(
        """
        SELECT * FROM notes
        WHERE isArchived = 0
          AND (:query = '' OR title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%')
        ORDER BY isPinned DESC, updatedAt DESC
        """
    )
    fun observeActiveNotes(query: String): Flow<List<NoteWithReminders>>

    @Transaction
    @Query(
        """
        SELECT * FROM notes
        WHERE isArchived = 1
          AND (:query = '' OR title LIKE '%' || :query || '%' OR content LIKE '%' || :query || '%')
        ORDER BY updatedAt DESC
        """
    )
    fun observeArchivedNotes(query: String): Flow<List<NoteWithReminders>>

    @Transaction
    @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
    fun observeNoteWithReminders(noteId: Long): Flow<NoteWithReminders?>

    @Transaction
    @Query("SELECT * FROM reminders ORDER BY triggerAtMillis ASC")
    fun observeAllRemindersWithNotes(): Flow<List<ReminderWithNote>>

    @Transaction
    @Query("SELECT * FROM reminders WHERE id = :reminderId LIMIT 1")
    suspend fun getReminderWithNoteById(reminderId: Long): ReminderWithNote?

    @Query("SELECT * FROM reminders WHERE status IN ('PENDING', 'SNOOZED') ORDER BY triggerAtMillis ASC")
    suspend fun getActiveRemindersForScheduling(): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE status IN ('PENDING', 'SNOOZED') ORDER BY triggerAtMillis ASC LIMIT :limit")
    suspend fun getUpcomingActiveReminders(limit: Int): List<ReminderEntity>

    @Query("SELECT * FROM reminders WHERE noteId = :noteId")
    suspend fun getRemindersForNote(noteId: Long): List<ReminderEntity>

    @Query("SELECT * FROM notes WHERE id = :noteId LIMIT 1")
    suspend fun getNoteById(noteId: Long): NoteEntity?

    @Query("SELECT * FROM notes ORDER BY id ASC")
    suspend fun getAllNotes(): List<NoteEntity>

    @Query("SELECT * FROM reminders ORDER BY id ASC")
    suspend fun getAllReminders(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNote(note: NoteEntity): Long

    @Update
    suspend fun updateNote(note: NoteEntity)

    @Query("UPDATE notes SET isPinned = :pinned, updatedAt = :updatedAt WHERE id = :noteId")
    suspend fun setPinned(noteId: Long, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET isArchived = :archived, updatedAt = :updatedAt WHERE id = :noteId")
    suspend fun setArchived(noteId: Long, archived: Boolean, updatedAt: Long)

    @Query("DELETE FROM notes WHERE id = :noteId")
    suspend fun deleteNoteById(noteId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :reminderId")
    suspend fun deleteReminderById(reminderId: Long)

    @Query("DELETE FROM reminders WHERE status = 'DONE'")
    suspend fun deleteCompletedReminders(): Int

    @Query(
        """
        UPDATE reminders
        SET status = :status,
            triggerAtMillis = :triggerAtMillis,
            snoozedUntilMillis = :snoozedUntilMillis,
            updatedAt = :updatedAt
        WHERE id = :reminderId
        """
    )
    suspend fun updateReminderState(
        reminderId: Long,
        status: String,
        triggerAtMillis: Long,
        snoozedUntilMillis: Long?,
        updatedAt: Long
    )
}
