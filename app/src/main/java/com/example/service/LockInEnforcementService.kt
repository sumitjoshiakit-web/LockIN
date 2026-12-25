package com.example.service

import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.LockInApplication
import com.example.MainActivity
import com.example.clock.TrustedClock
import com.example.guard.BrowserUrlDetector
import com.example.guard.DistractionPresets
import com.example.ui.block.BlockActivity
import com.example.ui.gate.AccessibilityGateActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class LockInEnforcementService : Service() {

    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.Default + serviceJob)
    private val repository by lazy { (applicationContext as LockInApplication).repository }
    private val trustedClock by lazy { TrustedClock(repository, applicationContext) }
    private val powerManager by lazy { getSystemService(Context.POWER_SERVICE) as PowerManager }
    private val usageStatsManager by lazy { getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager }

    private var watchdogCheckCounter = 0
    private var lastTickElapsedRealtimeMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        isServiceRunning = true
        lastTickElapsedRealtimeMs = SystemClock.elapsedRealtime()
        val notification = buildEnforcementNotification("LockIn Discipline Active", "Monitoring active limits...")
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error in startForeground", e)
        }
        startEnforcementLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    private fun startEnforcementLoop() {
        serviceScope.launch {
            while (isActive) {
                try {
                    val cycle = repository.getCycleSync()
                    if (cycle != null && cycle.isActive) {
                        val isScreenOn = powerManager.isInteractive
                        val nowElapsed = SystemClock.elapsedRealtime()

                        // Calculate actual physical seconds that passed since last tick (prevents game lag from cheating time)
                        val actualDeltaSeconds = if (lastTickElapsedRealtimeMs > 0) {
                            ((nowElapsed - lastTickElapsedRealtimeMs) / 1000L).coerceIn(1L, 10L)
                        } else {
                            1L
                        }
                        lastTickElapsedRealtimeMs = nowElapsed

                        // 1. Tick validated cycle and program time (RUNS 24/7, SCREEN ON OR OFF)
                        val validatedCycleDelta = trustedClock.computeValidatedDeltaSeconds(cycle)
                        val isCycleFinished = repository.tickCycleProgress(validatedCycleDelta)

                        if (isCycleFinished) {
                            updateNotification("Cycle Completed", "All limits reset. Edit window is open.")
                        } else {
                            val remProgSecs = cycle.programRemainingSeconds
                            val days = remProgSecs / 86400
                            val hours = (remProgSecs % 86400) / 3600
                            val mins = (remProgSecs % 3600) / 60
                            val title = if (days > 0) "Commitment Active (${days}d ${hours}h left)" else "Commitment Active (${hours}h ${mins}m left)"
                            updateNotification(title, "Zero bypass & update lock engaged • Daily quotas active")

                            // 2. App Quota (Timer 2): ONLY tracks foreground screen-on time
                            if (isScreenOn) {
                                val activePkg = getForegroundPackageFallback()

                                if (activePkg != null) {
                                    val allTracked = repository.getAllTrackedAppsSync()
                                    val trackedPackages = allTracked.map { it.packageName }.toSet()
                                    val effectivePkg = DistractionPresets.resolveAlias(activePkg, trackedPackages)

                                    val isBlocked = repository.recordAppUsage(effectivePkg, actualDeltaSeconds)
                                    if (isBlocked) {
                                        Log.w(TAG, "Quota reached for $effectivePkg! Kicking out to Home screen.")

                                        val app = repository.getApp(effectivePkg)
                                        val displayAppName = if (effectivePkg == DistractionPresets.PACKAGE_WEB_ENTERTAINMENT) {
                                            "Web Entertainment & Games"
                                        } else {
                                            app?.appName ?: effectivePkg
                                        }
                                        val blockReason = if (effectivePkg == DistractionPresets.PACKAGE_WEB_ENTERTAINMENT) {
                                            "Daily quota for online games and entertainment streaming in browser has been reached!"
                                        } else {
                                            "Quota limit reached for this cycle window!"
                                        }

                                        LockInAccessibilityService.launchBlockScreen(
                                            fallbackContext = applicationContext,
                                            appName = displayAppName,
                                            packageName = effectivePkg,
                                            reason = blockReason
                                        )
                                    }
                                }
                            }
                        }

                        // Watchdog: check Accessibility status & sealed contract integrity every 5 seconds
                        watchdogCheckCounter++
                        if (watchdogCheckCounter >= 5) {
                            watchdogCheckCounter = 0
                            repository.verifyAndRejectUnauthorizedUpdate("WATCHDOG_TICK")
                            if (!LockInAccessibilityService.isRunning && cycle.isActive) {
                                Log.w(TAG, "Watchdog alert: Accessibility service is OFF during active cycle!")
                                AccessibilityGateActivity.launch(applicationContext)
                            }
                        }
                    } else {
                        lastTickElapsedRealtimeMs = SystemClock.elapsedRealtime()
                        updateNotification("LockIn Idle", "Ready to start new commitment cycle")
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error in enforcement loop", e)
                }

                delay(1000L) // 1 second enforcement tick
            }
        }
    }

    private fun getForegroundPackageFallback(): String? {
        // Priority 1: Check Browser YouTube flag from accessibility
        if (LockInAccessibilityService.isBrowserYouTubeActive) {
            return "com.google.android.youtube"
        }

        // Priority 2: Check Browser Web Entertainment & Games flag
        if (LockInAccessibilityService.isBrowserWebEntertainmentActive) {
            return DistractionPresets.PACKAGE_WEB_ENTERTAINMENT
        }

        // Priority 3: Deep check if foreground is Chrome or any browser
        val a11yPackage = LockInAccessibilityService.currentForegroundPackage
        if (a11yPackage != null && BrowserUrlDetector.BROWSER_PACKAGES.contains(a11yPackage)) {
            val (isYt, isEnt) = LockInAccessibilityService.scanCurrentBrowserState()
            if (isYt) return "com.google.android.youtube"
            if (isEnt) return DistractionPresets.PACKAGE_WEB_ENTERTAINMENT
        }

        // Priority 4: Accurate UsageStatsManager polling (Ground truth in Android)
        try {
            val usm = usageStatsManager
            if (usm != null) {
                val time = System.currentTimeMillis()
                val events = usm.queryEvents(time - 12_000, time)
                val event = UsageEvents.Event()
                var lastResumedPkg: String? = null
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    if (event.eventType == UsageEvents.Event.ACTIVITY_RESUMED) {
                        val pkg = event.packageName
                        if (!DistractionPresets.isSystemUiOrKeyboard(pkg)) {
                            lastResumedPkg = pkg
                        }
                    }
                }
                if (!lastResumedPkg.isNullOrBlank()) {
                    if (DistractionPresets.isPaymentOrBankingApp(lastResumedPkg)) {
                        return null
                    }
                    if (BrowserUrlDetector.BROWSER_PACKAGES.contains(lastResumedPkg)) {
                        val (isYt, isEnt) = LockInAccessibilityService.scanCurrentBrowserState()
                        if (isYt) return "com.google.android.youtube"
                        if (isEnt) return DistractionPresets.PACKAGE_WEB_ENTERTAINMENT
                    }
                    return lastResumedPkg
                }
            }
        } catch (_: Exception) {}

        // Priority 5: Foreground package reported by Accessibility
        if (!a11yPackage.isNullOrBlank() && !DistractionPresets.isSystemUiOrKeyboard(a11yPackage)) {
            return a11yPackage
        }

        // Priority 6: Query usage stats by last time used
        try {
            val usm = usageStatsManager
            if (usm != null) {
                val time = System.currentTimeMillis()
                val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, time - 60_000, time)
                val sorted = stats.filter { !DistractionPresets.isSystemUiOrKeyboard(it.packageName) }
                    .maxByOrNull { it.lastTimeUsed }
                if (sorted != null && (time - sorted.lastTimeUsed) < 8000) {
                    return sorted.packageName
                }
            }
        } catch (_: Exception) {}

        return null
    }

    private fun buildEnforcementNotification(title: String, text: String): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, LockInApplication.CHANNEL_ENFORCEMENT_ID)
            .setContentTitle(title)
            .setContentText(text)
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pendingIntent)
            .build()
    }

    private fun updateNotification(title: String, text: String) {
        try {
            val notification = buildEnforcementNotification(title, text)
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
            nm.notify(NOTIFICATION_ID, notification)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update notification", e)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        serviceJob.cancel()
    }

    companion object {
        private const val TAG = "LockInEnforcement"
        private const val NOTIFICATION_ID = 1001

        @Volatile var isServiceRunning: Boolean = false
            private set

        fun start(context: Context) {
            try {
                val intent = Intent(context, LockInEnforcementService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Cannot start enforcement service safely", e)
            }
        }
    }
}
