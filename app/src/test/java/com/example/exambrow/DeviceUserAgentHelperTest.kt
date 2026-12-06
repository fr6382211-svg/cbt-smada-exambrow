package com.example.exambrow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceUserAgentHelperTest {

    @Test
    fun `replaces reduced Android 10 K token with real release model and build`() {
        val reduced = "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        val result = DeviceUserAgentHelper.buildUnreducedUserAgent(
            defaultWebViewUserAgent = reduced,
            androidRelease = "14",
            deviceModel = "SM-A546E",
            buildId = "UP1A.231005.007"
        )
        assertTrue(result.contains("Android 14; SM-A546E Build/UP1A.231005.007"))
        assertFalse(result.contains("Android 10; K"))
        assertTrue(result.contains("Chrome/126.0.0.0"))
    }

    @Test
    fun `keeps existing unreduced user agent untouched when model already present`() {
        val full = "Mozilla/5.0 (Linux; Android 13; Redmi Note 12 Build/TKQ1) AppleWebKit/537.36 Mobile Safari/537.36"
        val result = DeviceUserAgentHelper.buildUnreducedUserAgent(
            defaultWebViewUserAgent = full,
            androidRelease = "13",
            deviceModel = "Redmi Note 12",
            buildId = "TKQ1"
        )
        assertEquals(full, result)
    }

    @Test
    fun `builds fallback user agent when input is empty`() {
        val result = DeviceUserAgentHelper.buildUnreducedUserAgent(
            defaultWebViewUserAgent = "",
            androidRelease = "12",
            deviceModel = "Pixel 6",
            buildId = "SQ3A"
        )
        assertTrue(result.contains("Android 12; Pixel 6 Build/SQ3A"))
    }

    @Test
    fun `device summary avoids duplicating manufacturer prefix`() {
        val s1 = DeviceUserAgentHelper.buildDeviceSummary("samsung", "SM-A546E", "14", 34)
        assertEquals("Samsung SM-A546E (Android 14 / API 34)", s1)

        val s2 = DeviceUserAgentHelper.buildDeviceSummary("Xiaomi", "Xiaomi 13T", "14", 34)
        assertEquals("Xiaomi 13T (Android 14 / API 34)", s2)
    }
}
