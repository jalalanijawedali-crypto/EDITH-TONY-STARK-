package com.example.core

import android.content.Context
import com.example.actions.AppLauncherManager
import com.example.actions.ContactLookupManager
import com.example.actions.SystemActionsManager
import com.example.ai.EdithAssistantCoordinator
import com.example.ai.GeminiAssistantEngine
import com.example.data.local.EdithDatabase
import com.example.data.local.MemoryRepository
import com.example.voice.EdithSpeechEngine
import com.example.voice.SpeechOutputManager

class EdithContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: EdithDatabase = EdithDatabase.getInstance(appContext)
    val memoryRepository: MemoryRepository = MemoryRepository(database.edithDao())
    val connectivityObserver: ConnectivityObserver = ConnectivityObserver(appContext)
    val appLauncherManager: AppLauncherManager = AppLauncherManager(appContext)
    val contactLookupManager: ContactLookupManager = ContactLookupManager(appContext)
    val systemActionsManager: SystemActionsManager = SystemActionsManager(
        context = appContext,
        appLauncher = appLauncherManager,
        contactLookup = contactLookupManager
    )
    val speechOutputManager: SpeechOutputManager = SpeechOutputManager(appContext)
    val geminiEngine: GeminiAssistantEngine = GeminiAssistantEngine()

    val coordinator: EdithAssistantCoordinator = EdithAssistantCoordinator(
        memoryRepository = memoryRepository,
        connectivityObserver = connectivityObserver,
        appLauncher = appLauncherManager,
        contactLookup = contactLookupManager,
        systemActions = systemActionsManager,
        speechOutput = speechOutputManager,
        geminiEngine = geminiEngine
    )

    val speechEngine: EdithSpeechEngine = EdithSpeechEngine(
        context = appContext,
        speechOutput = speechOutputManager,
        onCommandCaptured = { command ->
            coordinator.handleUserCommand(command)
        }
    ).also { engine ->
        coordinator.attachSpeechEngine(engine)
    }
}
