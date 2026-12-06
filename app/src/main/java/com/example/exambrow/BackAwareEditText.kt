package com.example.exambrow

import android.content.Context
import android.util.AttributeSet
import android.view.KeyEvent
import androidx.appcompat.widget.AppCompatEditText

/**
 * Custom EditText that forwards key events in onKeyPreIme before the IME handles
 * KEYCODE_BACK so the Volume Up + Back lock-task shortcut remains responsive on the
 * supervisor password screen.
 */
class BackAwareEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = androidx.appcompat.R.attr.editTextStyle
) : AppCompatEditText(context, attrs, defStyleAttr) {

    var onKeyPreImeListener: ((keyCode: Int, event: KeyEvent) -> Boolean)? = null

    override fun onKeyPreIme(keyCode: Int, event: KeyEvent?): Boolean {
        if (event != null && onKeyPreImeListener?.invoke(keyCode, event) == true) {
            return true
        }
        return super.onKeyPreIme(keyCode, event)
    }
}
