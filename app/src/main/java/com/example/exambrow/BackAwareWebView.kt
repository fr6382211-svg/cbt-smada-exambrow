package com.example.exambrow

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import android.webkit.WebView

/**
 * Custom WebView that intercepts hardware keys (such as Back and Volume Up)
 * before the soft keyboard (IME) consumes them so physical shortcuts keep working
 * even while an HTML input field has focus.
 */
class BackAwareWebView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = android.R.attr.webViewStyle
) : WebView(context, attrs, defStyleAttr) {

    var onKeyPreImeListener: ((keyCode: Int, event: KeyEvent) -> Boolean)? = null

    override fun onKeyPreIme(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && onKeyPreImeListener?.invoke(keyCode, event) == true) {
            return true
        }
        return super.onKeyPreIme(keyCode, event)
    }
}
