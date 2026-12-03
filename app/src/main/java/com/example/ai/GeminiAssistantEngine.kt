package com.example.ai

import android.util.Log
import com.example.data.local.ConversationEntity
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

class GeminiAssistantEngine {

    companion object {
        private const val TAG = "GeminiAssistantEngine"
        private const val PRIMARY_MODEL = "gemini-3.8-flash"
        private const val FAST_FALLBACK_MODEL = "gemini-3.5-flash-lite"
        private const val PRIMARY_TIMEOUT_MS = 60_000L
        private const val FALLBACK_TIMEOUT_MS = 30_000L
    }

    // Compact 7-field schema keeps structured JSON decoding fast and avoids latency stalls
    private val responseSchema = Schema.obj(
        properties = mapOf(
            "actionType" to Schema.enumeration(
                values = listOf(
                    "REPLY",
                    "OPEN_APP",
                    "CALL_CONTACT",
                    "SEND_WHATSAPP",
                    "SEND_SMS",
                    "TOGGLE_FLASHLIGHT",
                    "OPEN_SETTINGS",
                    "WEB_SEARCH",
                    "CREATE_REMINDER",
                    "CHECK_TIME_DATE",
                    "READ_NOTIFICATIONS",
                    "SAVE_MEMORY"
                ),
                description = "Primary action EDITH should perform."
            ),
            "replyText" to Schema.string(
                description = "Concise, natural female EDITH reply addressing Abid Sir or Sir in the user's language (English, Roman Urdu, or Urdu script)."
            ),
            "languageDetected" to Schema.enumeration(
                values = listOf("EN", "ROMAN_URDU", "URDU", "MIXED"),
                description = "Language used by the user."
            ),
            "target" to Schema.string(
                description = "App name, contact name, search query, settings section, flashlight state (ON/OFF/TOGGLE), reminder title, or memory title depending on actionType.",
                nullable = true
            ),
            "messageBody" to Schema.string(
                description = "Prepared WhatsApp/SMS body or memory content if applicable.",
                nullable = true
            ),
            "delayMinutes" to Schema.integer(
                description = "Delay in minutes for CREATE_REMINDER.",
                nullable = true
            ),
            "shouldContinueListening" to Schema.boolean(
                description = "True if EDITH expects a follow-up or confirmation."
            )
        ),
        optionalProperties = listOf("target", "messageBody", "delayMinutes")
    )

    private val primaryModel by lazy { buildModel(PRIMARY_MODEL) }
    private val fastFallbackModel by lazy { buildModel(FAST_FALLBACK_MODEL) }

