package com.example.exambrow

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeDownTriplePressDetectorTest {

    @Test
    fun `triggers on 3 presses within 800 ms and enforces 800 ms cooldown`() {
        var now = 1000L
        val detector = VolumeDownTriplePressDetector(windowMs = 800L, cooldownMs = 800L, clock = { now })

        assertFalse(detector.onVolumeDownPressed())
        now = 1300L
        assertFalse(detector.onVolumeDownPressed())
        now = 1750L
        assertTrue(detector.onVolumeDownPressed())

        // Inside 800 ms cooldown
        now = 2000L
        assertFalse(detector.onVolumeDownPressed())
        now = 2200L
        assertFalse(detector.onVolumeDownPressed())
        now = 2400L
        assertFalse(detector.onVolumeDownPressed())

        // After cooldown expires (at 2600 ms -> 850 ms elapsed)
        now = 2600L
        assertFalse(detector.onVolumeDownPressed())
        now = 2900L
        assertFalse(detector.onVolumeDownPressed())
        now = 3200L
        assertTrue(detector.onVolumeDownPressed())
    }

    @Test
    fun `prunes stale press outside 800 ms window`() {
        var now = 1000L
        val detector = VolumeDownTriplePressDetector(windowMs = 800L, cooldownMs = 800L, clock = { now })

        assertFalse(detector.onVolumeDownPressed()) // t=1000
        now = 1600L
        assertFalse(detector.onVolumeDownPressed()) // t=1600
        now = 1900L
        // t=1000 is now 900ms old (>800ms), so only t=1600 & t=1900 remain
        assertFalse(detector.onVolumeDownPressed())
        now = 2200L
        // t=1600, t=1900, t=2200 are all within 600ms <= 800ms -> triggers!
        assertTrue(detector.onVolumeDownPressed())
    }
}
