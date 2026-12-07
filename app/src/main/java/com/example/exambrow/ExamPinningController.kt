package com.example.exambrow

import android.app.Activity
import android.app.ActivityManager
import android.app.Dialog
import android.app.admin.DevicePolicyManager
import android.content.Context
import android.os.Build
import android.view.Window
import android.view.WindowManager
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Central controller for CBT exam security and pinning mode (PINNED vs UNPINNED):
 * - FLAG_SECURE on the main window and all active dialogs (applySecureFlagToWindow)
 * - FLAG_KEEP_SCREEN_ON
 * - OS Lock Task / Device Owner strict kiosk mode (startOsLockTaskSafe / stopOsLockTaskSafe)
 * - Immersive fullscreen mode hiding/showing status and navigation bars (enableImmersiveMode)
 */
class ExamPinningController {

    enum class Mode {
        PINNED,
        UNPINNED
    }

    var mode: Mode = Mode.UNPINNED
        private set

    val isPinned: Boolean
        get() = mode == Mode.PINNED

    val isAntiCheatActive: Boolean
        get() = mode == Mode.PINNED

    fun applySecureFlagToWindow(window: Window?, secure: Boolean = isPinned) {
        if (window == null) return
        if (secure) {
            window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }

    fun applySecureFlagToAll(
        mainWindow: Window?,
        activeDialogs: Collection<Dialog>,
        secure: Boolean = isPinned
    ) {
        applySecureFlagToWindow(mainWindow, secure)
        activeDialogs.forEach { dialog ->
            if (dialog.isShowing) {
                applySecureFlagToWindow(dialog.window, secure)
            }
        }
    }

    fun applyKeepScreenOn(window: Window?, keepOn: Boolean) {
        if (window == null) return
        if (keepOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        } else {
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    fun enableImmersiveMode(window: Window?) {
        if (window == null) return
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    fun disableImmersiveMode(window: Window?) {
        if (window == null) return
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.show(WindowInsetsCompat.Type.systemBars())
    }

    fun startOsLockTaskSafe(activity: Activity): Boolean {
        return try {
            configureDeviceOwnerStrictLockTaskIfAvailable(activity)
            val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val lockTaskState = am?.lockTaskModeState ?: ActivityManager.LOCK_TASK_MODE_NONE
            if (lockTaskState == ActivityManager.LOCK_TASK_MODE_NONE) {
                activity.startLockTask()
            }
            true
        } catch (_: IllegalStateException) {
            false
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }

    fun stopOsLockTaskSafe(activity: Activity) {
        try {
            val am = activity.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val lockTaskState = am?.lockTaskModeState ?: ActivityManager.LOCK_TASK_MODE_NONE
            if (lockTaskState != ActivityManager.LOCK_TASK_MODE_NONE) {
                activity.stopLockTask()
            }
        } catch (_: IllegalStateException) {
            // Ignore when task is no longer pinned
        } catch (_: SecurityException) {
            // Ignore when task is not managed by this app
        } catch (_: Exception) {
            // Safe fallback
        }
    }

    fun enterPinnedMode(activity: Activity, activeDialogs: Collection<Dialog> = emptyList()) {
        mode = Mode.PINNED
        applySecureFlagToAll(activity.window, activeDialogs, secure = true)
        applyKeepScreenOn(activity.window, keepOn = true)
        enableImmersiveMode(activity.window)
        startOsLockTaskSafe(activity)
    }

    fun enterUnpinnedMode(
        activity: Activity,
        activeDialogs: Collection<Dialog> = emptyList(),
        keepImmersive: Boolean = false
    ) {
        mode = Mode.UNPINNED
        stopOsLockTaskSafe(activity)
        applySecureFlagToAll(activity.window, activeDialogs, secure = false)
        if (keepImmersive) {
            enableImmersiveMode(activity.window)
        } else {
            disableImmersiveMode(activity.window)
        }
    }

    fun toggleMode(
        activity: Activity,
        activeDialogs: Collection<Dialog> = emptyList(),
        keepImmersiveWhenUnpinned: Boolean = false
    ): Mode {
        if (isPinned) {
            enterUnpinnedMode(activity, activeDialogs, keepImmersive = keepImmersiveWhenUnpinned)
        } else {
            enterPinnedMode(activity, activeDialogs)
        }
        return mode
    }

    fun ensurePinnedIfRequired(activity: Activity, activeDialogs: Collection<Dialog> = emptyList()) {
        if (!isPinned) return
        applySecureFlagToAll(activity.window, activeDialogs, secure = true)
        applyKeepScreenOn(activity.window, keepOn = true)
        enableImmersiveMode(activity.window)
        startOsLockTaskSafe(activity)
    }

    fun releaseForOfficialExit(activity: Activity, activeDialogs: Collection<Dialog> = emptyList()) {
        mode = Mode.UNPINNED
        stopOsLockTaskSafe(activity)
        applySecureFlagToAll(activity.window, activeDialogs, secure = false)
        applyKeepScreenOn(activity.window, keepOn = false)
        disableImmersiveMode(activity.window)
    }

    private fun configureDeviceOwnerStrictLockTaskIfAvailable(activity: Activity) {
        val dpm = activity.getSystemService(Context.DEVICE_POLICY_SERVICE) as? DevicePolicyManager
            ?: return
        val pkg = activity.packageName
        if (!dpm.isDeviceOwnerApp(pkg)) return

        val admin = ExamDeviceAdminReceiver.getComponentName(activity)
        try {
            dpm.setLockTaskPackages(admin, arrayOf(pkg))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                dpm.setLockTaskFeatures(admin, DevicePolicyManager.LOCK_TASK_FEATURE_NONE)
            }
        } catch (_: SecurityException) {
            // Device policy not permitted; fall back to normal startLockTask()
        }
    }
}
