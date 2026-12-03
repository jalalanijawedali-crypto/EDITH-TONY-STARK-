package com.example.actions

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import androidx.core.content.ContextCompat
import com.example.voice.ContactMatch

class ContactLookupManager(private val context: Context) {

    fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun findContacts(query: String): List<ContactMatch> {
        if (!hasContactsPermission()) return emptyList()
        val cleanQuery = query.trim().lowercase()
        if (cleanQuery.isBlank()) return emptyList()

        val matches = mutableListOf<ContactMatch>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.TYPE
        )

        val cursor = try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )
        } catch (_: SecurityException) {
            null
        } ?: return emptyList()

        cursor.use { c ->
            val nameIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            val typeIdx = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.TYPE)

            while (c.moveToNext()) {
                val name = c.getString(nameIdx)?.trim() ?: continue
                val number = c.getString(numIdx)?.trim() ?: continue
                if (number.isBlank()) continue

                val lowerName = name.lowercase()
                val score = when {
                    lowerName == cleanQuery -> 3
                    lowerName.startsWith(cleanQuery) -> 2
                    lowerName.contains(cleanQuery) -> 1
                    cleanQuery.split(" ").any { token -> token.length >= 2 && lowerName.contains(token) } -> 1
                    else -> 0
                }
                if (score > 0) {
                    val typeInt = if (typeIdx >= 0) c.getInt(typeIdx) else ContactsContract.CommonDataKinds.Phone.TYPE_MOBILE
                    val label = ContactsContract.CommonDataKinds.Phone.getTypeLabel(
                        context.resources,
                        typeInt,
                        "Mobile"
                    ).toString()
                    matches.add(
                        ContactMatch(
                            displayName = name,
                            phoneNumber = number,
                            label = label
                        )
                    )
                }
            }
        }

        return matches
            .distinctBy { "${it.displayName.lowercase()}|${normalizeDigits(it.phoneNumber)}" }
            .sortedByDescending {
                when {
                    it.displayName.equals(cleanQuery, ignoreCase = true) -> 3
                    it.displayName.lowercase().startsWith(cleanQuery) -> 2
                    else -> 1
                }
            }
            .take(6)
    }

    fun normalizePhoneForWhatsApp(rawNumber: String): String {
        val cleaned = rawNumber.replace(Regex("[^+0-9]"), "")
        return when {
            cleaned.startsWith("+") -> cleaned.drop(1)
            cleaned.startsWith("00") -> cleaned.drop(2)
            cleaned.startsWith("03") && cleaned.length == 11 -> "92" + cleaned.drop(1)
            else -> cleaned
        }
    }

    private fun normalizeDigits(raw: String): String = raw.replace(Regex("[^0-9]"), "")
}
