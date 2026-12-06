package com.example.exambrow

import android.os.SystemClock
import android.view.KeyEvent

/**
 * Detects the physical shortcut Volume Up + Back within a 1000 ms combo window
 * and enforces an 800 ms cooldown between toggles of PINNED <-> UNPINNED mode.
 *
 * Also deduplicates identical (keyCode, action, eventTimeMs) events so both
 * Activity.dispatchKeyEvent and BackAwareWebView/BackAwareEditText.onKeyPreIme
 * can safely forward events without double-triggering.
 */
class LockTaskShortcutDetector(
    private val comboWindowMs: Long = DEFAULT_COMBO_WINDOW_MS,
    private val cooldownMs: Long = DEFAULT_COOLDOWN_MS,
    private val clock: () -> Long = SystemClock::elapsedRealtime
) {

    private var isVolumeUpHeld = false
    private var isBackHeld = false
    private var lastVolumeUpDownAtMs = UNSET_TIME
    private var lastBackDownAtMs = UNSET_TIME
    private var lastTriggeredAtMs = UNSET_TIME

    private var lastProcessedKeyCode = Int.MIN_VALUE
    private var lastProcessedAction = Int.MIN_VALUE
    private var lastProcessedEventTime = Long.MIN_VALUE

    fun onKeyEvent(event: KeyEvent): Boolean {
        return onKeyEvent(
            keyCode = event.keyCode,
            action = event.action,
            repeatCount = event.repeatCount,
            eventTimeMs = event.eventTime
        )
    }

    fun onKeyEvent(
        keyCode: Int,
        action: Int,
        repeatCount: Int = 0,
        eventTimeMs: Long? = null
    ): Boolean {
        if (keyCode != KEYCODE_VOLUME_UP && keyCode != KEYCODE_BACK) {
            return false
        }

        if (eventTimeMs != null &&
            keyCode == lastProcessedKeyCode &&
            action == lastProcessedAction &&
            eventTimeMs == lastProcessedEventTime
        ) {
            return false
        }
        if (eventTimeMs != null) {
            lastProcessedKeyCode = keyCode
            lastProcessedAction = action
            lastProcessedEventTime = eventTimeMs
        }

        if (action == ACTION_UP) {
            if (keyCode == KEYCODE_VOLUME_UP) isVolumeUpHeld = false
            if (keyCode == KEYCODE_BACK) isBackHeld = false
            return false
        }

        if (action != ACTION_DOWN || repeatCount > 0) {
            return false
        }

        val now = clock()
        if (lastTriggeredAtMs != UNSET_TIME && (now - lastTriggeredAtMs) < cooldownMs) {
            return false
        }

        if (keyCode == KEYCODE_VOLUME_UP) {
            isVolumeUpHeld = true
            lastVolumeUpDownAtMs = now
        } else {
            isBackHeld = true
            lastBackDownAtMs = now
        }

        val otherPressedWithinWindow = if (keyCode == KEYCODE_VOLUME_UP) {
            isBackHeld || (lastBackDownAtMs != UNSET_TIME && (now - lastBackDownAtMs) <= comboWindowMs)
        } else {
            isVolumeUpHeld || (lastVolumeUpDownAtMs != UNSET_TIME && (now - lastVolumeUpDownAtMs) <= comboWindowMs)
        }

        if (otherPressedWithinWindow) {
            lastTriggeredAtMs = now
            lastVolumeUpDownAtMs = UNSET_TIME
            lastBackDownAtMs = UNSET_TIME
            isVolumeUpHeld = false
            isBackHeld = false
            return true
        }

        return false
    }

    fun reset() {
        isVolumeUpHeld = false
        isBackHeld = false
        lastVolumeUpDownAtMs = UNSET_TIME
        lastBackDownAtMs = UNSET_TIME
        lastProcessedKeyCode = Int.MIN_VALUE
        lastProcessedAction = Int.MIN_VALUE
        lastProcessedEventTime = Long.MIN_VALUE
    }

    companion object {
        const val DEFAULT_COMBO_WINDOW_MS = 1000L
        const val DEFAULT_COOLDOWN_MS = 800L

        // Mirrors of KeyEvent constants for pure JVM unit testing
        const val KEYCODE_BACK = 4
        const val KEYCODE_VOLUME_UP = 24
        const val ACTION_DOWN = 0
        const val ACTION_UP = 1

        private const val UNSET_TIME = Long.MIN_VALUE
    }
}
