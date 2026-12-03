package com.example.ai

/**
 * Deterministic, ultra-fast offline NLU parser supporting English, Roman Urdu, Urdu script,
 * and mixed-language commands for Infinix Smart 7 HD.
 */
object LocalCommandParser {

    private val affirmativeWords = setOf(
        "yes", "yeah", "yep", "sure", "ok", "okay", "confirm", "send", "call",
        "haan", "han", "ji", "ji haan", "bilkul", "kar do", "bhej do", "mila do",
        "ہاں", "جی", "جی ہاں", "بھیج دو", "کر دو", "ٹھیک ہے"
    )

    private val negativeWords = setOf(
        "no", "nope", "cancel", "stop", "don't", "dont", "abort", "never mind",
        "nahi", "na", "mat", "rehne do", "band karo", "cancel karo",
        "نہیں", "مت", "رہنے دو", "کینسل"
    )

    fun parseConfirmation(raw: String): Boolean? {
        val lower = raw.trim().lowercase()
        if (lower.isBlank()) return null
        if (negativeWords.any { lower == it || lower.contains(" $it") || lower.startsWith("$it ") }) {
            return false
        }
        if (affirmativeWords.any { lower == it || lower.contains(" $it") || lower.startsWith("$it ") }) {
            return true
        }
        return null
    }

