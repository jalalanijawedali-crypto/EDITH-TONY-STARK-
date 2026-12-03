package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        MemoryEntity::class,
        ConversationEntity::class,
        ReminderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class EdithDatabase : RoomDatabase() {
    abstract fun edithDao(): EdithDao

    companion object {
        @Volatile
        private var INSTANCE: EdithDatabase? = null

        fun getInstance(context: Context): EdithDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    EdithDatabase::class.java,
                    "edith_memory.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = false)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
