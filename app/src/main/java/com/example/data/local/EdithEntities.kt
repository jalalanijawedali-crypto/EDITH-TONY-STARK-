package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "user_profile")
data class UserProfileEntity(
    @PrimaryKey val id: Int = 1,
    val preferredName: String = "Abid",
    val preferredAddress: String = "Sir",
    val preferredLanguage: String = "AUTO", // AUTO, EN, ROMAN_URDU, URDU
    val wakeWordMode: String = "SPEECH_WAKE", // SPEECH_WAKE, ACOUSTIC_VAD
    val followUpTimeoutSec: Int = 10,
    val voiceResponseEnabled: Boolean = true,
    val earconEnabled: Boolean = true,
    val lowRamMode: Boolean = true
)

@Entity(tableName = "memories")
data class MemoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val category: String, // IDENTITY, PREFERENCE, FACT, CONTEXT
    val title: String,
    val content: String,
    val userApproved: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "conversations")
data class ConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // USER, EDITH, SYSTEM
    val text: String,
    val languageHint: String = "AUTO",
    val processingMode: String = "LOCAL", // ONLINE, OFFLINE, LOCAL
    val actionSummary: String? = null,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val triggerAtMillis: Long,
    val isCompleted: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)
