package com.example.exambrow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class DeviceTelemetryHelperTest {

    @Test
    fun `battery low threshold triggers strictly below 16 percent`() {
        val at15 = DeviceTelemetryHelper.computeBatteryState(level = 15, scale = 100, status = 3)
        assertEquals(15, at15.percentage)
        assertTrue(at15.isLow)
        assertFalse(at15.isCharging)
        assertTrue(at15.displayText.contains("15%"))

        val at16 = DeviceTelemetryHelper.computeBatteryState(level = 16, scale = 100, status = 3)
        assertEquals(16, at16.percentage)
        assertFalse(at16.isLow)
        assertEquals("16%", at16.displayText)
    }

    @Test
    fun `battery charging state detected for charging and full`() {
        val charging = DeviceTelemetryHelper.computeBatteryState(level = 50, scale = 100, status = 2)
        assertTrue(charging.isCharging)
        assertFalse(charging.isLow)
        assertTrue(charging.displayText.contains("50%"))

        val full = DeviceTelemetryHelper.computeBatteryState(level = 100, scale = 100, status = 5)
        assertTrue(full.isCharging)
        assertEquals(100, full.percentage)
    }

    @Test
    fun `network state distinguishes Wi-Fi, Data, LAN, Online, and Offline`() {
        assertEquals("Wi-Fi", DeviceTelemetryHelper.computeNetworkState(true, true, false, false).label)
        assertEquals("Data", DeviceTelemetryHelper.computeNetworkState(true, false, true, false).label)
        assertEquals("LAN", DeviceTelemetryHelper.computeNetworkState(true, false, false, true).label)
        assertEquals("Online", DeviceTelemetryHelper.computeNetworkState(true, false, false, false).label)
        assertEquals("Offline", DeviceTelemetryHelper.computeNetworkState(false, true, false, false).label)
    }

    @Test
    fun `clock formats in 24 hour HH mm format`() {
        // 2026-01-01 07:05:00 UTC = 14:05 in Asia/Jakarta (UTC+7)
        val utcMillis = 1767251100000L
        val formatted = DeviceTelemetryHelper.formatClock(utcMillis, TimeZone.getTimeZone("GMT+7"))
        assertEquals("14:05", formatted)
    }

    @Test
    fun `traffic speed computes bytes per second and formats B, KB, MB cleanly`() {
        assertEquals(20480L, DeviceTelemetryHelper.computeTrafficSpeedBytesPerSec(1000L, 21480L, 1000L))
        assertEquals(0L, DeviceTelemetryHelper.computeTrafficSpeedBytesPerSec(5000L, 3000L, 1000L))
        assertEquals(-1L, DeviceTelemetryHelper.computeTrafficSpeedBytesPerSec(-1L, 5000L, 1000L))

        assertEquals("0 B/s", DeviceTelemetryHelper.formatNetworkSpeed(0L))
        assertEquals("512 B/s", DeviceTelemetryHelper.formatNetworkSpeed(512L))
        assertEquals("2.5 KB/s", DeviceTelemetryHelper.formatNetworkSpeed(2560L))
        assertEquals("48 KB/s", DeviceTelemetryHelper.formatNetworkSpeed(49152L))
        assertEquals("1.5 MB/s", DeviceTelemetryHelper.formatNetworkSpeed(1572864L))
        assertEquals("72 Mbps", DeviceTelemetryHelper.formatLinkSpeedFallback(72000))
    }
}
