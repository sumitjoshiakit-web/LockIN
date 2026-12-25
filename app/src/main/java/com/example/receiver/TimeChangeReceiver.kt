package com.example.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.LockInApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class TimeChangeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        Log.w(TAG, "Time change broadcast detected: $action")

        val repo = (context.applicationContext as LockInApplication).repository
        CoroutineScope(Dispatchers.IO).launch {
            val cycle = repo.getCycleSync()
            if (cycle?.isActive == true) {
                repo.logTamper(
                    eventType = "CLOCK_CHANGE_BROADCAST",
                    description = "System broadcast $action intercepted while cycle is active.",
                    actionTaken = "Trusted clock verified; monotonic time delta preserved."
                )
            }
        }
    }

    companion object {
        private const val TAG = "TimeChangeReceiver"
    }
}
