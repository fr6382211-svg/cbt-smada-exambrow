package com.example.exambrow

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LockTaskShortcutDetectorTest {

    @Test
    fun `triggers when Volume Up and Back pressed within 1000 ms window`() {
        var now = 1000L
        val detector = LockTaskShortcutDetector(comboWindowMs = 1000L, cooldownMs = 800L, clock = { now })

        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_VOLUME_UP, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 1000L))
        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_VOLUME_UP, LockTaskShortcutDetector.ACTION_UP, eventTimeMs = 1100L))

        now = 1900L
        assertTrue(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_BACK, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 1900L))
    }

    @Test
    fun `does not trigger outside 1000 ms combo window`() {
        var now = 1000L
        val detector = LockTaskShortcutDetector(comboWindowMs = 1000L, cooldownMs = 800L, clock = { now })

        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_VOLUME_UP, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 1000L))
        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_VOLUME_UP, LockTaskShortcutDetector.ACTION_UP, eventTimeMs = 1050L))

        now = 2100L
        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_BACK, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 2100L))
    }

    @Test
    fun `enforces 800 ms cooldown after triggering`() {
        var now = 1000L
        val detector = LockTaskShortcutDetector(comboWindowMs = 1000L, cooldownMs = 800L, clock = { now })

        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_VOLUME_UP, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 1000L))
        now = 1200L
        assertTrue(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_BACK, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 1200L))

        // Within 800 ms cooldown (at 1800 ms -> 600 ms elapsed)
        now = 1700L
        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_VOLUME_UP, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 1700L))
        now = 1800L
        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_BACK, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 1800L))

        // After 800 ms cooldown (at 2100 ms -> 900 ms elapsed)
        now = 2050L
        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_VOLUME_UP, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 2050L))
        now = 2100L
        assertTrue(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_BACK, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 2100L))
    }

    @Test
    fun `deduplicates identical eventTime forwarded by dispatchKeyEvent and onKeyPreIme`() {
        var now = 1000L
        val detector = LockTaskShortcutDetector(comboWindowMs = 1000L, cooldownMs = 800L, clock = { now })

        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_VOLUME_UP, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 1000L))
        now = 1100L
        assertTrue(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_BACK, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 1100L))
        // Duplicate of exact same BACK eventTime must not trigger
        assertFalse(detector.onKeyEvent(LockTaskShortcutDetector.KEYCODE_BACK, LockTaskShortcutDetector.ACTION_DOWN, eventTimeMs = 1100L))
    }
}
