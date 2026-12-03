package com.example.ai

sealed interface EdithIntent {
    data class OpenApp(val appName: String) : EdithIntent
    data class CallContact(val contactName: String) : EdithIntent
    data class SendWhatsApp(val contactName: String, val message: String) : EdithIntent
    data class SendSms(val contactName: String, val message: String) : EdithIntent
    data class ToggleFlashlight(val enable: Boolean?) : EdithIntent
    data class OpenSettings(val section: String) : EdithIntent
    data class WebSearch(val query: String) : EdithIntent
    data class CreateReminder(val title: String, val delayMinutes: Int) : EdithIntent
    data object CheckTimeDate : EdithIntent
    data object ReadNotifications : EdithIntent
    data class SaveMemory(val category: String, val title: String, val content: String) : EdithIntent
    data class DirectReply(
        val replyText: String,
        val languageDetected: String = "AUTO",
        val shouldContinueListening: Boolean = true
    ) : EdithIntent
    data object NeedsCloudOrGeneralReply : EdithIntent
}

data class GeminiStructuredResult(
    val intent: EdithIntent,
    val replyText: String,
    val languageDetected: String,
    val shouldContinueListening: Boolean
)
