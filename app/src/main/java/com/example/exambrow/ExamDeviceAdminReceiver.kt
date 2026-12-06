package com.example.exambrow

import android.app.admin.DeviceAdminReceiver
import android.content.ComponentName
import android.content.Context

/**
 * DeviceAdminReceiver enabling strict kiosk Lock Task mode (setLockTaskPackages +
 * setLockTaskFeatures(..., 0)) when the device has provisioned this app as Device Owner.
 */
class ExamDeviceAdminReceiver : DeviceAdminReceiver() {

    companion object {
        fun getComponentName(context: Context): ComponentName {
            return ComponentName(context.applicationContext, ExamDeviceAdminReceiver::class.java)
        }
    }
}
