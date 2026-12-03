package com.example.actions

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class InstalledAppInfo(
    val label: String,
    val packageName: String
)

class AppLauncherManager(private val context: Context) {

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val multilingualAliases = mapOf(
        "whatsapp" to listOf("whatsapp", "whats app", "واٹس ایپ", "واٹساپ", "watsapp"),
        "youtube" to listOf("youtube", "you tube", "یوٹیوب", "yt"),
        "chrome" to listOf("chrome", "google chrome", "کرووم", "کروم", "browser"),
        "camera" to listOf("camera", "کیمرہ", "کیمرا", "cam"),
        "settings" to listOf("settings", "setting", "سیٹنگز", "سیٹنگ"),
        "phone" to listOf("phone", "dialer", "کال", "فون"),
        "messages" to listOf("messages", "sms", "messaging", "میسجز", "ایس ایم ایس"),
        "calculator" to listOf("calculator", "calc", "کیلکولیٹر"),
        "clock" to listOf("clock", "alarm", "گھڑی", "الارم"),
        "gallery" to listOf("gallery", "photos", "گیلری", "فوٹوز"),
        "maps" to listOf("maps", "google maps", "میپس", "نقشہ"),
        "gmail" to listOf("gmail", "email", "mail", "جی میل", "ای میل"),
        "play store" to listOf("play store", "playstore", "پلے اسٹور"),
        "files" to listOf("files", "file manager", "فائلز"),
        "contacts" to listOf("contacts", "کانٹیکٹس")
    )

    init {
        refreshInstalledApps()
    }

    fun refreshInstalledApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_ALL.toLong())
            )
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        val apps = resolved
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isEmpty()) return@mapNotNull null
                InstalledAppInfo(label = label, packageName = pkg)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }

        _installedApps.value = apps
        return apps
    }

    fun isPackageInstalled(packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun launchAppByQuery(rawQuery: String): Pair<Boolean, String> {
        val apps = _installedApps.value.ifEmpty { refreshInstalledApps() }
        val normalizedQuery = normalizeAppQuery(rawQuery)
        if (normalizedQuery.isBlank()) {
            return false to "Please tell me which application to open, Sir."
        }

        // 1. Exact label match
        val exact = apps.firstOrNull { it.label.equals(normalizedQuery, ignoreCase = true) }
        if (exact != null) return launchPackage(exact)

        // 2. Starts-with / contains match
        val partial = apps.firstOrNull {
            it.label.lowercase().contains(normalizedQuery) ||
                normalizedQuery.contains(it.label.lowercase())
        }
        if (partial != null) return launchPackage(partial)

        // 3. Well-known package fallback for WhatsApp / YouTube / Chrome
        val knownPkg = when (normalizedQuery) {
            "whatsapp" -> listOf("com.whatsapp", "com.whatsapp.w4b")
            "youtube" -> listOf("com.google.android.youtube")
            "chrome" -> listOf("com.android.chrome")
            else -> emptyList()
        }
        for (pkg in knownPkg) {
            if (isPackageInstalled(pkg)) {
                return launchPackage(InstalledAppInfo(normalizedQuery.replaceFirstChar { it.uppercase() }, pkg))
            }
        }

        return false to "I could not find \"$rawQuery\" installed on this phone, Sir."
    }

    fun launchPackage(app: InstalledAppInfo): Pair<Boolean, String> {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(app.packageName)
            ?: return false to "${app.label} does not have a launchable screen, Sir."
        return try {
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            context.startActivity(launchIntent)
            true to "Opening ${app.label}, Sir."
        } catch (e: Exception) {
            false to "Unable to open ${app.label}: ${e.localizedMessage ?: "system restriction"}."
        }
    }

    private fun normalizeAppQuery(raw: String): String {
        val lower = raw.trim().lowercase()
        for ((canonical, aliases) in multilingualAliases) {
            if (aliases.any { lower.contains(it) }) {
                return canonical
            }
        }
        return lower
            .replace(Regex("(?i)\\b(open|launch|start|kholo|khol|chala|chalao|karo|app)\\b"), "")
            .trim()
    }
}
