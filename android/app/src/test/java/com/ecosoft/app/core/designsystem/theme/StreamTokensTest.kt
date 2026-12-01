package com.ecosoft.app.core.designsystem.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class StreamTokensTest {
    @Test
    fun `known tokens map one to one`() {
        assertEquals(DarkExtendedColors.streamGreen, DarkExtendedColors.streamFor("stream-green"))
        assertEquals(DarkExtendedColors.streamBlack, DarkExtendedColors.streamFor("stream-black"))
        assertEquals(DarkExtendedColors.streamBrown, DarkExtendedColors.streamFor("stream-brown"))
        assertEquals(DarkExtendedColors.streamRed, DarkExtendedColors.streamFor("stream-red"))
        assertEquals(DarkExtendedColors.streamSpecial, DarkExtendedColors.streamFor("stream-special"))
    }

    @Test
    fun `unknown or null token falls back to special without throwing`() {
        assertEquals(DarkExtendedColors.streamSpecial, DarkExtendedColors.streamFor(null))
        assertEquals(DarkExtendedColors.streamSpecial, DarkExtendedColors.streamFor("stream-unknown"))
    }
}
