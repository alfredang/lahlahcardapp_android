package com.tertiaryinfotech.tapcard.util

import org.junit.Assert.assertEquals
import org.junit.Test

class AppearanceTest {
    @Test
    fun signedOutScreensAreLightUnlessDarkWasChosen() {
        assertEquals(Appearance.LIGHT, Appearance.SYSTEM.shown(signedOut = true))
        assertEquals(Appearance.DARK, Appearance.DARK.shown(signedOut = true))
        assertEquals(Appearance.SYSTEM, Appearance.SYSTEM.shown(signedOut = false))
    }
}
