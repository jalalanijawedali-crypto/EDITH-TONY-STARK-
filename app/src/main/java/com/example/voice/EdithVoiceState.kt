package com.example.voice

enum class AssistantListeningState {
    PAUSED,
    WAKE_STANDBY,
    COMMAND_LISTENING,
    PROCESSING,
    SPEAKING,
    AWAITING_CONFIRMATION,
    ENROLLING_WAKE_WORD
}

enum class WakeWordMode(val storageValue: String, val label: String, val description: String) {
    SPEECH_WAKE(
        storageValue = "SPEECH_WAKE",
        label = "Hands-Free Wake Phrase",
        description = "Listens continuously for \"Hey EDITH\" + command in one breath using on-device/offline speech recognition."
    ),
    ACOUSTIC_VAD(
        storageValue = "ACOUSTIC_VAD",
        label = "Ultra-Low-Power Acoustic VAD",
        description = "Lightweight 16kHz local AudioRecord VAD + MFCC-DTW wake matcher optimized for Infinix Smart 7 HD battery."
    );

    companion object {
        fun fromStorage(value: String?): WakeWordMode =
            entries.firstOrNull { it.storageValue == value } ?: SPEECH_WAKE
    }
}

data class ContactMatch(
    val displayName: String,
    val phoneNumber: String,
    val label: String = "Mobile"
)

sealed class PendingConfirmation {
    abstract val summary: String

    data class PhoneCall(
        val contactName: String,
        val phoneNumber: String,
        val alternatives: List<ContactMatch> = emptyList()
    ) : PendingConfirmation() {
        override val summary: String = "Call $contactName ($phoneNumber)"
    }

    data class WhatsAppMessage(
        val contactName: String,
        val phoneNumber: String?,
        val message: String,
        val alternatives: List<ContactMatch> = emptyList()
    ) : PendingConfirmation() {
        override val summary: String =
            "WhatsApp to $contactName${phoneNumber?.let { " ($it)" } ?: ""}: \"$message\""
    }

    data class SmsMessage(
        val contactName: String,
        val phoneNumber: String,
        val message: String,
        val alternatives: List<ContactMatch> = emptyList()
    ) : PendingConfirmation() {
        override val summary: String = "SMS to $contactName ($phoneNumber): \"$message\""
    }
}

data class VoiceTelemetry(
    val listeningState: AssistantListeningState = AssistantListeningState.PAUSED,
    val wakeWordMode: WakeWordMode = WakeWordMode.SPEECH_WAKE,
    val rmsNormalized: Float = 0f,
    val spectrumBands: List<Float> = List(16) { 0.06f },
    val partialTranscript: String = "",
    val statusDetail: String = "Standby",
    val enrolledTemplatesCount: Int = 0,
    val enrollmentProgress: Int = 0,
    val isServiceRunning: Boolean = false,
    val lastWakeDetectedAt: Long = 0L
)
