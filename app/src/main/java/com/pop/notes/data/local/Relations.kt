package com.pop.notes.data.local

import androidx.room.Embedded
import androidx.room.Relation

data class NoteWithReminders(
    @Embedded val note: NoteEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "noteId"
    )
    val reminders: List<ReminderEntity>
)

data class ReminderWithNote(
    @Embedded val reminder: ReminderEntity,
    @Relation(
        parentColumn = "noteId",
        entityColumn = "id"
    )
    val note: NoteEntity
)