    fun parseLocalIntent(rawInput: String): EdithIntent {
        val text = rawInput.trim()
        val lower = text.lowercase()

        // 1. WhatsApp message (including compound "WhatsApp kholo aur Ali ko message bhejo...")
        if (lower.contains("whatsapp") || text.contains("واٹس ایپ")) {
            val messageIntent = extractWhatsAppCommand(text)
            if (messageIntent != null) return messageIntent
            if (lower.contains("kholo") || lower.contains("open") || lower.contains("launch") || text.contains("کھولو")) {
                return EdithIntent.OpenApp("WhatsApp")
            }
        }

        // 2. SMS message
        if (lower.contains("sms") || lower.contains("text message") ||
            lower.contains("message bhejo") || lower.contains("msg bhejo") ||
            text.contains("میسج") || text.contains("ایس ایم ایس")
        ) {
            val smsIntent = extractSmsCommand(text)
            if (smsIntent != null) return smsIntent
        }

        // 3. Phone Call
        if (lower.contains("call") || lower.contains("dial") ||
            lower.contains("phone mila") || lower.contains("call karo") ||
            lower.contains("call mila") || text.contains("کال")
        ) {
            val contact = extractCallTarget(text)
            if (!contact.isNullOrBlank()) {
                return EdithIntent.CallContact(contact)
            }
        }

        // 4. Flashlight / Torch
        if (lower.contains("flashlight") || lower.contains("torch") ||
            lower.contains("flash light") || text.contains("ٹارچ") || text.contains("فلیش")
        ) {
            val enable = when {
                lower.contains("off") || lower.contains("band") || lower.contains("close") || text.contains("بند") -> false
                lower.contains("on") || lower.contains("chala") || lower.contains("open") || lower.contains("khol") || text.contains("آن") || text.contains("جلا") -> true
                else -> null
            }
            return EdithIntent.ToggleFlashlight(enable)
        }

        // 5. Time & Date
        if (lower.contains("time") || lower.contains("date") || lower.contains("waqt") ||
            lower.contains("tareekh") || lower.contains("bajay") || lower.contains("baje") ||
            text.contains("ٹائم") || text.contains("وقت") || text.contains("تاریخ")
        ) {
            if (!lower.contains("remind") && !lower.contains("yaad") && !lower.contains("alarm")) {
                return EdithIntent.CheckTimeDate
            }
        }

        // 6. Read Notifications
        if (lower.contains("notification") || lower.contains("notifications") ||
            text.contains("نوٹیفکیشن")
        ) {
            return EdithIntent.ReadNotifications
        }

        // 7. Settings
        if (lower.contains("settings") || lower.contains("setting") ||
            lower.contains("wifi") || lower.contains("bluetooth") ||
            text.contains("سیٹنگ")
        ) {
            val section = when {
                lower.contains("wifi") || lower.contains("wi-fi") -> "wifi"
                lower.contains("bluetooth") -> "bluetooth"
                lower.contains("display") || lower.contains("brightness") -> "display"
                lower.contains("sound") || lower.contains("volume") -> "sound"
                lower.contains("battery") -> "battery"
                else -> "general"
            }
            return EdithIntent.OpenSettings(section)
        }

        // 8. Remember / Memory save
        if (lower.startsWith("remember ") || lower.contains("yaad rakh") ||
            lower.contains("save memory") || text.contains("یاد رکھنا")
        ) {
            val fact = text
                .replace(Regex("(?i)^(please\\s+)?(remember(\\s+that)?|yaad\\s+rakh(na|o)?(\\s+ke)?|save\\s+memory)\\s*"), "")
                .replace("یاد رکھنا کہ", "")
                .replace("یاد رکھنا", "")
                .trim()
            if (fact.isNotBlank()) {
                return EdithIntent.SaveMemory(
                    category = "FACT",
                    title = "Voice Note",
                    content = fact
                )
            }
        }

        // 9. Reminders
        if (lower.contains("remind me") || lower.contains("reminder") ||
            lower.contains("yaad dila") || text.contains("یاد دلانا")
        ) {
            val delayMin = extractMinutes(lower) ?: 10
            val title = text
                .replace(Regex("(?i)(remind me( to| about)?|set (a )?reminder( for| to)?|mujhe|yaad dila(na|o)( ke)?|in \\d+ (min|minute|minutes|hour|hours)|\\d+ (min|minute|minutes) baad)"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "Scheduled reminder" }
            return EdithIntent.CreateReminder(title = title, delayMinutes = delayMin)
        }

        // 10. Web Search
        if (lower.startsWith("search ") || lower.contains("google ") ||
            lower.contains("search on web") || lower.contains("internet par dhoond")
        ) {
            val query = text
                .replace(Regex("(?i)(search( on)?( google| the web| web)?( for)?|google|internet par dhoondo)\\s*"), "")
                .trim()
            if (query.isNotBlank()) {
                return EdithIntent.WebSearch(query)
            }
        }

        // 11. Open Application
        if (lower.startsWith("open ") || lower.startsWith("launch ") ||
            lower.contains("kholo") || lower.contains("khol do") ||
            lower.contains("chalao") || text.contains("کھولو")
        ) {
            val appName = text
                .replace(Regex("(?i)\\b(please|edith|open|launch|start|app|kholo|khol|do|chalao|karo)\\b"), " ")
                .replace("کھولو", "")
                .replace(Regex("\\s+"), " ")
                .trim()
            if (appName.isNotBlank()) {
                return EdithIntent.OpenApp(appName)
            }
        }

        return EdithIntent.NeedsCloudOrGeneralReply
    }

    private fun extractWhatsAppCommand(text: String): EdithIntent.SendWhatsApp? {
        // Pattern: "Ali ko WhatsApp par message bhejo ke main ghar aa raha hoon"
        val romanUrduPattern = Regex(
            "(?i)(?:whatsapp\\s+kholo\\s+aur\\s+)?([\\p{L}0-9 ._-]+?)\\s+ko\\s+(?:whatsapp\\s+(?:par|pe|per)\\s+)?(?:message|msg)\\s+(?:bhejo|send\\s+karo|karo)(?:\\s+(?:ke|kay|ki|that)\\s+(.+))?"
        )
        romanUrduPattern.find(text)?.let { m ->
            val contact = cleanContact(m.groupValues[1])
            val body = m.groupValues.getOrNull(2)?.trim().orEmpty()
            if (contact.isNotBlank() && body.isNotBlank()) {
                return EdithIntent.SendWhatsApp(contact, body)
            }
        }

        // Pattern: "Send WhatsApp message to Ali saying I am on my way"
        val englishPattern = Regex(
            "(?i)(?:send\\s+(?:a\\s+)?whatsapp\\s+(?:message\\s+)?to|whatsapp)\\s+([\\p{L}0-9 ._-]+?)\\s+(?:saying|that|message|:)\\s+(.+)"
        )
        englishPattern.find(text)?.let { m ->
            val contact = cleanContact(m.groupValues[1])
            val body = m.groupValues[2].trim()
            if (contact.isNotBlank() && body.isNotBlank()) {
                return EdithIntent.SendWhatsApp(contact, body)
            }
        }

        // Pattern: "WhatsApp Ali Hello"
        val compactPattern = Regex(
            "(?i)(?:message|msg)\\s+([\\p{L}0-9 ._-]+?)\\s+(?:on\\s+whatsapp\\s+)?(?:saying|that|ke)\\s+(.+)"
        )
        compactPattern.find(text)?.let { m ->
            val contact = cleanContact(m.groupValues[1])
            val body = m.groupValues[2].trim()
            if (contact.isNotBlank() && body.isNotBlank()) {
                return EdithIntent.SendWhatsApp(contact, body)
            }
        }

        return null
    }

    private fun extractSmsCommand(text: String): EdithIntent.SendSms? {
        val romanPattern = Regex(
            "(?i)([\\p{L}0-9 ._-]+?)\\s+ko\\s+(?:sms|message|msg)\\s+(?:bhejo|karo)(?:\\s+(?:ke|kay|that)\\s+(.+))?"
        )
        romanPattern.find(text)?.let { m ->
            val contact = cleanContact(m.groupValues[1])
            val body = m.groupValues.getOrNull(2)?.trim().orEmpty()
            if (contact.isNotBlank() && body.isNotBlank()) {
                return EdithIntent.SendSms(contact, body)
            }
        }

        val englishPattern = Regex(
            "(?i)(?:send\\s+(?:an\\s+)?sms\\s+to|text)\\s+([\\p{L}0-9 ._-]+?)\\s+(?:saying|that|message|:)\\s+(.+)"
        )
        englishPattern.find(text)?.let { m ->
            val contact = cleanContact(m.groupValues[1])
            val body = m.groupValues[2].trim()
            if (contact.isNotBlank() && body.isNotBlank()) {
                return EdithIntent.SendSms(contact, body)
            }
        }
        return null
    }

    private fun extractCallTarget(text: String): String? {
        val romanPattern = Regex("(?i)([\\p{L}0-9 ._-]+?)\\s+ko\\s+(?:call|phone)\\s*(?:karo|mila+o|lagao)?")
        romanPattern.find(text)?.let { return cleanContact(it.groupValues[1]) }

        val englishPattern = Regex("(?i)(?:call|dial|phone)\\s+([\\p{L}0-9 ._-]+)")
        englishPattern.find(text)?.let { return cleanContact(it.groupValues[1]) }

        return null
    }

    private fun cleanContact(raw: String): String {
        return raw
            .replace(Regex("(?i)\\b(please|edith|aur|and|to|ko)\\b"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractMinutes(lower: String): Int? {
        val minMatch = Regex("(\\d+)\\s*(?:min|mins|minute|minutes|منٹ)").find(lower)
        if (minMatch != null) return minMatch.groupValues[1].toIntOrNull()
        val hourMatch = Regex("(\\d+)\\s*(?:hr|hrs|hour|hours|گھنٹ)").find(lower)
        if (hourMatch != null) return (hourMatch.groupValues[1].toIntOrNull() ?: 1) * 60
        return null
    }
}
