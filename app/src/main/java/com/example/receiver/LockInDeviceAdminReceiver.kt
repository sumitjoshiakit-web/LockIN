package com.example.receiver

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.LockInApplication
import com.example.ui.block.BlockActivity
import kotlinx.coroutines.runBlocking

class LockInDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onEnabled(context: Context, intent: Intent) {
        super.onEnabled(context, intent)
        Log.d(TAG, "Device Admin enabled for LockIn")
        val repo = (context.applicationContext as LockInApplication).repository
        runBlocking {
            repo.logTamper(
                eventType = "DEVICE_ADMIN_ENABLED",
                description = "LockIn Device Administrator protection activated.",
                actionTaken = "App uninstallation locked during active cycles"
            )
        }
    }

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        val repo = (context.applicationContext as LockInApplication).repository
        val cycle = runBlocking { repo.getCycleSync() }

        if (cycle?.isActive == true) {
            val remainingSecs = cycle.programRemainingSeconds
            val days = remainingSecs / 86400
            val hours = (remainingSecs % 86400) / 3600
            val mins = (remainingSecs % 3600) / 60

            val timeStr = if (days > 0) "${days}d ${hours}h ${mins}m" else "${hours}h ${mins}m"

            runBlocking {
                repo.logTamper(
                    eventType = "UNINSTALL_ATTEMPT_BLOCKED",
                    description = "User requested to disable Device Admin while contract was active ($timeStr left).",
                    actionTaken = "Deactivation request denied"
                )
            }

            BlockActivity.launch(
                context = context,
                appName = "Device Administrator",
                packageName = "com.android.settings",
                reason = "Locked! $timeStr remaining in commitment contract. You cannot deactivate Device Admin until the program finishes."
            )

            return "WARNING: Commitment program is ACTIVE ($timeStr remaining). LockIn cannot be uninstalled until the contract ends!"
        }

        return "LockIn Device Admin will be deactivated."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        Log.w(TAG, "Device Admin disabled")
        val repo = (context.applicationContext as LockInApplication).repository
        runBlocking {
            repo.logTamper(
                eventType = "DEVICE_ADMIN_DISABLED",
                description = "Device admin was deactivated.",
                actionTaken = "Uninstall protection lifted"
            )
        }
    }

    companion object {
        private const val TAG = "LockInDeviceAdmin"
    }
}
