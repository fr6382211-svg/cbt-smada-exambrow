package com.example.exambrow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamSecurityHelperTest {

    @Test
    fun `ignores built-in default display and powered-off secondary displays`() {
        val displays = listOf(
            ExamSecurityHelper.DisplayDescriptor(
                displayId = ExamSecurityHelper.DEFAULT_DISPLAY_ID,
                name = "Built-in Screen",
                flags = 0,
                state = 2
            ),
            ExamSecurityHelper.DisplayDescriptor(
                displayId = 2,
                name = "HDMI Display",
                flags = ExamSecurityHelper.DISPLAY_FLAG_PRESENTATION,
                state = ExamSecurityHelper.DISPLAY_STATE_OFF
            )
        )
        assertNull(ExamSecurityHelper.findSuspiciousExternalDisplay(displays))
    }

    @Test
    fun `detects active external presentation or virtual mirroring display`() {
        val displays = listOf(
            ExamSecurityHelper.DisplayDescriptor(0, "Built-in Screen", 0, 2),
            ExamSecurityHelper.DisplayDescriptor(3, "scrcpy virtual", ExamSecurityHelper.DISPLAY_FLAG_PRIVATE, 2)
        )
        val suspicious = ExamSecurityHelper.findSuspiciousExternalDisplay(displays)
        assertNotNull(suspicious)
        assertEquals(3, suspicious?.displayId)
    }

    @Test
    fun `fallback to default portal triggers for blank, about blank, and proxy Default Site`() {
        assertTrue(ExamSecurityHelper.shouldFallbackToDefaultPortal(null, null))
        assertTrue(ExamSecurityHelper.shouldFallbackToDefaultPortal("", "Exam"))
        assertTrue(ExamSecurityHelper.shouldFallbackToDefaultPortal("about:blank", ""))
        assertTrue(ExamSecurityHelper.shouldFallbackToDefaultPortal("http://192.168.1.1/", "Default Site"))
        assertTrue(ExamSecurityHelper.shouldFallbackToDefaultPortal("http://cbt1.sman2tuban.sch.id/", "Nginx Default Site Page"))
        assertFalse(ExamSecurityHelper.shouldFallbackToDefaultPortal("http://cbt1.sman2tuban.sch.id/login", "CBT SMAN 2 Tuban"))
    }
}
