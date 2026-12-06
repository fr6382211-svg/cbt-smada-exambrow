package com.example.exambrow

import android.os.Build
import java.util.Locale

/**
 * Builds an unreduced Android WebView User-Agent string (restoring the real Android version,
 * device model, and build ID when Chromium User-Agent reduction outputs "Android 10; K")
 * and formats a concise device summary for the CBT top header.
 */
object DeviceUserAgentHelper {

    private val reducedAndroidTokenRegex =
        Regex("""Android\s+\d+(?:\.\d+)*;\s*K(?=[;)])""")

    private val linuxAndroidSegmentRegex =
        Regex("""\(Linux;\s*Android\s+[^)]*\)""")

    fun buildUnreducedUserAgent(
        defaultWebViewUserAgent: String?,
        androidRelease: String = Build.VERSION.RELEASE.orEmpty(),
        deviceModel: String = Build.MODEL.orEmpty(),
        buildId: String = Build.ID.orEmpty()
    ): String {
        val cleanRelease = androidRelease.trim().ifEmpty { "10" }
        val cleanModel = deviceModel.trim().ifEmpty { "Android Device" }
        val cleanBuild = buildId.trim()
        val deviceDescriptor = if (cleanBuild.isNotEmpty()) {
            "Android $cleanRelease; $cleanModel Build/$cleanBuild"
        } else {
            "Android $cleanRelease; $cleanModel"
        }

        val base = defaultWebViewUserAgent?.trim().orEmpty()
        if (base.isEmpty()) {
            return "Mozilla/5.0 (Linux; $deviceDescriptor) AppleWebKit/537.36 (KHTML, like Gecko) Mobile Safari/537.36"
        }

        if (reducedAndroidTokenRegex.containsMatchIn(base)) {
            return reducedAndroidTokenRegex.replace(base, Regex.escapeReplacement(deviceDescriptor))
        }

        if (!base.contains(cleanModel, ignoreCase = true) && linuxAndroidSegmentRegex.containsMatchIn(base)) {
            return linuxAndroidSegmentRegex.replaceFirst(
                base,
                Regex.escapeReplacement("(Linux; $deviceDescriptor)")
            )
        }

        return base
    }

    fun buildDeviceSummary(
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        model: String = Build.MODEL.orEmpty(),
        androidRelease: String = Build.VERSION.RELEASE.orEmpty(),
        sdkInt: Int = Build.VERSION.SDK_INT
    ): String {
        val cleanManufacturer = manufacturer.trim()
        val cleanModel = model.trim()
        val deviceName = when {
            cleanManufacturer.isEmpty() && cleanModel.isEmpty() -> "Android Device"
            cleanManufacturer.isEmpty() -> cleanModel
            cleanModel.isEmpty() -> capitalizeWord(cleanManufacturer)
            cleanModel.startsWith(cleanManufacturer, ignoreCase = true) -> cleanModel
            else -> "${capitalizeWord(cleanManufacturer)} $cleanModel"
        }
        val cleanRelease = androidRelease.trim().ifEmpty { "?" }
        return "$deviceName (Android $cleanRelease / API $sdkInt)"
    }

    fun formatHeaderUserAgent(
        activeUserAgent: String,
        manufacturer: String = Build.MANUFACTURER.orEmpty(),
        model: String = Build.MODEL.orEmpty(),
        androidRelease: String = Build.VERSION.RELEASE.orEmpty(),
        sdkInt: Int = Build.VERSION.SDK_INT
    ): String {
        val summary = buildDeviceSummary(manufacturer, model, androidRelease, sdkInt)
        val ua = activeUserAgent.trim()
        return if (ua.isEmpty()) summary else "$summary • $ua"
    }

    private fun capitalizeWord(value: String): String {
        return value.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
        }
    }
}
