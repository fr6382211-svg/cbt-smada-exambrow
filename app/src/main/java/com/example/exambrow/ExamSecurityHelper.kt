package com.example.exambrow

import android.hardware.display.DisplayManager
import android.view.Display

/**
 * Security inspection utilities for external displays / screen mirroring and WebView fallback
 * page detection.
 */
object ExamSecurityHelper {

    // Mirrors of Display constants so pure JVM unit tests run without Android framework stubs.
    const val DEFAULT_DISPLAY_ID = 0
    const val DISPLAY_STATE_OFF = 1
    const val DISPLAY_FLAG_PRIVATE = 1 shl 2       // Display.FLAG_PRIVATE = 4
    const val DISPLAY_FLAG_PRESENTATION = 1 shl 3  // Display.FLAG_PRESENTATION = 8

    data class DisplayDescriptor(
        val displayId: Int,
        val name: String,
        val flags: Int,
        val state: Int,
        val isValid: Boolean = true
    )

    /**
     * Returns the first active secondary, presentation, virtual, or mirroring display that
     * should trigger an anti-cheat block while in PINNED mode, or null if only the built-in
     * default display is active.
     */
    fun findSuspiciousExternalDisplay(displays: List<DisplayDescriptor>): DisplayDescriptor? {
        for (display in displays) {
            if (display.displayId == DEFAULT_DISPLAY_ID) continue
            if (!display.isValid) continue
            if (display.state == DISPLAY_STATE_OFF) continue

            val isPresentation = (display.flags and DISPLAY_FLAG_PRESENTATION) != 0
            val isPrivateOrVirtual = (display.flags and DISPLAY_FLAG_PRIVATE) != 0
            val hasSuspiciousName = SUSPICIOUS_DISPLAY_NAME_KEYWORDS.any { keyword ->
                display.name.contains(keyword, ignoreCase = true)
            }

            if (isPresentation || isPrivateOrVirtual || hasSuspiciousName || display.displayId != DEFAULT_DISPLAY_ID) {
                return display
            }
        }
        return null
    }

    fun findSuspiciousExternalDisplay(displayManager: DisplayManager?): Display? {
        val displays = displayManager?.displays ?: return null
        val descriptors = displays.map { d ->
            DisplayDescriptor(
                displayId = d.displayId,
                name = d.name.orEmpty(),
                flags = d.flags,
                state = d.state,
                isValid = d.isValid
            )
        }
        val suspicious = findSuspiciousExternalDisplay(descriptors) ?: return null
        return displays.firstOrNull { it.displayId == suspicious.displayId }
    }

    /**
     * Determines whether the Refresh button should reload the default CBT exam portal instead
     * of reloading the current WebView URL (empty URL, about:blank, or proxy "Default Site").
     */
    fun shouldFallbackToDefaultPortal(currentUrl: String?, pageTitle: String?): Boolean {
        val url = currentUrl?.trim().orEmpty()
        if (url.isEmpty() || url.equals("about:blank", ignoreCase = true)) {
            return true
        }
        val title = pageTitle?.trim().orEmpty()
        if (title.contains("Default Site", ignoreCase = true)) {
            return true
        }
        return false
    }

    fun resolveReloadTargetUrl(
        currentUrl: String?,
        pageTitle: String?,
        lastLoadedUrl: String?,
        defaultPortalUrl: String
    ): String {
        val title = pageTitle?.trim().orEmpty()
        if (title.contains("Default Site", ignoreCase = true)) {
            return defaultPortalUrl
        }
        val current = currentUrl?.trim().orEmpty()
        if (current.isNotEmpty() && !current.equals("about:blank", ignoreCase = true)) {
            return current
        }
        val last = lastLoadedUrl?.trim().orEmpty()
        if (last.isNotEmpty() && !last.equals("about:blank", ignoreCase = true)) {
            return last
        }
        return defaultPortalUrl
    }

    private val SUSPICIOUS_DISPLAY_NAME_KEYWORDS = listOf(
        "hdmi",
        "wireless",
        "wifi",
        "cast",
        "mirror",
        "scrcpy",
        "virtual",
        "presentation",
        "overlay",
        "screen"
    )
}
