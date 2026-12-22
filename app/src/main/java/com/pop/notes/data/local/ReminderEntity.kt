package com.pop.notes.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "reminders",
    foreignKeys = [
        ForeignKey(
            entity = NoteEntity::class,
            parentColumns = ["id"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["noteId"]),
        Index(value = ["triggerAtMillis"])
    ]
)
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val noteId: Long,
    val lineIndex: Int? = null,
    val lineSnippet: String? = null,
    val title: String,
    val triggerAtMillis: Long,
    val repeatRule: String = "NONE",
    val nagEvery5Min: Boolean = false,
    val isPriority: Boolean = false,
    val prioritySpamLeadMinutes: Int = 180,
    val status: String = "PENDING",
    val snoozedUntilMillis: Long? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)
