package com.example.exambrow

import android.content.Context
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.view.Window
import android.view.WindowManager

/**
 * Manages top header sizing (2dp/1dp compact padding, 30dp buttons), display cutout mode
 * (ALWAYS on API 30+, SHORT_EDGES on API 28-29), and dynamic header hide/show with safe
 * status-bar top padding on layoutWebView while UNPINNED.
 */
class HeaderControlHelper {

    var isHeaderVisible: Boolean = true
        private set

    fun configureDisplayCutout(window: Window?) {
        if (window == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return
        val attrs = window.attributes
        attrs.layoutInDisplayCutoutMode = resolveDisplayCutoutMode(Build.VERSION.SDK_INT)
        window.attributes = attrs
    }

    fun applyCompactHeaderStyle(
        context: Context,
        headerContainer: View,
        refreshButton: View,
        exitButton: View
    ) {
        val padH = dpToPx(context, HEADER_PADDING_HORIZONTAL_DP)
        val padV = dpToPx(context, HEADER_PADDING_VERTICAL_DP)
        headerContainer.setPadding(padH, padV, padH, padV)

        val btnSizePx = dpToPx(context, HEADER_BUTTON_SIZE_DP)
        refreshButton.layoutParams = refreshButton.layoutParams?.apply {
            width = btnSizePx
            height = btnSizePx
        }
        exitButton.layoutParams = exitButton.layoutParams?.apply {
            height = btnSizePx
        }
    }

    fun applyHeaderLayout(
        headerContainer: View,
        layoutWebView: View,
        isPinned: Boolean,
        statusBarTopInsetPx: Int,
        isImmersive: Boolean = isPinned
    ) {
        if (isPinned) {
            isHeaderVisible = true
        }
        headerContainer.visibility = if (isHeaderVisible) View.VISIBLE else View.GONE

        val topPadding = computeWebViewTopPadding(
            isPinned = isPinned,
            isHeaderVisible = isHeaderVisible,
            statusBarTopInsetPx = statusBarTopInsetPx,
            isImmersive = isImmersive
        )
        layoutWebView.setPadding(
            layoutWebView.paddingLeft,
            topPadding,
            layoutWebView.paddingRight,
            layoutWebView.paddingBottom
        )
    }

    fun toggleHeaderVisibility(
        headerContainer: View,
        layoutWebView: View,
        isPinned: Boolean,
        statusBarTopInsetPx: Int,
        isImmersive: Boolean = isPinned
    ): Boolean {
        if (isPinned) {
            isHeaderVisible = true
            applyHeaderLayout(
                headerContainer,
                layoutWebView,
                isPinned = true,
                statusBarTopInsetPx = statusBarTopInsetPx,
                isImmersive = true
            )
            return true
        }
        isHeaderVisible = !isHeaderVisible
        applyHeaderLayout(
            headerContainer,
            layoutWebView,
            isPinned = false,
            statusBarTopInsetPx = statusBarTopInsetPx,
            isImmersive = isImmersive
        )
        return isHeaderVisible
    }

    fun restoreHeaderForPinnedMode(headerContainer: View, layoutWebView: View) {
        isHeaderVisible = true
        applyHeaderLayout(
            headerContainer,
            layoutWebView,
            isPinned = true,
            statusBarTopInsetPx = 0,
            isImmersive = true
        )
    }

    private fun dpToPx(context: Context, dp: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp.toFloat(),
            context.resources.displayMetrics
        ).toInt()
    }

    companion object {
        const val HEADER_PADDING_HORIZONTAL_DP = 2
        const val HEADER_PADDING_VERTICAL_DP = 1
        const val HEADER_BUTTON_SIZE_DP = 30

        const val CUTOUT_MODE_DEFAULT = 0
        const val CUTOUT_MODE_SHORT_EDGES = 1
        const val CUTOUT_MODE_ALWAYS = 3

        fun resolveDisplayCutoutMode(sdkInt: Int): Int {
            return when {
                sdkInt >= 30 -> CUTOUT_MODE_ALWAYS
                sdkInt >= 28 -> CUTOUT_MODE_SHORT_EDGES
                else -> CUTOUT_MODE_DEFAULT
            }
        }

        fun computeWebViewTopPadding(
            isPinned: Boolean,
            isHeaderVisible: Boolean,
            statusBarTopInsetPx: Int,
            isImmersive: Boolean = isPinned
        ): Int {
            if (isPinned || isImmersive) {
                return 0
            }
            // When the system status bar is visible, keep layoutWebView safely
            // below the status bar regardless of whether headerContainer is visible or hidden.
            return statusBarTopInsetPx.coerceAtLeast(0)
        }
    }
}
