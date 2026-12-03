package com.example.ai

import com.example.actions.AppLauncherManager
import com.example.actions.ContactLookupManager
import com.example.actions.SystemActionsManager
import com.example.core.ConnectivityObserver
import com.example.data.local.MemoryRepository
import com.example.voice.ContactMatch
import com.example.voice.EdithSpeechEngine
import com.example.voice.PendingConfirmation
import com.example.voice.SpeechOutputManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EdithAssistantCoordinator(
    private val memoryRepository: MemoryRepository,
    private val connectivityObserver: ConnectivityObserver,
    private val appLauncher: AppLauncherManager,
    private val contactLookup: ContactLookupManager,
    private val systemActions: SystemActionsManager,
    private val speechOutput: SpeechOutputManager,
    private val geminiEngine: GeminiAssistantEngine
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    lateinit var speechEngine: EdithSpeechEngine

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _lastErrorMessage = MutableStateFlow<String?>(null)
    val lastErrorMessage: StateFlow<String?> = _lastErrorMessage.asStateFlow()

    fun attachSpeechEngine(engine: EdithSpeechEngine) {
        speechEngine = engine
    }

    fun clearError() {
        _lastErrorMessage.value = null
    }

    fun handleUserCommand(rawText: String) {
        val text = rawText.trim()
        if (text.isBlank()) {
            speechEngine.enterWakeStandby()
            return
        }

        scope.launch {
            _lastErrorMessage.value = null
            val isOnline = connectivityObserver.isOnline.value
            val profile = memoryRepository.getProfile()
            val address = "${profile.preferredName} ${profile.preferredAddress}".trim()

            // 1. Check if we are waiting for confirmation on a Call / WhatsApp / SMS
            val currentPending = _pendingConfirmation.value
            if (currentPending != null) {
                val decision = LocalCommandParser.parseConfirmation(text)
                if (decision == true) {
                    memoryRepository.appendConversation("USER", text, processingMode = "LOCAL")
                    confirmPendingAction()
                    return@launch
                } else if (decision == false) {
                    memoryRepository.appendConversation("USER", text, processingMode = "LOCAL")
                    cancelPendingAction()
                    return@launch
                } else if (currentPending is PendingConfirmation.PhoneCall &&
                    currentPending.alternatives.isNotEmpty()
                ) {
                    // Check if user selected an alternative contact by name or number
                    val matchedAlt = currentPending.alternatives.firstOrNull {
                        text.lowercase().contains(it.displayName.lowercase()) ||
                            text.contains(it.phoneNumber.takeLast(4))
                    }
                    if (matchedAlt != null) {
                        _pendingConfirmation.value = PendingConfirmation.PhoneCall(
                            contactName = matchedAlt.displayName,
                            phoneNumber = matchedAlt.phoneNumber,
                            alternatives = emptyList()
                        )
                        val ask = "Selected ${matchedAlt.displayName} (${matchedAlt.phoneNumber}). Shall I place the call now, $address?"
                        speakAndListen(ask, isOnline, profile.voiceResponseEnabled, awaitConfirmation = true)
                        return@launch
                    }
                }
            }

            val modeLabel = if (isOnline) "ONLINE" else "OFFLINE"
            memoryRepository.appendConversation("USER", text, processingMode = modeLabel)

            // 2. Fast deterministic offline parser handles direct phone controls immediately
            val localIntent = LocalCommandParser.parseLocalIntent(text)
            if (localIntent !is EdithIntent.NeedsCloudOrGeneralReply) {
                executeIntent(
                    intent = localIntent,
                    suggestedReply = null,
                    processingMode = "LOCAL",
                    isOnline = isOnline,
                    voiceEnabled = profile.voiceResponseEnabled,
                    preferredAddress = address,
                    continueListening = true
                )
                return@launch
            }

            // 3. Route complex / conversational / mixed-language queries to Gemini 3.8 Flash when online
            if (isOnline) {
                speechEngine.notifyProcessing("Thinking with Gemini...")
                val memContext = memoryRepository.buildMemoryContextPrompt()
                val recentTurns = memoryRepository.getRecentContextTurns(6)
                val result = geminiEngine.processCommand(text, memContext, recentTurns)

                result.fold(
                    onSuccess = { structured ->
                        executeIntent(
                            intent = structured.intent,
                            suggestedReply = structured.replyText,
                            processingMode = "ONLINE",
                            isOnline = true,
                            voiceEnabled = profile.voiceResponseEnabled,
                            preferredAddress = address,
                            continueListening = structured.shouldContinueListening
                        )
                    },
                    onFailure = { error ->
                        val msg = error.localizedMessage ?: "Gemini request failed."
                        _lastErrorMessage.value = msg
                        val fallbackReply =
                            "I could not reach Gemini right now ($msg), $address. Local phone controls remain ready."
                        memoryRepository.appendConversation("EDITH", fallbackReply, processingMode = "OFFLINE")
                        speakAndListen(fallbackReply, isOnline = false, voiceEnabled = profile.voiceResponseEnabled)
                    }
                )
            } else {
                val offlineReply =
                    "I am currently offline, $address. I can still open apps, toggle flashlight, check time and date, set reminders, read notifications, or prepare calls and messages locally."
                memoryRepository.appendConversation("EDITH", offlineReply, processingMode = "OFFLINE")
                speakAndListen(offlineReply, isOnline = false, voiceEnabled = profile.voiceResponseEnabled)
            }
        }
    }

    private suspend fun executeIntent(
        intent: EdithIntent,
        suggestedReply: String?,
        processingMode: String,
        isOnline: Boolean,
        voiceEnabled: Boolean,
        preferredAddress: String,
        continueListening: Boolean
    ) {
        when (intent) {
            is EdithIntent.OpenApp -> {
                val (ok, msg) = appLauncher.launchAppByQuery(intent.appName)
                val reply = if (ok && !suggestedReply.isNullOrBlank()) suggestedReply else msg
                memoryRepository.appendConversation("EDITH", reply, processingMode = processingMode, actionSummary = "Open App: ${intent.appName}")
                speakAndListen(reply, isOnline, voiceEnabled, followUp = false)
            }

            is EdithIntent.CallContact -> {
                if (!contactLookup.hasContactsPermission()) {
                    val reply = "Please grant Contacts permission in System Config so I can look up ${intent.contactName}, $preferredAddress."
                    memoryRepository.appendConversation("EDITH", reply, processingMode = processingMode)
                    speakAndListen(reply, isOnline, voiceEnabled, followUp = false)
                    return
                }
                val matches = contactLookup.findContacts(intent.contactName)
                if (matches.isEmpty()) {
                    val reply = "I could not find ${intent.contactName} in your contacts, $preferredAddress."
                    memoryRepository.appendConversation("EDITH", reply, processingMode = processingMode)
                    speakAndListen(reply, isOnline, voiceEnabled)
                    return
                }
                val primary = matches.first()
                _pendingConfirmation.value = PendingConfirmation.PhoneCall(
                    contactName = primary.displayName,
                    phoneNumber = primary.phoneNumber,
                    alternatives = if (matches.size > 1) matches else emptyList()
                )
                val reply = if (matches.size > 1) {
                    val names = matches.take(3).joinToString(", ") { "${it.displayName} (${it.phoneNumber})" }
                    "I found multiple matches: $names. Shall I call ${primary.displayName} at ${primary.phoneNumber}, $preferredAddress?"
                } else {
                    "Shall I call ${primary.displayName} at ${primary.phoneNumber}, $preferredAddress?"
                }
                memoryRepository.appendConversation("EDITH", reply, processingMode = processingMode, actionSummary = "Confirm Call")
                speakAndListen(reply, isOnline, voiceEnabled, awaitConfirmation = true)
            }

            is EdithIntent.SendWhatsApp -> {
                val matches = if (contactLookup.hasContactsPermission()) {
                    contactLookup.findContacts(intent.contactName)
                } else {
                    emptyList()
                }
                val primary = matches.firstOrNull()
                _pendingConfirmation.value = PendingConfirmation.WhatsAppMessage(
                    contactName = primary?.displayName ?: intent.contactName,
                    phoneNumber = primary?.phoneNumber,
                    message = intent.message,
                    alternatives = if (matches.size > 1) matches else emptyList()
                )
                val targetLabel = primary?.let { "${it.displayName} (${it.phoneNumber})" } ?: intent.contactName
                val reply = "I prepared your WhatsApp message to $targetLabel: \"${intent.message}\". Shall I open WhatsApp with this message, $preferredAddress?"
                memoryRepository.appendConversation("EDITH", reply, processingMode = processingMode, actionSummary = "Confirm WhatsApp")
                speakAndListen(reply, isOnline, voiceEnabled, awaitConfirmation = true)
            }

            is EdithIntent.SendSms -> {
                if (!contactLookup.hasContactsPermission()) {
                    val reply = "Please allow Contacts permission so I can find ${intent.contactName}'s number for SMS, $preferredAddress."
                    memoryRepository.appendConversation("EDITH", reply, processingMode = processingMode)
                    speakAndListen(reply, isOnline, voiceEnabled)
                    return
                }
                val matches = contactLookup.findContacts(intent.contactName)
                if (matches.isEmpty()) {
                    val reply = "I could not find ${intent.contactName} in your contacts for SMS, $preferredAddress."
                    memoryRepository.appendConversation("EDITH", reply, processingMode = processingMode)
                    speakAndListen(reply, isOnline, voiceEnabled)
                    return
                }
                val primary = matches.first()
                _pendingConfirmation.value = PendingConfirmation.SmsMessage(
                    contactName = primary.displayName,
                    phoneNumber = primary.phoneNumber,
                    message = intent.message,
                    alternatives = if (matches.size > 1) matches else emptyList()
                )
                val reply = "Ready to send SMS to ${primary.displayName} (${primary.phoneNumber}): \"${intent.message}\". Should I send it now, $preferredAddress?"
                memoryRepository.appendConversation("EDITH", reply, processingMode = processingMode, actionSummary = "Confirm SMS")
                speakAndListen(reply, isOnline, voiceEnabled, awaitConfirmation = true)
            }

            is EdithIntent.ToggleFlashlight -> {
                val (_, msg) = systemActions.setFlashlight(intent.enable)
                memoryRepository.appendConversation("EDITH", msg, processingMode = processingMode, actionSummary = "Flashlight")
                speakAndListen(msg, isOnline, voiceEnabled)
            }

            is EdithIntent.OpenSettings -> {
                val (_, msg) = systemActions.openSettingsSection(intent.section)
                memoryRepository.appendConversation("EDITH", msg, processingMode = processingMode, actionSummary = "Settings")
                speakAndListen(msg, isOnline, voiceEnabled, followUp = false)
            }

            is EdithIntent.WebSearch -> {
                val (_, msg) = systemActions.openWebSearch(intent.query)
                memoryRepository.appendConversation("EDITH", msg, processingMode = processingMode, actionSummary = "Web Search")
                speakAndListen(msg, isOnline, voiceEnabled, followUp = false)
            }

            is EdithIntent.CreateReminder -> {
                val triggerAt = System.currentTimeMillis() + intent.delayMinutes * 60_000L
                val id = memoryRepository.addReminder(intent.title, triggerAt)
                val (_, msg) = systemActions.scheduleReminder(id, intent.title, triggerAt)
                memoryRepository.appendConversation("EDITH", msg, processingMode = processingMode, actionSummary = "Reminder Set")
                speakAndListen(msg, isOnline, voiceEnabled)
            }

            EdithIntent.CheckTimeDate -> {
                val msg = systemActions.getCurrentTimeAndDateText()
                memoryRepository.appendConversation("EDITH", msg, processingMode = "LOCAL", actionSummary = "Time & Date")
                speakAndListen(msg, isOnline, voiceEnabled)
            }

            EdithIntent.ReadNotifications -> {
                val (_, msg) = systemActions.readRecentNotifications()
                memoryRepository.appendConversation("EDITH", msg, processingMode = "LOCAL", actionSummary = "Notifications")
                speakAndListen(msg, isOnline, voiceEnabled)
            }

            is EdithIntent.SaveMemory -> {
                memoryRepository.addMemory(intent.category, intent.title, intent.content, userApproved = true)
                val msg = suggestedReply?.takeIf { it.isNotBlank() }
                    ?: "Saved to your personal memory, $preferredAddress: ${intent.content}."
                memoryRepository.appendConversation("EDITH", msg, processingMode = processingMode, actionSummary = "Memory Saved")
                speakAndListen(msg, isOnline, voiceEnabled)
            }

            is EdithIntent.DirectReply -> {
                memoryRepository.appendConversation("EDITH", intent.replyText, processingMode = processingMode)
                speakAndListen(intent.replyText, isOnline, voiceEnabled, followUp = continueListening)
            }

            EdithIntent.NeedsCloudOrGeneralReply -> {}
        }
    }

    fun selectAlternativeContact(match: ContactMatch) {
        val current = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = when (current) {
            is PendingConfirmation.PhoneCall -> current.copy(
                contactName = match.displayName,
                phoneNumber = match.phoneNumber
            )
            is PendingConfirmation.WhatsAppMessage -> current.copy(
                contactName = match.displayName,
                phoneNumber = match.phoneNumber
            )
            is PendingConfirmation.SmsMessage -> current.copy(
                contactName = match.displayName,
                phoneNumber = match.phoneNumber
            )
        }
    }

    fun confirmPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        scope.launch {
            val profile = memoryRepository.getProfile()
            val isOnline = connectivityObserver.isOnline.value
            val (_, msg) = when (pending) {
                is PendingConfirmation.PhoneCall ->
                    systemActions.placePhoneCall(pending.phoneNumber, pending.contactName)
                is PendingConfirmation.WhatsAppMessage ->
                    systemActions.openWhatsAppMessage(pending.phoneNumber, pending.contactName, pending.message)
                is PendingConfirmation.SmsMessage ->
                    systemActions.sendSmsMessage(pending.phoneNumber, pending.contactName, pending.message)
            }
            memoryRepository.appendConversation("EDITH", msg, processingMode = "LOCAL", actionSummary = "Confirmed Action")
            speakAndListen(msg, isOnline, profile.voiceResponseEnabled, followUp = false)
        }
    }

    fun cancelPendingAction() {
        if (_pendingConfirmation.value == null) return
        _pendingConfirmation.value = null
        scope.launch {
            val profile = memoryRepository.getProfile()
            val isOnline = connectivityObserver.isOnline.value
            val msg = "Action cancelled, ${profile.preferredAddress}."
            memoryRepository.appendConversation("EDITH", msg, processingMode = "LOCAL")
            speakAndListen(msg, isOnline, profile.voiceResponseEnabled, followUp = true)
        }
    }

    private fun speakAndListen(
        text: String,
        isOnline: Boolean,
        voiceEnabled: Boolean,
        followUp: Boolean = true,
        awaitConfirmation: Boolean = false
    ) {
        if (::speechEngine.isInitialized) {
            speechEngine.notifySpeaking("EDITH speaking...")
        }
        speechOutput.speak(text, isOnline = isOnline, voiceEnabled = voiceEnabled) {
            if (!::speechEngine.isInitialized) return@speak
            when {
                awaitConfirmation && _pendingConfirmation.value != null ->
                    speechEngine.notifyAwaitingConfirmation("Say Yes or No, Sir")
                followUp ->
                    speechEngine.beginCommandListening(isFollowUp = true)
                else ->
                    speechEngine.enterWakeStandby()
            }
        }
    }
}
