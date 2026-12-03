package com.example.data.local

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class MemoryRepository(private val dao: EdithDao) {

    val profile: Flow<UserProfileEntity> = dao.observeProfile().map {
        it ?: UserProfileEntity()
    }

    val memories: Flow<List<MemoryEntity>> = dao.observeAllMemories()

    val recentConversations: Flow<List<ConversationEntity>> =
        dao.observeRecentConversations(limit = 60).map { it.reversed() }

    val reminders: Flow<List<ReminderEntity>> = dao.observeReminders()

    suspend fun ensureSeeded() {
        val existingProfile = dao.getProfileOnce()
        if (existingProfile == null) {
            dao.upsertProfile(UserProfileEntity())
        }
        val existingMemories = dao.getAllMemoriesOnce()
        if (existingMemories.isEmpty()) {
            val now = System.currentTimeMillis()
            dao.insertMemory(
                MemoryEntity(
                    category = "IDENTITY",
                    title = "Primary User Name",
                    content = "Abid",
                    userApproved = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
            dao.insertMemory(
                MemoryEntity(
                    category = "PREFERENCE",
                    title = "Preferred Address",
                    content = "Abid Sir / Sir",
                    userApproved = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
            dao.insertMemory(
                MemoryEntity(
                    category = "PREFERENCE",
                    title = "Supported Languages",
                    content = "English, Roman Urdu, and Urdu Script (mixed commands enabled)",
                    userApproved = true,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun getProfile(): UserProfileEntity {
        ensureSeeded()
        return dao.getProfileOnce() ?: UserProfileEntity()
    }

    suspend fun saveProfile(profile: UserProfileEntity) {
        dao.upsertProfile(profile.copy(id = 1))
    }

    suspend fun updateIdentityAndLanguage(
        preferredName: String,
        preferredAddress: String,
        preferredLanguage: String
    ) {
        ensureSeeded()
        dao.updateIdentityAndLanguage(
            preferredName = preferredName.trim().ifBlank { "Abid" },
            preferredAddress = preferredAddress.trim().ifBlank { "Sir" },
            preferredLanguage = preferredLanguage
        )
    }

    suspend fun updateLanguagePreference(preferredLanguage: String) {
        ensureSeeded()
        dao.updateLanguagePreference(preferredLanguage)
    }

    suspend fun addMemory(
        category: String,
        title: String,
        content: String,
        userApproved: Boolean = true
    ): Long {
        val now = System.currentTimeMillis()
        return dao.insertMemory(
            MemoryEntity(
                category = category.uppercase(),
                title = title.trim(),
                content = content.trim(),
                userApproved = userApproved,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun updateMemory(memory: MemoryEntity) {
        dao.updateMemory(memory.copy(updatedAt = System.currentTimeMillis()))
    }

    suspend fun deleteMemory(id: Long) {
        dao.deleteMemoryById(id)
    }

    suspend fun appendConversation(
        role: String,
        text: String,
        languageHint: String = "AUTO",
        processingMode: String = "LOCAL",
        actionSummary: String? = null
    ) {
        dao.insertConversation(
            ConversationEntity(
                role = role,
                text = text,
                languageHint = languageHint,
                processingMode = processingMode,
                actionSummary = actionSummary
            )
        )
    }

    suspend fun getRecentContextTurns(limit: Int = 8): List<ConversationEntity> {
        return dao.getRecentConversationsOnce(limit).reversed()
    }

    suspend fun clearConversationHistory() {
        dao.clearConversations()
    }

    suspend fun addReminder(title: String, triggerAtMillis: Long): Long {
        return dao.insertReminder(
            ReminderEntity(title = title, triggerAtMillis = triggerAtMillis)
        )
    }

    suspend fun toggleReminder(id: Long, completed: Boolean) {
        dao.setReminderCompleted(id, completed)
    }

    suspend fun deleteReminder(id: Long) {
        dao.deleteReminderById(id)
    }

    suspend fun buildMemoryContextPrompt(): String {
        val prof = getProfile()
        val items = dao.getAllMemoriesOnce().take(20)
        return buildString {
            appendLine("User Preferred Name: ${prof.preferredName}")
            appendLine("Required Form of Address: ${prof.preferredAddress} (e.g., '${prof.preferredName} Sir' or 'Sir')")
            appendLine("Language Mode: ${prof.preferredLanguage}")
            if (items.isNotEmpty()) {
                appendLine("Stored User Memories:")
                items.forEach { mem ->
                    appendLine("- [${mem.category}] ${mem.title}: ${mem.content}")
                }
            }
        }
    }
}
