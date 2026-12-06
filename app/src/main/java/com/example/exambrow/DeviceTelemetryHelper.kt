package com.example.exambrow

import android.content.Intent
import android.net.NetworkCapabilities
import android.os.BatteryManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure local telemetry formatter for the CBT top header (clock, battery, and network state).
 * Telemetry is displayed strictly locally in the header UI and is never sent to any server.
 */
object DeviceTelemetryHelper {

    const val LOW_BATTERY_THRESHOLD_PERCENT = 16

    // Numeric mirrors of BatteryManager constants so JVM unit tests do not depend on Android stubs.
    private const val STATUS_CHARGING = 2
    private const val STATUS_FULL = 5

    data class BatteryState(
        val percentage: Int,
        val isCharging: Boolean,
        val isLow: Boolean,
        val displayText: String
    )

    enum class NetworkType {
        WIFI,
        CELLULAR,
        ETHERNET,
        ONLINE,
        OFFLINE
    }

    data class NetworkState(
        val label: String,
        val isConnected: Boolean,
        val type: NetworkType
    )

    fun computeBatteryState(batteryIntent: Intent?): BatteryState {
        if (batteryIntent == null) {
            return computeBatteryState(level = -1, scale = -1, status = -1)
        }
        val level = batteryIntent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = batteryIntent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val status = batteryIntent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        return computeBatteryState(level = level, scale = scale, status = status)
    }

    fun computeBatteryState(level: Int, scale: Int, status: Int): BatteryState {
        val percentage = if (level >= 0 && scale > 0) {
            ((level * 100f) / scale).toInt().coerceIn(0, 100)
        } else {
            -1
        }
        val isCharging = status == STATUS_CHARGING || status == STATUS_FULL
        val isLow = percentage in 0 until LOW_BATTERY_THRESHOLD_PERCENT

        val displayText = when {
            percentage < 0 -> "Bat --%"
            isCharging && isLow -> "⚡ ${percentage}% (!)"
            isCharging -> "⚡ ${percentage}%"
            isLow -> "⚠ ${percentage}%"
            else -> "${percentage}%"
        }

        return BatteryState(
            percentage = percentage,
            isCharging = isCharging,
            isLow = isLow,
            displayText = displayText
        )
    }

    fun computeNetworkState(capabilities: NetworkCapabilities?): NetworkState {
        if (capabilities == null) {
            return computeNetworkState(
                hasInternetCapability = false,
                hasWifi = false,
                hasCellular = false,
                hasEthernet = false
            )
        }
        return computeNetworkState(
            hasInternetCapability = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET),
            hasWifi = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI),
            hasCellular = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR),
            hasEthernet = capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
        )
    }

    fun computeNetworkState(
        hasInternetCapability: Boolean,
        hasWifi: Boolean,
        hasCellular: Boolean,
        hasEthernet: Boolean
    ): NetworkState {
        if (!hasInternetCapability) {
            return NetworkState(label = "Offline", isConnected = false, type = NetworkType.OFFLINE)
        }
        return when {
            hasWifi -> NetworkState(label = "Wi-Fi", isConnected = true, type = NetworkType.WIFI)
            hasCellular -> NetworkState(label = "Data", isConnected = true, type = NetworkType.CELLULAR)
            hasEthernet -> NetworkState(label = "LAN", isConnected = true, type = NetworkType.ETHERNET)
            else -> NetworkState(label = "Online", isConnected = true, type = NetworkType.ONLINE)
        }
    }

    fun formatClock(
        timestampMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): String {
        val formatter = SimpleDateFormat("HH:mm", Locale.US)
        formatter.timeZone = timeZone
        return formatter.format(Date(timestampMillis))
    }

    fun computeTrafficSpeedBytesPerSec(
        previousTotalBytes: Long,
        currentTotalBytes: Long,
        elapsedMs: Long
    ): Long {
        if (previousTotalBytes < 0L || currentTotalBytes < 0L || elapsedMs <= 0L) {
            return -1L
        }
        val delta = currentTotalBytes - previousTotalBytes
        if (delta <= 0L) return 0L
        return ((delta * 1000.0) / elapsedMs).toLong().coerceAtLeast(0L)
    }

    fun formatNetworkSpeed(bytesPerSecond: Long): String {
        if (bytesPerSecond < 0L) return "--"
        if (bytesPerSecond < 1024L) {
            return "$bytesPerSecond B/s"
        }
        val kbps = bytesPerSecond / 1024.0
        if (kbps < 1024.0) {
            return if (kbps < 10.0) {
                String.format(Locale.US, "%.1f KB/s", kbps)
            } else {
                String.format(Locale.US, "%.0f KB/s", kbps)
            }
        }
        val mbps = kbps / 1024.0
        return String.format(Locale.US, "%.1f MB/s", mbps)
    }

    fun formatLinkSpeedFallback(downstreamKbps: Int): String {
        if (downstreamKbps <= 0) return "--"
        return if (downstreamKbps >= 1000) {
            String.format(Locale.US, "%.0f Mbps", downstreamKbps / 1000.0)
        } else {
            "$downstreamKbps Kbps"
        }
    }
}
