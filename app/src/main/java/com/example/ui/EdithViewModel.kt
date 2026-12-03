package com.example.ui

import android.Manifest
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.EdithApplication
import com.example.actions.InstalledAppInfo
import com.example.data.local.ConversationEntity
import com.example.data.local.MemoryEntity
import com.example.data.local.ReminderEntity
import com.example.data.local.UserProfileEntity
import com.example.service.EdithAssistantService
import com.example.voice.ContactMatch
import com.example.voice.PendingConfirmation
import com.example.voice.VoiceTelemetry
import com.example.voice.WakeWordMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PermissionStatusSnapshot(
    val hasMic: Boolean = false,
    val hasNotifications: Boolean = true,
    val hasContacts: Boolean = false,
    val hasCallPhone: Boolean = false,
    val hasSendSms: Boolean = false,
    val hasNotificationListener: Boolean = false,
    val isIgnoringBatteryOptimizations: Boolean = false
)

class EdithViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as EdithApplication).container
    private val memoryRepository = container.memoryRepository
    private val speechEngine = container.speechEngine
    private val speechOutput = container.speechOutputManager
    private val coordinator = container.coordinator
    private val appLauncher = container.appLauncherManager
    private val systemActions = container.systemActionsManager

    val telemetry: StateFlow<VoiceTelemetry> = speechEngine.telemetry
    val isOnline: StateFlow<Boolean> = container.connectivityObserver.isOnline
    val pendingConfirmation: StateFlow<PendingConfirmation?> = coordinator.pendingConfirmation
    val lastErrorMessage: StateFlow<String?> = coordinator.lastErrorMessage
    val isFlashlightOn: StateFlow<Boolean> = systemActions.isFlashlightOn
    val smsStatusEvent: StateFlow<String?> = systemActions.smsStatusEvent
    val selectedVoiceLabel: StateFlow<String> = speechOutput.selectedVoiceLabel
    val installedApps: StateFlow<List<InstalledAppInfo>> = appLauncher.installedApps

    val profile: StateFlow<UserProfileEntity> = memoryRepository.profile
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), UserProfileEntity())

    val memories: StateFlow<List<MemoryEntity>> = memoryRepository.memories
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val conversations: StateFlow<List<ConversationEntity>> = memoryRepository.recentConversations
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val reminders: StateFlow<List<ReminderEntity>> = memoryRepository.reminders
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _permissions = MutableStateFlow(PermissionStatusSnapshot())
    val permissions: StateFlow<PermissionStatusSnapshot> = _permissions.asStateFlow()

    init {
        refreshSystemStatus()
        viewModelScope.launch {
            memoryRepository.ensureSeeded()
        }
    }

    fun refreshSystemStatus() {
        val ctx = getApplication<Application>()
        val hasMic = isGranted(ctx, Manifest.permission.RECORD_AUDIO)
        val hasPostNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            isGranted(ctx, Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true
        }
        val powerMgr = ctx.getSystemService(Context.POWER_SERVICE) as? PowerManager
        val batteryUnrestricted = powerMgr?.isIgnoringBatteryOptimizations(ctx.packageName) ?: false

        _permissions.value = PermissionStatusSnapshot(
            hasMic = hasMic,
            hasNotifications = hasPostNotif,
            hasContacts = isGranted(ctx, Manifest.permission.READ_CONTACTS),
            hasCallPhone = isGranted(ctx, Manifest.permission.CALL_PHONE),
            hasSendSms = isGranted(ctx, Manifest.permission.SEND_SMS),
            hasNotificationListener = systemActions.isNotificationListenerEnabled(),
            isIgnoringBatteryOptimizations = batteryUnrestricted
        )
        appLauncher.refreshInstalledApps()
    }

    private fun isGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    }

    fun ensureServiceStartedIfPermitted() {
        refreshSystemStatus()
        if (_permissions.value.hasMic && !telemetry.value.isServiceRunning) {
            EdithAssistantService.start(getApplication())
        }
    }

    fun toggleListening() {
        val ctx = getApplication<Application>()
        refreshSystemStatus()
        if (!_permissions.value.hasMic) return

        val running = telemetry.value.isServiceRunning
        val isPaused = telemetry.value.listeningState == com.example.voice.AssistantListeningState.PAUSED
        if (!running) {
            EdithAssistantService.start(ctx)
        } else if (isPaused) {
            EdithAssistantService.sendAction(ctx, EdithAssistantService.ACTION_RESUME)
        } else {
            EdithAssistantService.sendAction(ctx, EdithAssistantService.ACTION_PAUSE)
        }
    }

    fun stopBackgroundService() {
        val ctx = getApplication<Application>()
        if (telemetry.value.isServiceRunning) {
            EdithAssistantService.sendAction(ctx, EdithAssistantService.ACTION_STOP)
        } else {
            speechEngine.pauseMonitoring("Stopped")
        }
    }

    fun submitTypedCommand(text: String) {
        if (text.isBlank()) return
        coordinator.handleUserCommand(text)
    }

    fun confirmPending() = coordinator.confirmPendingAction()
    fun cancelPending() = coordinator.cancelPendingAction()
    fun selectAlternativeContact(match: ContactMatch) = coordinator.selectAlternativeContact(match)
    fun dismissError() = coordinator.clearError()

    fun toggleFlashlight() {
        systemActions.setFlashlight(null)
    }

    fun launchInstalledApp(app: InstalledAppInfo) {
        appLauncher.launchPackage(app)
    }

    fun openNotificationListenerSettings() {
        systemActions.openNotificationListenerSettings()
    }

    fun openBatterySettings() {
        systemActions.openBatteryOptimizationSettings()
    }

    fun startWakeWordEnrollment() {
        if (!_permissions.value.hasMic) return
        if (!telemetry.value.isServiceRunning) {
            EdithAssistantService.start(getApplication())
        }
        speechEngine.startWakeWordEnrollment()
    }

    fun clearEnrolledWakeModel() {
        speechEngine.clearEnrolledVoiceModel()
    }

    fun testFemaleVoice() {
        val prof = profile.value
        val online = isOnline.value
        speechOutput.speak(
            text = "Systems online, ${prof.preferredName} ${prof.preferredAddress}. EDITH voice calibration is active and ready.",
            isOnline = online,
            voiceEnabled = true
        )
    }

    fun updateProfile(
        preferredName: String,
        preferredAddress: String,
        preferredLanguage: String,
        wakeWordMode: WakeWordMode,
        followUpTimeoutSec: Int,
        voiceResponseEnabled: Boolean,
        earconEnabled: Boolean,
        lowRamMode: Boolean
    ) {
        viewModelScope.launch {
            memoryRepository.saveProfile(
                UserProfileEntity(
                    id = 1,
                    preferredName = preferredName.trim().ifBlank { "Abid" },
                    preferredAddress = preferredAddress.trim().ifBlank { "Sir" },
                    preferredLanguage = preferredLanguage,
                    wakeWordMode = wakeWordMode.storageValue,
                    followUpTimeoutSec = followUpTimeoutSec,
                    voiceResponseEnabled = voiceResponseEnabled,
                    earconEnabled = earconEnabled,
                    lowRamMode = lowRamMode
                )
            )
        }
    }

    fun addMemory(category: String, title: String, content: String) {
        viewModelScope.launch {
            memoryRepository.addMemory(category, title, content, userApproved = true)
        }
    }

    fun updateMemory(memory: MemoryEntity) {
        viewModelScope.launch {
            memoryRepository.updateMemory(memory)
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            memoryRepository.deleteMemory(id)
        }
    }

    fun toggleReminder(id: Long, completed: Boolean) {
        viewModelScope.launch {
            memoryRepository.toggleReminder(id, completed)
        }
    }

    fun deleteReminder(id: Long) {
        viewModelScope.launch {
            memoryRepository.deleteReminder(id)
        }
    }

    fun clearConversationHistory() {
        viewModelScope.launch {
            memoryRepository.clearConversationHistory()
        }
    }

    companion object {
        fun factory(application: Application): ViewModelProvider.Factory =
            object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T {
                    return EdithViewModel(application) as T
                }
            }
    }
}
