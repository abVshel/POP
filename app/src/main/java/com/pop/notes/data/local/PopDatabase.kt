package com.pop.notes.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [NoteEntity::class, ReminderEntity::class],
    version = 1,
    exportSchema = false
)
abstract class PopDatabase : RoomDatabase() {
    abstract fun popDao(): PopDao

    companion object {
        private const val DB_NAME = "pop_notes.db"

        @Volatile
        private var instance: PopDatabase? = null

        fun getInstance(context: Context): PopDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    PopDatabase::class.java,
                    DB_NAME
                ).build().also { instance = it }
            }
        }
    }
}
