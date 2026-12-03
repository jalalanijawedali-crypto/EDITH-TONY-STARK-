package com.example

import com.example.ai.EdithIntent
import com.example.ai.LocalCommandParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalCommandParserTest {

    @Test
    fun parsesRomanUrduWhatsAppWithBody() {
        val intent = LocalCommandParser.parseLocalIntent(
            "WhatsApp kholo aur Ali ko message bhejo ke main ghar aa raha hoon"
        )
        assertTrue(intent is EdithIntent.SendWhatsApp)
        val wa = intent as EdithIntent.SendWhatsApp
        assertEquals("Ali", wa.contactName)
        assertEquals("main ghar aa raha hoon", wa.message)
    }

    @Test
    fun parsesRomanUrduCall() {
        val intent = LocalCommandParser.parseLocalIntent("Ali ko call karo")
        assertTrue(intent is EdithIntent.CallContact)
        assertEquals("Ali", (intent as EdithIntent.CallContact).contactName)
    }

    @Test
    fun parsesFlashlightAndTimeOffline() {
        val torchOn = LocalCommandParser.parseLocalIntent("Flashlight on karo")
        assertEquals(EdithIntent.ToggleFlashlight(true), torchOn)

        val timeIntent = LocalCommandParser.parseLocalIntent("Time kya hua hai")
        assertEquals(EdithIntent.CheckTimeDate, timeIntent)
    }

    @Test
    fun parsesConfirmationsMultilingual() {
        assertEquals(true, LocalCommandParser.parseConfirmation("Haan kar do"))
        assertEquals(false, LocalCommandParser.parseConfirmation("Nahi cancel karo"))
        assertEquals(true, LocalCommandParser.parseConfirmation("ہاں"))
    }
}
