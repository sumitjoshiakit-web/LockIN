package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.LockInApplication
import com.example.service.LockInEnforcementService
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        Log.d(TAG, "Boot event received: $action")

        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_LOCKED_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == "com.htc.intent.action.QUICKBOOT_POWERON"
        ) {
            val repo = (context.applicationContext as LockInApplication).repository
            CoroutineScope(Dispatchers.IO).launch {
                repo.logTamper(
                    eventType = "DEVICE_REBOOTED",
                    description = "Phone rebooted with action: $action",
                    actionTaken = "LockIn background service restarted automatically"
                )
            }

            // Immediately restart persistent foreground enforcement
            LockInEnforcementService.start(context)
        }
    }

    companion object {
        private const val TAG = "BootReceiver"
    }
}
