package com.example.exambrow

import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderControlHelperTest {

    @Test
    fun `cutout mode uses ALWAYS on API 30+ and SHORT_EDGES on API 28 to 29`() {
        assertEquals(HeaderControlHelper.CUTOUT_MODE_DEFAULT, HeaderControlHelper.resolveDisplayCutoutMode(27))
        assertEquals(HeaderControlHelper.CUTOUT_MODE_SHORT_EDGES, HeaderControlHelper.resolveDisplayCutoutMode(28))
        assertEquals(HeaderControlHelper.CUTOUT_MODE_SHORT_EDGES, HeaderControlHelper.resolveDisplayCutoutMode(29))
        assertEquals(HeaderControlHelper.CUTOUT_MODE_ALWAYS, HeaderControlHelper.resolveDisplayCutoutMode(30))
        assertEquals(HeaderControlHelper.CUTOUT_MODE_ALWAYS, HeaderControlHelper.resolveDisplayCutoutMode(35))
    }

    @Test
    fun `webView top padding is zero when PINNED or immersive and matches status bar inset otherwise`() {
        assertEquals(0, HeaderControlHelper.computeWebViewTopPadding(isPinned = true, isHeaderVisible = true, statusBarTopInsetPx = 84))
        assertEquals(0, HeaderControlHelper.computeWebViewTopPadding(isPinned = false, isHeaderVisible = true, statusBarTopInsetPx = 84, isImmersive = true))
        assertEquals(0, HeaderControlHelper.computeWebViewTopPadding(isPinned = false, isHeaderVisible = false, statusBarTopInsetPx = 84, isImmersive = true))
        assertEquals(84, HeaderControlHelper.computeWebViewTopPadding(isPinned = false, isHeaderVisible = true, statusBarTopInsetPx = 84))
        assertEquals(84, HeaderControlHelper.computeWebViewTopPadding(isPinned = false, isHeaderVisible = false, statusBarTopInsetPx = 84))
        assertEquals(0, HeaderControlHelper.computeWebViewTopPadding(isPinned = false, isHeaderVisible = false, statusBarTopInsetPx = -10))
    }

    @Test
    fun `compact header constants match revision specification`() {
        assertEquals(2, HeaderControlHelper.HEADER_PADDING_HORIZONTAL_DP)
        assertEquals(1, HeaderControlHelper.HEADER_PADDING_VERTICAL_DP)
        assertEquals(30, HeaderControlHelper.HEADER_BUTTON_SIZE_DP)
    }
}
