package com.regainclone.focus.receiver

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

class FocusDeviceAdminReceiver : DeviceAdminReceiver() {
    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        return "Disabling Exam Focusser Anti-Bypass Guard turns off uninstall protection for active focus sessions."
    }

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
    }
}

