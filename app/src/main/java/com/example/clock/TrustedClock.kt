package com.example.clock

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.example.data.LockInRepository
import com.example.data.model.CommitmentCycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL

class TrustedClock(
    private val repository: LockInRepository,
    private val context: Context
) {
    /**
     * Calculates the true delta seconds that elapsed since the last tick.
     * Guards against wall-clock manipulation and unauthorized time skipping.
     */
    suspend fun computeValidatedDeltaSeconds(cycle: CommitmentCycle): Long = withContext(Dispatchers.IO) {
        val currentElapsed = SystemClock.elapsedRealtime()
        val currentWall = System.currentTimeMillis()

        // ElapsedRealtime is monotonic and immune to system time edits while device is on
        val elapsedDeltaMs = currentElapsed - cycle.lastRecordedElapsedRealtime
        val wallDeltaMs = currentWall - cycle.lastRecordedWallClock

        // Case 1: Normal continuous operation (ElapsedRealtime counts 24/7 including deep sleep)
        if (cycle.lastRecordedElapsedRealtime > 0 && currentElapsed >= cycle.lastRecordedElapsedRealtime) {
            val deltaSeconds = (elapsedDeltaMs / 1000L).coerceAtLeast(0L)

            // Check if user drastically altered wall-clock forward or backward
            if (Math.abs(wallDeltaMs - elapsedDeltaMs) > 60_000L) {
                repository.logTamper(
                    eventType = "TIME_TAMPER_DETECTED",
                    description = "System wall clock changed by ${(wallDeltaMs - elapsedDeltaMs) / 1000}s while device was running.",
                    actionTaken = "Wall clock ignored; relying strictly on monotonic elapsedRealtime."
                )
            }
            return@withContext deltaSeconds
        }

        // Case 2: Device rebooted (currentElapsed < lastRecordedElapsedRealtime)
        // SystemClock.elapsedRealtime resets on reboot, so we must calculate reboot delta
        Log.w(TAG, "Device reboot detected! Validating wall-clock difference.")
        val wallSeconds = (wallDeltaMs / 1000L).coerceAtLeast(0L)

        // Rule: After reboot, cap any forward wall-clock jump to 5 minutes unless network time confirms it
        val maxUnverifiedRebootDeltaSeconds = 300L // 5 minutes cap
        var verifiedDelta = if (wallSeconds > maxUnverifiedRebootDeltaSeconds) {
            val networkTime = fetchNetworkTime()
            if (networkTime != null && networkTime > cycle.lastRecordedWallClock) {
                ((networkTime - cycle.lastRecordedWallClock) / 1000L).coerceAtLeast(0L)
            } else {
                repository.logTamper(
                    eventType = "REBOOT_TIME_CAPPED",
                    description = "Device rebooted and wall-clock jumped ${wallSeconds / 60}m. Capping to 5 minutes to prevent bypass.",
                    actionTaken = "Delta capped to 300 seconds."
                )
                maxUnverifiedRebootDeltaSeconds
            }
        } else {
            wallSeconds
        }

        return@withContext verifiedDelta
    }

    private fun fetchNetworkTime(): Long? {
        return try {
            val url = URL("https://www.google.com")
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "HEAD"
            connection.connectTimeout = 3000
            connection.readTimeout = 3000
            val date = connection.date
            connection.disconnect()
            if (date > 0) date else null
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        private const val TAG = "TrustedClock"
    }
}
