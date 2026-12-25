package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.LockInApplication
import com.example.service.LockInEnforcementService
import com.example.ui.block.BlockActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Intercepts ACTION_MY_PACKAGE_REPLACED whenever an APK update or reinstall occurs.
 * If a commitment timer is actively running, incoming state resets or time-usage modifications
 * are strictly rejected and the original sealed contract is immediately restored.
 */
class AppUpdateGuardReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        Log.w(TAG, "ACTION_MY_PACKAGE_REPLACED detected! Verifying active commitment integrity.")
        val app = context.applicationContext as? LockInApplication ?: return
        val repo = app.repository
        val pendingResult = goAsync()

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val rejected = repo.verifyAndRejectUnauthorizedUpdate("PACKAGE_REPLACED_RECEIVER")
                if (rejected) {
                    LockInEnforcementService.start(context.applicationContext)
                    BlockActivity.launch(
                        context = context.applicationContext,
                        appName = "App Update Rejected",
                        packageName = context.packageName,
                        reason = "An unauthorized app update was detected while your timer is active! All incoming timer/usage changes were rejected and your original commitment contract has been restored."
                    )
                } else {
                    // Restart enforcement service if cycle is active
                    val cycle = repo.getCycleSync()
                    if (cycle?.isActive == true) {
                        LockInEnforcementService.start(context.applicationContext)
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Failed to verify update integrity", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "AppUpdateGuardReceiver"
    }
}
