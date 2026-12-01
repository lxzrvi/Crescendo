package com.lxzrvi.crescendo.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AccentHexTest {
    @Test fun acceptsSixDigitRgbAndForcesOpaqueAlpha() {
        assertEquals(0xFFF2293A.toInt(), parseAccentHex("#f2293a"))
        assertEquals(0xFF00AB19.toInt(), parseAccentHex(" 00AB19 "))
    }

    @Test fun rejectsMalformedValues() {
        listOf("", "fff", "#12345", "#GG1122", "FF001122", "12 456").forEach {
            assertNull(parseAccentHex(it))
        }
    }
}
