package com.example.service

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.EdithApplication
import com.example.MainActivity
import com.example.R
import com.example.voice.AssistantListeningState
import com.example.voice.WakeWordMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class EdithAssistantService : Service() {

    companion object {
        private const val TAG = "EdithAssistantService"
        private const val NOTIFICATION_ID = 7001
        const val ACTION_START = "com.example.action.START_SENTINEL"
        const val ACTION_PAUSE = "com.example.action.PAUSE_SENTINEL"
        const val ACTION_RESUME = "com.example.action.RESUME_SENTINEL"
        const val ACTION_STOP = "com.example.action.STOP_SENTINEL"
        const val EXTRA_WAKE_TRIGGERED = "com.example.extra.WAKE_TRIGGERED"
        const val EXTRA_WAKE_SOURCE = "com.example.extra.WAKE_SOURCE"

        fun start(context: Context) {
            val intent = Intent(context, EdithAssistantService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.startService(intent)
            }
        }

        fun sendAction(context: Context, action: String) {
            val intent = Intent(context, EdithAssistantService::class.java).apply {
                this.action = action
            }
            context.startService(intent)
        }
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()
        val container = (application as EdithApplication).container
        container.speechEngine.setServiceRunning(true)

        // Keep speech engine synced with Room settings and live connectivity
        serviceScope.launch {
            combine(
                container.memoryRepository.profile,
                container.connectivityObserver.isOnline
            ) { profile, isOnline ->
                profile to isOnline
            }.collect { (profile, isOnline) ->
                container.speechEngine.updateSettings(
                    mode = WakeWordMode.fromStorage(profile.wakeWordMode),
                    isOnline = isOnline,
                    earcon = profile.earconEnabled,
                    followUpWindowSec = profile.followUpTimeoutSec
                )
            }
        }

        // Update notification text dynamically when listening state changes
        serviceScope.launch {
            container.speechEngine.telemetry.collect { telemetry ->
                val isPaused = telemetry.listeningState == AssistantListeningState.PAUSED
                val manager = getSystemService(NotificationManager::class.java)
                manager?.notify(NOTIFICATION_ID, buildNotification(isPaused, telemetry.statusDetail))
            }
        }

        // Trigger MainActivity when local keyword spotter detects "Hey EDITH"
        serviceScope.launch {
            container.speechEngine.wakeEvents.collect { source ->
                triggerMainActivityOnWake(source)
            }
        }
    }

    private fun triggerMainActivityOnWake(source: String) {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
            putExtra(EXTRA_WAKE_TRIGGERED, true)
            putExtra(EXTRA_WAKE_SOURCE, source)
        }
        try {
            startActivity(launchIntent)
            Log.d(TAG, "Triggered MainActivity from wake-word source=$source")
        } catch (e: Exception) {
            Log.w(TAG, "Background activity launch deferred by OS; updating notification", e)
            val manager = getSystemService(NotificationManager::class.java)
            manager?.notify(
                NOTIFICATION_ID,
                buildNotification(paused = false, detail = "Hey EDITH detected — tap to open HUD")
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val container = (application as EdithApplication).container
        val hasMic = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasMic) {
            stopSelf()
            return START_NOT_STICKY
        }

        val action = intent?.action ?: ACTION_START
        val startPaused = action == ACTION_PAUSE
        val notification = buildNotification(
            paused = startPaused,
            detail = if (startPaused) getString(R.string.service_paused_body) else getString(R.string.service_listening_body)
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        when (action) {
            ACTION_PAUSE -> container.speechEngine.pauseMonitoring("Paused by Abid Sir")
            ACTION_RESUME, ACTION_START -> container.speechEngine.startMonitoring()
            ACTION_STOP -> {
                container.speechEngine.pauseMonitoring("Voice sentinel stopped")
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        val container = (application as EdithApplication).container
        container.speechEngine.pauseMonitoring("Service stopped")
        container.speechEngine.setServiceRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(paused: Boolean, detail: String): Notification {
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleActionIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, EdithAssistantService::class.java).apply {
                action = if (paused) ACTION_RESUME else ACTION_PAUSE
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, EdithAssistantService::class.java).apply {
                action = ACTION_STOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (paused) {
            getString(R.string.service_paused_title)
        } else {
            getString(R.string.service_listening_title)
        }

        return NotificationCompat.Builder(this, EdithApplication.CHANNEL_SENTINEL)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(detail)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openAppIntent)
            .addAction(
                0,
                if (paused) getString(R.string.action_resume) else getString(R.string.action_pause),
                toggleActionIntent
            )
            .addAction(0, getString(R.string.action_stop), stopIntent)
            .build()
    }
}
