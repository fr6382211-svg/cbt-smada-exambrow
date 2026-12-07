package com.example.exambrow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PullToRefreshHelperTest {

    private val helper = PullToRefreshHelper(
        triggerThresholdPx = 160f,
        maxTranslationPx = 200f
    )

    @Test
    fun `negative or zero pull distance returns zero translation and does not trigger`() {
        assertEquals(0f, helper.computeTranslationY(-40f), 0.01f)
        assertEquals(0f, helper.computeTranslationY(0f), 0.01f)
        assertEquals(0f, helper.computeProgress(-40f), 0.01f)
        assertEquals(0f, helper.computeProgress(0f), 0.01f)
        assertFalse(helper.isReadyToTrigger(-10f))
        assertFalse(helper.isReadyToTrigger(0f))
    }

    @Test
    fun `partial pull scales translation with resistance and tracks progress below threshold`() {
        assertEquals(36f, helper.computeTranslationY(80f), 0.01f)
        assertEquals(0.5f, helper.computeProgress(80f), 0.01f)
        assertFalse(helper.isReadyToTrigger(159f))
    }

    @Test
    fun `pulling at or past threshold triggers refresh and caps translation at max`() {
        assertTrue(helper.isReadyToTrigger(160f))
        assertTrue(helper.isReadyToTrigger(600f))
        assertEquals(1.0f, helper.computeProgress(320f), 0.01f)
        assertEquals(200f, helper.computeTranslationY(1000f), 0.01f)
    }
}
