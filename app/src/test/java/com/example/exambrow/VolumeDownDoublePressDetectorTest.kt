package com.example.exambrow

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeDownDoublePressDetectorTest {

    @Test
    fun `triggers on 2 presses within 700 ms and enforces 1000 ms cooldown`() {
        var now = 1000L
        val detector = VolumeDownDoublePressDetector(windowMs = 700L, cooldownMs = 1000L, clock = { now })

        assertFalse(detector.onVolumeDownPressed())
        now = 1650L
        assertTrue(detector.onVolumeDownPressed())

        // During 1000 ms cooldown
        now = 2000L
        assertFalse(detector.onVolumeDownPressed())
        now = 2200L
        assertFalse(detector.onVolumeDownPressed())

        // After cooldown expires (at 2700 ms -> 1050 ms since trigger)
        now = 2700L
        assertFalse(detector.onVolumeDownPressed())
        now = 3100L
        assertTrue(detector.onVolumeDownPressed())
    }

    @Test
    fun `does not trigger if second press exceeds 700 ms window`() {
        var now = 1000L
        val detector = VolumeDownDoublePressDetector(windowMs = 700L, cooldownMs = 1000L, clock = { now })

        assertFalse(detector.onVolumeDownPressed())
        now = 1750L
        assertFalse(detector.onVolumeDownPressed())
    }
}
