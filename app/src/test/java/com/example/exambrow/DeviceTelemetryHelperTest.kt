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
}
