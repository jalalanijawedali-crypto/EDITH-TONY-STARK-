package com.example.actions

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.net.Uri
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.telephony.SmsManager
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.service.EdithNotificationListenerService
import com.example.service.ReminderReceiver
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SystemActionsManager(
    private val context: Context,
    private val appLauncher: AppLauncherManager,
    private val contactLookup: ContactLookupManager
) {
    private val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager

    private val _isFlashlightOn = MutableStateFlow(false)
    val isFlashlightOn: StateFlow<Boolean> = _isFlashlightOn.asStateFlow()

    private val _smsStatusEvent = MutableStateFlow<String?>(null)
    val smsStatusEvent: StateFlow<String?> = _smsStatusEvent.asStateFlow()

    private var torchCameraId: String? = null

    init {
        findTorchCameraId()
        try {
            cameraManager?.registerTorchCallback(
                object : CameraManager.TorchCallback() {
                    override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
                        if (cameraId == torchCameraId) {
                            _isFlashlightOn.value = enabled
                        }
                    }
                },
                null
            )
        } catch (_: Exception) {
        }
    }

    private fun findTorchCameraId() {
        val mgr = cameraManager ?: return
        try {
            for (id in mgr.cameraIdList) {
                val chars = mgr.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val lens = chars.get(CameraCharacteristics.LENS_FACING)
                if (hasFlash && lens == CameraCharacteristics.LENS_FACING_BACK) {
                    torchCameraId = id
                    return
                }
            }
            torchCameraId = mgr.cameraIdList.firstOrNull { id ->
                mgr.getCameraCharacteristics(id).get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (_: Exception) {
        }
    }

    fun setFlashlight(enable: Boolean?): Pair<Boolean, String> {
        val mgr = cameraManager ?: return false to "Flashlight hardware is unavailable on this device, Sir."
        if (torchCameraId == null) findTorchCameraId()
        val id = torchCameraId ?: return false to "No camera flash detected on this phone, Sir."
        val targetState = enable ?: !_isFlashlightOn.value
        return try {
            mgr.setTorchMode(id, targetState)
            _isFlashlightOn.value = targetState
            true to if (targetState) "Flashlight turned on, Sir." else "Flashlight turned off, Sir."
        } catch (e: Exception) {
            false to "Could not control flashlight: ${e.localizedMessage ?: "camera in use"}."
        }
    }

    fun placePhoneCall(phoneNumber: String, contactName: String): Pair<Boolean, String> {
        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val uri = Uri.parse("tel:${Uri.encode(phoneNumber)}")
        return try {
            if (hasCallPerm) {
                val intent = Intent(Intent.ACTION_CALL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true to "Calling $contactName at $phoneNumber, Sir."
            } else {
                val intent = Intent(Intent.ACTION_DIAL, uri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true to "Call permission is not granted yet, so I opened the dialer with $contactName's number, Sir."
            }
        } catch (e: Exception) {
            false to "Unable to place call: ${e.localizedMessage ?: "call intent failed"}."
        }
    }

    fun openWhatsAppMessage(phoneNumber: String?, contactName: String, message: String): Pair<Boolean, String> {
        val hasWhatsApp = appLauncher.isPackageInstalled("com.whatsapp") ||
            appLauncher.isPackageInstalled("com.whatsapp.w4b")
        if (!hasWhatsApp) {
            return false to "WhatsApp is not installed on this device, Sir."
        }
        val targetPkg = if (appLauncher.isPackageInstalled("com.whatsapp")) {
            "com.whatsapp"
        } else {
            "com.whatsapp.w4b"
        }

        return try {
            if (!phoneNumber.isNullOrBlank()) {
                val formattedPhone = contactLookup.normalizePhoneForWhatsApp(phoneNumber)
                val encodedText = URLEncoder.encode(message, "UTF-8")
                val url = "https://api.whatsapp.com/send?phone=$formattedPhone&text=$encodedText"
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                    setPackage(targetPkg)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true to "I have prepared your WhatsApp message for $contactName in WhatsApp, Sir. Please tap send to deliver it."
            } else {
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    setPackage(targetPkg)
                    putExtra(Intent.EXTRA_TEXT, message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true to "WhatsApp is open with your message ready, Sir. Please select $contactName and tap send."
            }
        } catch (e: Exception) {
            false to "Unable to open WhatsApp chat: ${e.localizedMessage ?: "intent error"}."
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    fun sendSmsMessage(phoneNumber: String, contactName: String, message: String): Pair<Boolean, String> {
        val hasSmsPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.SEND_SMS
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasSmsPerm) {
            return try {
                val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:${Uri.encode(phoneNumber)}")).apply {
                    putExtra("sms_body", message)
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                true to "SMS permission is not granted, so I opened your Messages app ready to send to $contactName, Sir."
            } catch (e: Exception) {
                false to "Unable to open SMS composer: ${e.localizedMessage}."
            }
        }

        return try {
            val actionSent = "${context.packageName}.SMS_SENT_${System.currentTimeMillis()}"
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(ctx: Context?, intent: Intent?) {
                    val statusMsg = when (resultCode) {
                        Activity.RESULT_OK -> "SMS sent to $contactName ($phoneNumber)."
                        SmsManager.RESULT_ERROR_NO_SERVICE -> "SMS failed: no cellular service."
                        SmsManager.RESULT_ERROR_RADIO_OFF -> "SMS failed: airplane mode or radio off."
                        else -> "SMS could not be sent (code $resultCode)."
                    }
                    _smsStatusEvent.value = statusMsg
                    try {
                        context.unregisterReceiver(this)
                    } catch (_: Exception) {
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.registerReceiver(receiver, IntentFilter(actionSent), Context.RECEIVER_NOT_EXPORTED)
            } else {
                context.registerReceiver(receiver, IntentFilter(actionSent))
            }

            val sentIntent = PendingIntent.getBroadcast(
                context,
                (System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
                Intent(actionSent).setPackage(context.packageName),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val smsManager = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            }

            val parts = smsManager.divideMessage(message)
            if (parts.size > 1) {
                val sentIntents = ArrayList<PendingIntent>(parts.size).apply {
                    repeat(parts.size) { add(sentIntent) }
                }
                smsManager.sendMultipartTextMessage(phoneNumber, null, parts, sentIntents, null)
            } else {
                smsManager.sendTextMessage(phoneNumber, null, message, sentIntent, null)
            }
            true to "Dispatching SMS to $contactName at $phoneNumber, Sir. Carrier confirmation pending."
        } catch (e: Exception) {
            false to "Failed to send SMS: ${e.localizedMessage ?: "telephony unavailable"}."
        }
    }

    fun openSettingsSection(section: String): Pair<Boolean, String> {
        val action = when (section.lowercase()) {
            "wifi", "wi-fi", "internet" -> Settings.ACTION_WIFI_SETTINGS
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "display", "brightness" -> Settings.ACTION_DISPLAY_SETTINGS
            "sound", "volume" -> Settings.ACTION_SOUND_SETTINGS
            "battery" -> Settings.ACTION_BATTERY_SAVER_SETTINGS
            "notifications" -> Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS
            else -> Settings.ACTION_SETTINGS
        }
        return try {
            val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true to "Opening ${section.ifBlank { "phone" }} settings, Sir."
        } catch (e: Exception) {
            false to "Unable to open settings: ${e.localizedMessage}."
        }
    }

    fun openWebSearch(query: String): Pair<Boolean, String> {
        return try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val intent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.google.com/search?q=$encoded")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true to "Searching the web for \"$query\", Sir."
        } catch (e: Exception) {
            false to "Could not open browser for web search: ${e.localizedMessage}."
        }
    }

    fun scheduleReminder(reminderId: Long, title: String, triggerAtMillis: Long): Pair<Boolean, String> {
        return try {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ReminderReceiver::class.java).apply {
                putExtra(ReminderReceiver.EXTRA_REMINDER_ID, reminderId)
                putExtra(ReminderReceiver.EXTRA_REMINDER_TITLE, title)
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                reminderId.toInt(),
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
            val timeStr = SimpleDateFormat("h:mm a, MMM d", Locale.getDefault()).format(Date(triggerAtMillis))
            true to "Reminder set: \"$title\" at $timeStr, Abid Sir."
        } catch (e: Exception) {
            false to "Saved reminder locally, though system alarm scheduling encountered an issue: ${e.localizedMessage}."
        }
    }

    fun setSystemAlarm(hour: Int, minute: Int, label: String): Pair<Boolean, String> {
        return try {
            val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
                putExtra(AlarmClock.EXTRA_HOUR, hour)
                putExtra(AlarmClock.EXTRA_MINUTES, minute)
                putExtra(AlarmClock.EXTRA_MESSAGE, label)
                putExtra(AlarmClock.EXTRA_SKIP_UI, false)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true to "Opening Clock to confirm your alarm for $hour:${minute.toString().padStart(2, '0')}, Sir."
        } catch (e: Exception) {
            false to "Unable to open Clock alarm screen: ${e.localizedMessage}."
        }
    }

    fun isNotificationListenerEnabled(): Boolean {
        return NotificationManagerCompat.getEnabledListenerPackages(context)
            .contains(context.packageName)
    }

    fun readRecentNotifications(): Pair<Boolean, String> {
        if (!isNotificationListenerEnabled()) {
            return false to "Notification access is not enabled yet, Sir. Please enable EDITH Notification Reader in System Config so I can read your notifications with your permission."
        }
        val items = EdithNotificationListenerService.getRecentNotifications()
        if (items.isEmpty()) {
            return true to "You have no recent unread notifications right now, Abid Sir."
        }
        val summary = items.take(4).joinToString(" ") { item ->
            "${item.appName}: ${item.title}${if (item.body.isNotBlank()) " — ${item.body}" else ""}."
        }
        return true to "Here are your recent notifications, Sir: $summary"
    }

    fun getCurrentTimeAndDateText(): String {
        val now = Date()
        val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
        val dateStr = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(now)
        return "It is $timeStr on $dateStr, Abid Sir."
    }

    fun openBatteryOptimizationSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun openNotificationListenerSettings(): Boolean {
        return try {
            val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }
}
