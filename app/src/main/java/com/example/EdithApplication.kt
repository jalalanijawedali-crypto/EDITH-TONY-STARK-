package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.core.EdithContainer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class EdithApplication : Application() {

    companion object {
        const val CHANNEL_SENTINEL = "edith_voice_sentinel"
        const val CHANNEL_REMINDERS = "edith_reminders"
    }

    lateinit var container: EdithContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        // Note: Firebase App Check is intentionally initialized in MainActivity.onCreate(intent)
        // so launch intent debug tokens are preserved.
        createNotificationChannels()
        container = EdithContainer(this)
        appScope.launch {
            container.memoryRepository.ensureSeeded()
        }
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return

            val sentinelChannel = NotificationChannel(
                CHANNEL_SENTINEL,
                getString(R.string.service_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.service_channel_desc)
                setShowBadge(false)
            }

            val reminderChannel = NotificationChannel(
                CHANNEL_REMINDERS,
                getString(R.string.reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = getString(R.string.reminder_channel_desc)
            }

            manager.createNotificationChannel(sentinelChannel)
            manager.createNotificationChannel(reminderChannel)
        }
    }
}
