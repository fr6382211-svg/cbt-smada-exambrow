package com.example.exambrow

/**
 * Computes pull-to-refresh indicator geometry and trigger threshold state for WebView.
 */
class PullToRefreshHelper(
    val triggerThresholdPx: Float,
    val maxTranslationPx: Float
) {
    fun computeTranslationY(deltaY: Float): Float {
        if (deltaY <= 0f) return 0f
        return (deltaY * DRAG_RESISTANCE).coerceIn(0f, maxTranslationPx)
    }

    fun computeProgress(deltaY: Float): Float {
        if (deltaY <= 0f || triggerThresholdPx <= 0f) return 0f
        return (deltaY / triggerThresholdPx).coerceIn(0f, 1f)
    }

    fun isReadyToTrigger(deltaY: Float): Boolean {
        return triggerThresholdPx > 0f && deltaY >= triggerThresholdPx
    }

    companion object {
        private const val DRAG_RESISTANCE = 0.45f
    }
}
