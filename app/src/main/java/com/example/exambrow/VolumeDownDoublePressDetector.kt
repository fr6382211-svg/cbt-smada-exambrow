package com.example.exambrow

import android.os.SystemClock

/**
 * Detects a double press of Volume Down within a 700 ms window (1000 ms cooldown)
 * while the supervisor block screen is open to auto-fetch and fill the token.
 */
class VolumeDownDoublePressDetector(
    private val windowMs: Long = DEFAULT_WINDOW_MS,
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    private val clock: () -> Long = SystemClock::elapsedRealtime
) {

    private var firstPressAtMs: Long = UNSET_TIME
    private var lastTriggeredAtMs: Long = UNSET_TIME

    fun onVolumeDownPressed(repeatCount: Int = 0): Boolean {
        if (repeatCount > 0) return false
        val now = clock()

        if (lastTriggeredAtMs != UNSET_TIME && (now - lastTriggeredAtMs) < cooldownMs) {
            return false
        }

        if (firstPressAtMs != UNSET_TIME && (now - firstPressAtMs) <= windowMs) {
            lastTriggeredAtMs = now
            firstPressAtMs = UNSET_TIME
            return true
        }

        firstPressAtMs = now
        return false
    }

    fun reset() {
        firstPressAtMs = UNSET_TIME
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 700L
        const val DEFAULT_COOLDOWN_MS = 1000L
        private const val UNSET_TIME = Long.MIN_VALUE
    }
}
