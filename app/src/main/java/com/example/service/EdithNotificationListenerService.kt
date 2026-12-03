package com.example.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import java.util.concurrent.CopyOnWriteArrayList

data class NotificationDigest(
    val key: String,
    val appName: String,
    val title: String,
    val body: String,
    val postedAt: Long
)

class EdithNotificationListenerService : NotificationListenerService() {

    companion object {
        private val recentBuffer = CopyOnWriteArrayList<NotificationDigest>()

        fun getRecentNotifications(): List<NotificationDigest> = recentBuffer.toList()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val item = sbn ?: return
        if (item.packageName == packageName || item.isOngoing) return
        val extras = item.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
        val body = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        if (title.isBlank() && body.isBlank()) return

        val appLabel = try {
            val ai = packageManager.getApplicationInfo(item.packageName, 0)
            packageManager.getApplicationLabel(ai).toString()
        } catch (_: Exception) {
            item.packageName
        }

        recentBuffer.removeAll { it.key == item.key }
        recentBuffer.add(
            0,
            NotificationDigest(
                key = item.key,
                appName = appLabel,
                title = title.ifBlank { appLabel },
                body = body,
                postedAt = item.postTime
            )
        )
        while (recentBuffer.size > 15) {
            recentBuffer.removeAt(recentBuffer.size - 1)
        }
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        val key = sbn?.key ?: return
        recentBuffer.removeAll { it.key == key }
    }
}