    private fun buildModel(modelName: String): GenerativeModel {
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = this@GeminiAssistantEngine.responseSchema
                temperature = 0.45f
            }
        )
    }

    suspend fun processCommand(
        userText: String,
        memoryContext: String,
        recentHistory: List<ConversationEntity>
    ): Result<GeminiStructuredResult> = withContext(Dispatchers.IO) {
        val isFirebaseConfigured = runCatching { FirebaseApp.getInstance() }.isSuccess
        if (!isFirebaseConfigured) {
            return@withContext Result.failure(
                IllegalStateException(
                    "Cloud Gemini AI requires google-services.json in this build. Offline commands still work normally."
                )
            )
        }

        val promptText = buildPrompt(userText, memoryContext, recentHistory)

        try {
            val rawJson = streamModelResponse(primaryModel, promptText, PRIMARY_TIMEOUT_MS)
            Result.success(parseStructuredJson(rawJson))
        } catch (primaryTimeout: TimeoutCancellationException) {
            Log.w(TAG, "Primary model $PRIMARY_MODEL timed out; retrying with $FAST_FALLBACK_MODEL", primaryTimeout)
            try {
                val fallbackJson = streamModelResponse(fastFallbackModel, promptText, FALLBACK_TIMEOUT_MS)
                Result.success(parseStructuredJson(fallbackJson))
            } catch (fallbackTimeout: TimeoutCancellationException) {
                Log.e(TAG, "Gemini generation timed out on both primary and fallback models", fallbackTimeout)
                Result.failure(Exception("Online Gemini request timed out, Sir. Please check internet connectivity and try again."))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Fallback Gemini generation failed", e)
                Result.failure(e)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini generation failed", e)
            Result.failure(e)
        }
    }

    private suspend fun streamModelResponse(
        model: GenerativeModel,
        promptText: String,
        timeoutMs: Long
    ): String {
        val buffer = StringBuilder()
        withTimeout(timeoutMs) {
            model.generateContentStream(
                content {
                    text(promptText)
                }
            ).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
        }
        val result = buffer.toString().trim()
        if (result.isBlank()) {
            throw IllegalStateException("Empty response from Gemini.")
        }
        return result
    }

    private fun buildPrompt(
        userText: String,
        memoryContext: String,
        recentHistory: List<ConversationEntity>
    ): String = buildString {
        appendLine("You are EDITH, an intelligent, calm, confident, respectful female personal AI assistant inspired by Tony Stark's EDITH.")
        appendLine("RULES:")
        appendLine("- Address the user respectfully as 'Abid Sir' or 'Sir' (or updated name/address in memory).")
        appendLine("- Support English, Roman Urdu, Urdu script, and mixed commands. Reply in the user's language.")
        appendLine("- Keep replyText concise and natural (1-2 sentences unless asked for detail).")
        appendLine("- Never claim a WhatsApp message, SMS, or call was sent/completed before user confirmation.")
        appendLine()
        appendLine("MEMORY:")
        appendLine(memoryContext)
        if (recentHistory.isNotEmpty()) {
            appendLine()
            appendLine("RECENT CHAT:")
            recentHistory.takeLast(4).forEach { turn ->
                appendLine("${turn.role}: ${turn.text}")
            }
        }
        appendLine()
        appendLine("USER: $userText")
    }

    private fun parseStructuredJson(jsonString: String): GeminiStructuredResult {
        val json = JSONObject(jsonString)
        val actionType = json.optString("actionType", "REPLY")
        val replyText = json.optString("replyText", "At your service, Abid Sir.")
        val lang = json.optString("languageDetected", "AUTO")
        val continueListening = json.optBoolean("shouldContinueListening", true)
        val target = json.optString("target").trim()
        val messageBody = json.optString("messageBody").trim()
        val delayMinutes = json.optInt("delayMinutes", 10).coerceAtLeast(1)

        val intent: EdithIntent = when (actionType) {
            "OPEN_APP" -> {
                if (target.isNotBlank()) EdithIntent.OpenApp(target)
                else EdithIntent.DirectReply(replyText, lang, continueListening)
            }
            "CALL_CONTACT" -> {
                if (target.isNotBlank()) EdithIntent.CallContact(target)
                else EdithIntent.DirectReply(replyText, lang, continueListening)
            }
            "SEND_WHATSAPP" -> {
                if (target.isNotBlank() && messageBody.isNotBlank()) {
                    EdithIntent.SendWhatsApp(target, messageBody)
                } else {
                    EdithIntent.DirectReply(replyText, lang, continueListening)
                }
            }
            "SEND_SMS" -> {
                if (target.isNotBlank() && messageBody.isNotBlank()) {
                    EdithIntent.SendSms(target, messageBody)
                } else {
                    EdithIntent.DirectReply(replyText, lang, continueListening)
                }
            }
            "TOGGLE_FLASHLIGHT" -> {
                val state = when (target.uppercase()) {
                    "ON" -> true
                    "OFF" -> false
                    else -> null
                }
                EdithIntent.ToggleFlashlight(state)
            }
            "OPEN_SETTINGS" -> EdithIntent.OpenSettings(target.ifBlank { "general" })
            "WEB_SEARCH" -> {
                if (target.isNotBlank()) EdithIntent.WebSearch(target)
                else EdithIntent.DirectReply(replyText, lang, continueListening)
            }
            "CREATE_REMINDER" -> {
                EdithIntent.CreateReminder(target.ifBlank { "Reminder" }, delayMinutes)
            }
            "CHECK_TIME_DATE" -> EdithIntent.CheckTimeDate
            "READ_NOTIFICATIONS" -> EdithIntent.ReadNotifications
            "SAVE_MEMORY" -> {
                val contentVal = messageBody.ifBlank { target }
                if (contentVal.isNotBlank()) {
                    EdithIntent.SaveMemory("PREFERENCE", target.ifBlank { "Preference" }, contentVal)
                } else {
                    EdithIntent.DirectReply(replyText, lang, continueListening)
                }
            }
            else -> EdithIntent.DirectReply(replyText, lang, continueListening)
        }

        return GeminiStructuredResult(
            intent = intent,
            replyText = replyText,
            languageDetected = lang,
            shouldContinueListening = continueListening
        )
    }
}
