package com.example.exambrow

import android.os.SystemClock

/**
 * Detects a triple press of Volume Down within an 800 ms window (800 ms cooldown)
 * during an active UNPINNED exam session when the block screen is closed, toggling
 * visibility of the top headerContainer.
 */
class VolumeDownTriplePressDetector(
    private val windowMs: Long = DEFAULT_WINDOW_MS,
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    private val clock: () -> Long = SystemClock::elapsedRealtime
) {

    private val pressTimestamps = ArrayDeque<Long>()
    private var lastTriggeredAtMs: Long = UNSET_TIME

    fun onVolumeDownPressed(repeatCount: Int = 0): Boolean {
        if (repeatCount > 0) return false
        val now = clock()

        if (lastTriggeredAtMs != UNSET_TIME && (now - lastTriggeredAtMs) < cooldownMs) {
            return false
        }

        while (pressTimestamps.isNotEmpty() && (now - pressTimestamps.first()) > windowMs) {
            pressTimestamps.removeFirst()
        }

        pressTimestamps.addLast(now)

        if (pressTimestamps.size >= REQUIRED_PRESSES) {
            pressTimestamps.clear()
            lastTriggeredAtMs = now
            return true
        }

        return false
    }

    fun reset() {
        pressTimestamps.clear()
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 800L
        const val DEFAULT_COOLDOWN_MS = 800L
        private const val REQUIRED_PRESSES = 3
        private const val UNSET_TIME = Long.MIN_VALUE
    }
}
