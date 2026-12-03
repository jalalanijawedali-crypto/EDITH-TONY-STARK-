package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface EdithDao {

    // User Profile & Preferences
    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query(
        "UPDATE user_profile SET preferredName = :preferredName, preferredAddress = :preferredAddress, preferredLanguage = :preferredLanguage WHERE id = 1"
    )
    suspend fun updateIdentityAndLanguage(
        preferredName: String,
        preferredAddress: String,
        preferredLanguage: String
    )

    @Query("UPDATE user_profile SET preferredLanguage = :preferredLanguage WHERE id = 1")
    suspend fun updateLanguagePreference(preferredLanguage: String)

    @Query("UPDATE user_profile SET wakeWordMode = :wakeWordMode WHERE id = 1")
    suspend fun updateWakeWordMode(wakeWordMode: String)

    // Memories
    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    fun observeAllMemories(): Flow<List<MemoryEntity>>

    @Query("SELECT * FROM memories ORDER BY updatedAt DESC")
    suspend fun getAllMemoriesOnce(): List<MemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(memory: MemoryEntity): Long

    @Update
    suspend fun updateMemory(memory: MemoryEntity)

    @Query("DELETE FROM memories WHERE id = :id")
    suspend fun deleteMemoryById(id: Long)

    // Conversations (capped in UI/context for low RAM on Infinix Smart 7 HD)
    @Query("SELECT * FROM conversations ORDER BY timestamp DESC LIMIT :limit")
    fun observeRecentConversations(limit: Int = 60): Flow<List<ConversationEntity>>

    @Query("SELECT * FROM conversations ORDER BY timestamp DESC LIMIT :limit")
    suspend fun getRecentConversationsOnce(limit: Int = 12): List<ConversationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(entry: ConversationEntity): Long

    @Query("DELETE FROM conversations")
    suspend fun clearConversations()

    // Reminders
    @Query("SELECT * FROM reminders ORDER BY triggerAtMillis ASC")
    fun observeReminders(): Flow<List<ReminderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Query("UPDATE reminders SET isCompleted = :completed WHERE id = :id")
    suspend fun setReminderCompleted(id: Long, completed: Boolean)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminderById(id: Long)
}
