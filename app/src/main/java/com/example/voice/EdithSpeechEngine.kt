package com.example.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.sin

/**
 * Coordinates hands-free wake-word detection ("Hey EDITH"), active command capture,
 * conversational follow-up window, and local AudioRecord VAD/MFCC-DTW wake-word enrollment.
 * Never opens SpeechRecognizer and AudioRecord simultaneously to avoid audio HAL conflicts.
 */
class EdithSpeechEngine(
    private val context: Context,
    private val speechOutput: SpeechOutputManager,
    private val onCommandCaptured: (String) -> Unit
) {
    companion object {
        private const val TAG = "EdithSpeechEngine"
        private val WAKE_PHRASES = listOf(
            "hey edith",
            "hey edit",
            "hey adith",
            "hey edis",
            "hey eddith",
            "edith",
            "a edith",
            "ok edith",
            "ایڈتھ",
            "ہیلو ایڈتھ",
            "ہائے ایڈتھ"
        )
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val wakeDetector = MfccWakeDetector(context)

    private val _telemetry = MutableStateFlow(
        VoiceTelemetry(enrolledTemplatesCount = wakeDetector.getTemplateCount())
    )
    val telemetry: StateFlow<VoiceTelemetry> = _telemetry.asStateFlow()

    private val _wakeEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val wakeEvents: SharedFlow<String> = _wakeEvents.asSharedFlow()

    private var speechRecognizer: SpeechRecognizer? = null
    private var audioRecordJob: Job? = null
    private var inactivityTimeoutJob: Job? = null
    private var restartRunnable: Runnable? = null

    private var currentMode: WakeWordMode = WakeWordMode.SPEECH_WAKE
    private var isOnlineMode: Boolean = false
    private var earconEnabled: Boolean = true
    private var followUpSeconds: Int = 10
    private var isPaused: Boolean = true
    private var wakeTriggeredInCurrentSession = false
    private var enrollmentSampleTarget = 0

    fun setServiceRunning(running: Boolean) {
        _telemetry.update { it.copy(isServiceRunning = running) }
    }

    fun updateSettings(
        mode: WakeWordMode,
        isOnline: Boolean,
        earcon: Boolean,
        followUpWindowSec: Int
    ) {
        val modeChanged = currentMode != mode
        currentMode = mode
        isOnlineMode = isOnline
        earconEnabled = earcon
        followUpSeconds = followUpWindowSec.coerceIn(5, 25)
        _telemetry.update { it.copy(wakeWordMode = mode) }
        if (modeChanged && !isPaused &&
            _telemetry.value.listeningState == AssistantListeningState.WAKE_STANDBY
        ) {
            enterWakeStandby()
        }
    }

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startMonitoring() {
        if (!hasRecordAudioPermission()) {
            pauseMonitoring("Microphone permission required, Sir.")
            return
        }
        isPaused = false
        enterWakeStandby()
    }

    fun pauseMonitoring(reason: String = "Microphone monitoring paused") {
        isPaused = true
        stopAllAudioCapture()
        _telemetry.update {
            it.copy(
                listeningState = AssistantListeningState.PAUSED,
                rmsNormalized = 0f,
                spectrumBands = List(16) { 0.05f },
                partialTranscript = "",
                statusDetail = reason
            )
        }
    }

    fun enterWakeStandby() {
        if (isPaused || !hasRecordAudioPermission()) {
            pauseMonitoring()
            return
        }
        inactivityTimeoutJob?.cancel()
        wakeTriggeredInCurrentSession = false
        stopAllAudioCapture()

        val activeMode = if (currentMode == WakeWordMode.ACOUSTIC_VAD) {
            WakeWordMode.ACOUSTIC_VAD
        } else {
            WakeWordMode.SPEECH_WAKE
        }

        _telemetry.update {
            it.copy(
                listeningState = AssistantListeningState.WAKE_STANDBY,
                wakeWordMode = activeMode,
                partialTranscript = "",
                statusDetail = if (activeMode == WakeWordMode.ACOUSTIC_VAD) {
                    if (wakeDetector.getTemplateCount() > 0) {
                        "Local VAD + MFCC Standby • Say \"Hey EDITH\""
                    } else {
                        "Local VAD Standby • Say \"Hey EDITH\""
                    }
                } else {
                    "Listening locally for \"Hey EDITH\""
                }
            )
        }

        if (activeMode == WakeWordMode.ACOUSTIC_VAD) {
            startAudioRecordMonitor(enrolling = false)
        } else {
            startSpeechRecognizerLoop(standbyWakeMode = true)
        }
    }

    fun beginCommandListening(isFollowUp: Boolean = false) {
        if (isPaused || !hasRecordAudioPermission()) return
        stopAllAudioCapture()
        wakeTriggeredInCurrentSession = true

        _telemetry.update {
            it.copy(
                listeningState = AssistantListeningState.COMMAND_LISTENING,
                partialTranscript = "",
                statusDetail = if (isFollowUp) {
                    "Listening for follow-up, Sir..."
                } else {
                    "Listening to your command, Abid Sir..."
                }
            )
        }

        startInactivityTimer()
        startSpeechRecognizerLoop(standbyWakeMode = false)
    }

    fun notifyProcessing(status: String = "Processing request...") {
        inactivityTimeoutJob?.cancel()
        stopAllAudioCapture()
        _telemetry.update {
            it.copy(
                listeningState = AssistantListeningState.PROCESSING,
                statusDetail = status
            )
        }
    }

    fun notifySpeaking(status: String = "Responding...") {
        inactivityTimeoutJob?.cancel()
        stopAllAudioCapture()
        _telemetry.update {
            it.copy(
                listeningState = AssistantListeningState.SPEAKING,
                statusDetail = status
            )
        }
    }

    fun notifyAwaitingConfirmation(promptText: String) {
        if (isPaused || !hasRecordAudioPermission()) {
            _telemetry.update {
                it.copy(
                    listeningState = AssistantListeningState.AWAITING_CONFIRMATION,
                    statusDetail = promptText
                )
            }
            return
        }
        stopAllAudioCapture()
        _telemetry.update {
            it.copy(
                listeningState = AssistantListeningState.AWAITING_CONFIRMATION,
                partialTranscript = "",
                statusDetail = "Say \"Yes / Haan\" or \"No / Cancel\""
            )
        }
        startInactivityTimer(seconds = 14)
        startSpeechRecognizerLoop(standbyWakeMode = false)
    }

    fun startWakeWordEnrollment() {
        if (!hasRecordAudioPermission()) return
        stopAllAudioCapture()
        enrollmentSampleTarget = 3
        wakeDetector.clearTemplates()
        _telemetry.update {
            it.copy(
                listeningState = AssistantListeningState.ENROLLING_WAKE_WORD,
                enrolledTemplatesCount = 0,
                enrollmentProgress = 0,
                statusDetail = "Say \"Hey EDITH\" clearly (Sample 1 of 3)"
            )
        }
        startAudioRecordMonitor(enrolling = true)
    }

    fun clearEnrolledVoiceModel() {
        wakeDetector.clearTemplates()
        _telemetry.update { it.copy(enrolledTemplatesCount = 0, enrollmentProgress = 0) }
    }

    private fun startInactivityTimer(seconds: Int = followUpSeconds) {
        inactivityTimeoutJob?.cancel()
        inactivityTimeoutJob = scope.launch {
            delay(seconds * 1000L)
            if (!isPaused && (
                    _telemetry.value.listeningState == AssistantListeningState.COMMAND_LISTENING ||
                        _telemetry.value.listeningState == AssistantListeningState.AWAITING_CONFIRMATION
                    )
            ) {
                mainHandler.post { enterWakeStandby() }
            }
        }
    }

    private fun startAudioRecordMonitor(enrolling: Boolean) {
        audioRecordJob?.cancel()
        audioRecordJob = scope.launch(Dispatchers.IO) {
            val minBuf = AudioRecord.getMinBufferSize(
                MfccWakeDetector.SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBuf <= 0) {
                mainHandler.post {
                    if (!enrolling) startSpeechRecognizerLoop(standbyWakeMode = true)
                }
                return@launch
            }
            val bufferSize = maxOf(minBuf, MfccWakeDetector.FRAME_SIZE * 4)
            val recorder = try {
                AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    MfccWakeDetector.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferSize
                )
            } catch (e: SecurityException) {
                Log.e(TAG, "AudioRecord permission denied", e)
                null
            } catch (e: Exception) {
                Log.e(TAG, "AudioRecord init failed", e)
                null
            }

            if (recorder == null || recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder?.release()
                mainHandler.post {
                    if (!enrolling) startSpeechRecognizerLoop(standbyWakeMode = true)
                }
                return@launch
            }

            val pcmFrame = ShortArray(MfccWakeDetector.FRAME_SIZE)
            wakeDetector.resetVad()
            try {
                recorder.startRecording()
                while (isActive && !isPaused) {
                    val read = recorder.read(pcmFrame, 0, MfccWakeDetector.FRAME_SIZE)
                    if (read <= 0) continue

                    val analysis = wakeDetector.processFrame(pcmFrame, read)
                    _telemetry.update {
                        it.copy(
                            rmsNormalized = analysis.rmsNormalized,
                            spectrumBands = analysis.spectrumBands
                        )
                    }

                    val utterance = analysis.utteranceCompleted
                    if (utterance != null) {
                        if (enrolling) {
                            val saved = wakeDetector.enrollTemplate(utterance)
                            if (saved) {
                                val count = wakeDetector.getTemplateCount()
                                if (count >= enrollmentSampleTarget) {
                                    _telemetry.update {
                                        it.copy(
                                            enrolledTemplatesCount = count,
                                            enrollmentProgress = 3,
                                            statusDetail = "Voice profile calibrated for Abid Sir"
                                        )
                                    }
                                    mainHandler.post { enterWakeStandby() }
                                    break
                                } else {
                                    _telemetry.update {
                                        it.copy(
                                            enrolledTemplatesCount = count,
                                            enrollmentProgress = count,
                                            statusDetail = "Say \"Hey EDITH\" clearly (Sample ${count + 1} of 3)"
                                        )
                                    }
                                }
                            }
                        } else {
                            // Local MFCC-DTW wake check when templates exist; otherwise verify via SpeechRecognizer
                            if (wakeDetector.getTemplateCount() > 0) {
                                val (matched, distance) = wakeDetector.matchesWakeWord(utterance)
                                Log.d(TAG, "Acoustic DTW distance=$distance matched=$matched")
                                if (matched) {
                                    mainHandler.post {
                                        if (earconEnabled) speechOutput.playWakeChime()
                                        notifyWakeDetected("LOCAL_MFCC_DTW")
                                        beginCommandListening(isFollowUp = false)
                                    }
                                    break
                                }
                            } else {
                                // Speech energy burst detected -> verify "Hey EDITH" cleanly via offline SpeechRecognizer
                                mainHandler.post {
                                    startSpeechRecognizerLoop(standbyWakeMode = true, singlePassCheck = true)
                                }
                                break
                            }
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "AudioRecord loop error", e)
            } finally {
                try {
                    recorder.stop()
                } catch (_: Exception) {
                }
                recorder.release()
            }
        }
    }

    private fun startSpeechRecognizerLoop(
        standbyWakeMode: Boolean,
        singlePassCheck: Boolean = false
    ) {
        mainHandler.post {
            if (isPaused || !hasRecordAudioPermission()) return@post
            destroyRecognizerOnMain()

            val recognizer = createBestSpeechRecognizer()
            if (recognizer == null) {
                _telemetry.update {
                    it.copy(statusDetail = "Speech recognition service unavailable on this device")
                }
                return@post
            }
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    // Ready
                }

                override fun onBeginningOfSpeech() {
                    if (!standbyWakeMode) {
                        inactivityTimeoutJob?.cancel()
                    }
                }

                override fun onRmsChanged(rmsdB: Float) {
                    val norm = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    val timePhase = (System.currentTimeMillis() % 1000L) / 1000f * 6.28f
                    val bands = List(16) { idx ->
                        val wave = (0.55f + 0.45f * sin(timePhase + idx * 0.55f))
                        (0.08f + norm * wave * 0.92f).coerceIn(0.06f, 1f)
                    }
                    _telemetry.update {
                        it.copy(rmsNormalized = norm, spectrumBands = bands)
                    }
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    if (isPaused) return
                    when (_telemetry.value.listeningState) {
                        AssistantListeningState.WAKE_STANDBY -> {
                            if (singlePassCheck && currentMode == WakeWordMode.ACOUSTIC_VAD) {
                                enterWakeStandby()
                            } else {
                                scheduleStandbyRestart(if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 550L else 220L)
                            }
                        }
                        AssistantListeningState.COMMAND_LISTENING,
                        AssistantListeningState.AWAITING_CONFIRMATION -> {
                            if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                                // Keep listening until inactivity timer expires
                                scheduleCommandRestart(250L)
                            } else {
                                enterWakeStandby()
                            }
                        }
                        else -> {}
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isBlank()) return

                    if (standbyWakeMode) {
                        if (!wakeTriggeredInCurrentSession && containsWakePhrase(text)) {
                            wakeTriggeredInCurrentSession = true
                            if (earconEnabled) speechOutput.playWakeChime()
                            notifyWakeDetected("LOCAL_SPEECH_KWS")
                            _telemetry.update {
                                it.copy(
                                    listeningState = AssistantListeningState.COMMAND_LISTENING,
                                    partialTranscript = stripWakePhrase(text),
                                    statusDetail = "Wake phrase detected • Listening, Sir..."
                                )
                            }
                        } else if (wakeTriggeredInCurrentSession) {
                            _telemetry.update {
                                it.copy(partialTranscript = stripWakePhrase(text))
                            }
                        }
                    } else {
                        _telemetry.update { it.copy(partialTranscript = text) }
                    }
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    val state = _telemetry.value.listeningState

                    if (standbyWakeMode) {
                        if (text.isNotBlank() && (wakeTriggeredInCurrentSession || containsWakePhrase(text))) {
                            val command = stripWakePhrase(text)
                            if (command.isBlank()) {
                                if (earconEnabled && !wakeTriggeredInCurrentSession) {
                                    speechOutput.playWakeChime()
                                }
                                if (!wakeTriggeredInCurrentSession) {
                                    notifyWakeDetected("LOCAL_SPEECH_KWS")
                                }
                                beginCommandListening(isFollowUp = false)
                            } else {
                                if (!wakeTriggeredInCurrentSession) {
                                    notifyWakeDetected("LOCAL_SPEECH_KWS")
                                }
                                notifyProcessing("Understood, Sir...")
                                onCommandCaptured(command)
                            }
                        } else if (!isPaused && state == AssistantListeningState.WAKE_STANDBY) {
                            if (singlePassCheck && currentMode == WakeWordMode.ACOUSTIC_VAD) {
                                enterWakeStandby()
                            } else {
                                scheduleStandbyRestart(180L)
                            }
                        }
                    } else {
                        if (text.isNotBlank()) {
                            inactivityTimeoutJob?.cancel()
                            val clean = stripWakePhrase(text).ifBlank { text }
                            notifyProcessing("Analyzing request...")
                            onCommandCaptured(clean)
                        } else if (!isPaused && (state == AssistantListeningState.COMMAND_LISTENING ||
                                state == AssistantListeningState.AWAITING_CONFIRMATION)
                        ) {
                            scheduleCommandRestart(200L)
                        }
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                // Prefer offline recognition in wake standby or when device is offline
                if (standbyWakeMode || !isOnlineMode) {
                    putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
                }
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 2500L)
                putExtra(
                    RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                    if (standbyWakeMode) 1200L else 1700L
                )
            }

            try {
                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(TAG, "startListening failed", e)
                if (!isPaused && standbyWakeMode) {
                    scheduleStandbyRestart(800L)
                }
            }
        }
    }

    private fun createBestSpeechRecognizer(): SpeechRecognizer? {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context) &&
                !isOnlineMode
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            ) {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed creating SpeechRecognizer", e)
            null
        }
    }

    private fun scheduleStandbyRestart(delayMs: Long) {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            if (!isPaused && _telemetry.value.listeningState == AssistantListeningState.WAKE_STANDBY) {
                wakeTriggeredInCurrentSession = false
                startSpeechRecognizerLoop(standbyWakeMode = true)
            }
        }
        restartRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun scheduleCommandRestart(delayMs: Long) {
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable {
            val state = _telemetry.value.listeningState
            if (!isPaused && (state == AssistantListeningState.COMMAND_LISTENING ||
                    state == AssistantListeningState.AWAITING_CONFIRMATION)
            ) {
                startSpeechRecognizerLoop(standbyWakeMode = false)
            }
        }
        restartRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun stopAllAudioCapture() {
        audioRecordJob?.cancel()
        audioRecordJob = null
        restartRunnable?.let { mainHandler.removeCallbacks(it) }
        restartRunnable = null
        mainHandler.post { destroyRecognizerOnMain() }
    }

    private fun destroyRecognizerOnMain() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    fun containsWakePhrase(text: String): Boolean {
        val lower = text.lowercase()
        return WAKE_PHRASES.any { lower.contains(it) }
    }

    fun stripWakePhrase(text: String): String {
        var cleaned = text.trim()
        val regex = Regex("(?i)\\b(hey\\s+edith|hey\\s+edit|hey\\s+adith|hey\\s+edis|ok\\s+edith|a\\s+edith|edith)\\b[,:\\s]*")
        cleaned = regex.replace(cleaned, " ").trim()
        cleaned = cleaned
            .replace("ہیلو ایڈتھ", "")
            .replace("ہائے ایڈتھ", "")
            .replace("ایڈتھ", "")
            .trim()
        return cleaned
    }

    private fun notifyWakeDetected(source: String) {
        _telemetry.update { it.copy(lastWakeDetectedAt = System.currentTimeMillis()) }
        _wakeEvents.tryEmit(source)
    }

    fun shutdown() {
        isPaused = true
        inactivityTimeoutJob?.cancel()
        stopAllAudioCapture()
    }
}
