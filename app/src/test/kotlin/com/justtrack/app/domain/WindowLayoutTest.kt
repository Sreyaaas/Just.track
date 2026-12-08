package com.justtrack.app.domain

import com.justtrack.app.ui.components.WindowLayout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WindowLayoutTest {

    @Test
    fun phonePortraitIsSinglePane() {
        val phone = WindowLayout(widthDp = 411, heightDp = 891)
        assertFalse(phone.twoPane)
        assertFalse(phone.isShort)
        assertFalse(phone.entrySideBySide)
    }

    @Test
    fun phoneLandscapeIsShortAndTwoPane() {
        val phone = WindowLayout(widthDp = 891, heightDp = 387)
        assertTrue(phone.twoPane)
        assertTrue(phone.isShort)
        assertTrue(phone.entrySideBySide)
    }

    @Test
    fun tablets() {
        assertTrue(WindowLayout(1280, 800).twoPane)
        assertFalse(WindowLayout(1280, 800).isShort)
        // Tablet portrait: wide enough for two panes, keypad stays under the form.
        assertTrue(WindowLayout(840, 1240).twoPane)
        assertFalse(WindowLayout(840, 1240).entrySideBySide)
    }

    @Test
    fun foldables() {
        // Inner screen, roughly square: two panes.
        assertTrue(WindowLayout(673, 841).let { !it.twoPane })
        assertTrue(WindowLayout(841, 673).twoPane)
        // Cover screen behaves like a phone.
        assertFalse(WindowLayout(360, 748).twoPane)
    }

    @Test
    fun sidePaneStaysReadable() {
        assertTrue(WindowLayout(600, 400).sidePaneWidthDp >= 300)
        assertTrue(WindowLayout(2000, 1200).sidePaneWidthDp <= 420)
    }
}
