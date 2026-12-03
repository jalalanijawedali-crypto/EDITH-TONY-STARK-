package com.example.voice

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

class SpeechOutputManager(private val context: Context) {

    companion object {
        private const val TAG = "SpeechOutputManager"
    }

    private var tts: TextToSpeech? = null
    private var isInitialized = false
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _selectedVoiceLabel = MutableStateFlow("Initializing female voice...")
    val selectedVoiceLabel: StateFlow<String> = _selectedVoiceLabel.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private var activeCompletionCallback: (() -> Unit)? = null

    init {
        initTts()
    }

    private fun initTts() {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                isInitialized = true
                selectNaturalFemaleVoice(preferOffline = true, targetLanguage = Locale.US)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                        val cb = activeCompletionCallback
                        activeCompletionCallback = null
                        if (cb != null) {
                            mainHandler.post { cb() }
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                        val cb = activeCompletionCallback
                        activeCompletionCallback = null
                        if (cb != null) {
                            mainHandler.post { cb() }
                        }
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _isSpeaking.value = false
                        val cb = activeCompletionCallback
                        activeCompletionCallback = null
                        if (cb != null) {
                            mainHandler.post { cb() }
                        }
                    }
                })
            } else {
                Log.e(TAG, "TextToSpeech init failed with status $status")
                _selectedVoiceLabel.value = "TTS unavailable on device"
            }
        }
    }

    fun speak(
        text: String,
        isOnline: Boolean,
        voiceEnabled: Boolean = true,
        onComplete: (() -> Unit)? = null
    ) {
        if (!voiceEnabled || !isInitialized || tts == null || text.isBlank()) {
            onComplete?.invoke()
            return
        }

        val containsUrduScript = text.any { it in '\u0600'..'\u06FF' }
        val targetLocale = when {
            containsUrduScript -> Locale("ur", "PK")
            else -> Locale.US
        }
        selectNaturalFemaleVoice(preferOffline = !isOnline, targetLanguage = targetLocale)

        activeCompletionCallback = onComplete
        val utteranceId = UUID.randomUUID().toString()
        val params = Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, 1.0f)
        }
        tts?.setPitch(1.06f)
        tts?.setSpeechRate(0.98f)
        val result = tts?.speak(text, TextToSpeech.QUEUE_FLUSH, params, utteranceId)
        if (result != TextToSpeech.SUCCESS) {
            _isSpeaking.value = false
            activeCompletionCallback = null
            onComplete?.invoke()
        }
    }

    fun stopSpeaking() {
        activeCompletionCallback = null
        tts?.stop()
        _isSpeaking.value = false
    }

    fun playWakeChime() {
        try {
            val tone = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 55)
            tone.startTone(ToneGenerator.TONE_PROP_BEEP2, 110)
            mainHandler.postDelayed({ tone.release() }, 200)
        } catch (_: Exception) {
        }
    }

    private fun selectNaturalFemaleVoice(preferOffline: Boolean, targetLanguage: Locale) {
        val engine = tts ?: return
        try {
            val voices = engine.voices?.toList().orEmpty()
            val candidate = pickBestFemaleVoice(voices, targetLanguage, preferOffline)
            if (candidate != null) {
                engine.voice = candidate
                _selectedVoiceLabel.value =
                    "${candidate.locale.displayLanguage} (${if (candidate.isNetworkConnectionRequired) "Cloud" else "Offline"} Female)"
            } else {
                val res = engine.setLanguage(targetLanguage)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale.US)
                }
                _selectedVoiceLabel.value = "${targetLanguage.displayLanguage} Default"
            }
        } catch (e: Exception) {
            Log.w(TAG, "Voice selection fallback", e)
        }
    }

    private fun pickBestFemaleVoice(
        voices: List<Voice>,
        locale: Locale,
        preferOffline: Boolean
    ): Voice? {
        if (voices.isEmpty()) return null
        val femaleHints = listOf("female", "sfg", "tpf", "iol", "iog", "gba", "cfn", "hia", "f00", "woman")
        val maleHints = listOf("male", "sfb", "iom", "gbb", "m00", "man", "iol-local")

        return voices
            .filter { voice ->
                voice.locale.language.equals(locale.language, ignoreCase = true) ||
                    (locale.language == "ur" && voice.locale.language == "hi")
            }
            .sortedByDescending { voice ->
                var score = 0
                val lower = voice.name.lowercase()
                if (femaleHints.any { lower.contains(it) }) score += 50
                if (maleHints.any { lower.contains(it) && !lower.contains("female") }) score -= 40
                if (voice.locale.country.equals(locale.country, ignoreCase = true)) score += 20
                if (preferOffline && !voice.isNetworkConnectionRequired) score += 30
                if (!preferOffline && voice.quality >= Voice.QUALITY_HIGH) score += 15
                score += (voice.quality / 100)
                score
            }
            .firstOrNull()
    }

    fun shutdown() {
        stopSpeaking()
        tts?.shutdown()
        tts = null
        isInitialized = false
    }
}
