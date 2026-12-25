package com.example.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import com.example.LockInApplication
import com.example.guard.BrowserUrlDetector
import com.example.guard.DistractionPresets
import com.example.guard.SettingsGuard
import com.example.ui.block.BlockActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class LockInAccessibilityService : AccessibilityService() {

    private val serviceJob = Job()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private val repository by lazy { (applicationContext as LockInApplication).repository }

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
        isRunning = true
        Log.d(TAG, "LockInAccessibilityService connected and active (Banking/UPI Safe Scoped Mode)")

        // Dynamically keep serviceInfo.packageNames tightly scoped so Android NEVER exposes
        // Google Pay, PhonePe, Paytm, BHIM, or banking app windows to this AccessibilityService.
        serviceScope.launch(Dispatchers.IO) {
            combine(repository.cycleFlow, repository.trackedAppsFlow) { cycle, apps ->
                Pair(cycle?.isActive == true, apps.map { it.packageName })
            }.collect { (isActive, trackedPackages) ->
                updateScopedServiceInfo(isActive, trackedPackages)
            }
        }
    }

    private fun updateScopedServiceInfo(isActive: Boolean, trackedPackages: List<String>) {
        try {
            val currentInfo = serviceInfo ?: AccessibilityServiceInfo()
            currentInfo.eventTypes =
                AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                        AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
            currentInfo.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            // Keep ONLY minimal flags needed for URL bar & SettingsGuard —
            // NO FLAG_RETRIEVE_INTERACTIVE_WINDOWS, NO FLAG_INCLUDE_NOT_IMPORTANT_VIEWS, NO gestures.
            currentInfo.flags =
                AccessibilityServiceInfo.DEFAULT or AccessibilityServiceInfo.FLAG_REPORT_VIEW_IDS
            currentInfo.notificationTimeout = 100
            currentInfo.packageNames = computeScopedPackages(
                isCycleActive = isActive,
                trackedPackageNames = trackedPackages,
                ownPackageName = applicationContext.packageName
            )
            serviceInfo = currentInfo
            Log.d(
                TAG,
                "Updated scoped Accessibility packageNames (${currentInfo.packageNames?.size ?: 0} packages, active=$isActive)"
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update scoped AccessibilityServiceInfo", e)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val packageName = event.packageName?.toString() ?: return

        // 0. Never touch or inspect any Payment, UPI, or Banking application (GPay, PhonePe, Paytm, BHIM, Banks)
        if (DistractionPresets.isPaymentOrBankingApp(packageName)) {
            return
        }

        // 1. Ignore system UI, keyboards, and overlays from corrupting the foreground app state
        if (!DistractionPresets.isSystemUiOrKeyboard(packageName)) {
            currentForegroundPackage = packageName
        }

        // 2. Ignore never-block packages (like dialer, emergency, payments) from enforcement
        if (DistractionPresets.isNeverBlock(packageName)) {
            return
        }

        serviceScope.launch(Dispatchers.IO) {
            val cycle = repository.getCycleSync() ?: return@launch
            if (!cycle.isActive) return@launch

            val rootNode = try { rootInActiveWindow } catch (_: Exception) { null }

            // 3A. Strict App Update / APK Sideload Rejection Guard
            if (SettingsGuard.isAttemptingAppUpdate(packageName, rootNode)) {
                Log.w(TAG, "App update / APK install attempt rejected in $packageName while timer is active!")
                repository.logTamper(
                    eventType = "APP_UPDATE_REJECTED",
                    description = "Attempted to update, reinstall, or sideload LockIn via $packageName while commitment timer is active.",
                    actionTaken = "Update dialog dismissed & strictly rejected"
                )
                performGlobalAction(GLOBAL_ACTION_BACK)
                performGlobalAction(GLOBAL_ACTION_HOME)
                BlockActivity.launch(
                    context = this@LockInAccessibilityService,
                    appName = "App Update Rejected",
                    packageName = packageName,
                    reason = "Timer is currently running! Updating, reinstalling, or sideloading LockIn is strictly rejected until your commitment ends to prevent tampering with app time usage."
                )
                return@launch
            }

            // 3B. Anti-Tamper Settings Guard (App Info, Force Stop, Date & Time, Dev Options, Device Admin)
            if (SettingsGuard.isAttemptingBypass(packageName, rootNode)) {
                Log.w(TAG, "Bypass attempt intercepted in $packageName")
                repository.logTamper(
                    eventType = "SETTINGS_GUARD_TRIGGERED",
                    description = "Attempted to open guarded settings / time settings / app info in $packageName",
                    actionTaken = "Sent to Home screen and displayed LockIn Block screen"
                )
                performGlobalAction(GLOBAL_ACTION_HOME)
                BlockActivity.launch(
                    context = this@LockInAccessibilityService,
                    appName = "Protected System Settings",
                    packageName = packageName,
                    reason = "Modifying app info, system Date & Time, force stopping, or accessing developer options is strictly rejected during an active commitment timer!"
                )
                return@launch
            }

            // 4. Chrome / Browser Content Detection (YouTube + Web Entertainment & Online Games)
            if (BrowserUrlDetector.BROWSER_PACKAGES.contains(packageName)) {
                // A. YouTube inspection
                val isYouTubeInBrowser = BrowserUrlDetector.isYouTubeInBrowser(rootNode)
                isBrowserYouTubeActive = isYouTubeInBrowser

                if (isYouTubeInBrowser) {
                    val allTracked = repository.getAllTrackedAppsSync()
                    val ytApp = allTracked.find {
                        it.packageName == "com.google.android.youtube" ||
                                it.packageName.contains("youtube") ||
                                it.appName.contains("YouTube", ignoreCase = true)
                    }

                    if (ytApp != null && (ytApp.isBlocked || ytApp.isQuotaExceeded)) {
                        Log.w(TAG, "youtube.com accessed in $packageName while YouTube quota is exhausted! Enforcing block.")
                        repository.logTamper(
                            eventType = "BROWSER_YOUTUBE_BLOCKED",
                            description = "Attempted to access youtube.com via $packageName after quota was used up.",
                            actionTaken = "Kicked out to Home and displayed block screen"
                        )
                        performGlobalAction(GLOBAL_ACTION_HOME)
                        BlockActivity.launch(
                            context = this@LockInAccessibilityService,
                            appName = "YouTube (Browser Access)",
                            packageName = packageName,
                            reason = "Daily quota for YouTube (${ytApp.quotaMinutes}m) is exhausted! youtube.com access in Chrome is blocked until the cycle window resets."
                        )
                        return@launch
                    }
                }

                // B. Web Entertainment & Games Inspection (Poki, CrazyGames, Hotstar, JioCinema, anime, etc.)
                // Whitelisted study/educational sites are strictly ignored and remain fully accessible!
                val isWebEntertainment = BrowserUrlDetector.isWebEntertainmentInBrowser(rootNode)
                isBrowserWebEntertainmentActive = isWebEntertainment

                if (isWebEntertainment) {
                    val allTracked = repository.getAllTrackedAppsSync()
                    val webGuard = allTracked.find { it.packageName == DistractionPresets.PACKAGE_WEB_ENTERTAINMENT }

                    if (webGuard != null && (webGuard.isBlocked || webGuard.isQuotaExceeded || webGuard.quotaMinutes <= 0)) {
                        Log.w(TAG, "Web entertainment / games accessed in $packageName while quota is exhausted! Enforcing block.")
                        repository.logTamper(
                            eventType = "BROWSER_ENTERTAINMENT_BLOCKED",
                            description = "Attempted to access web games or entertainment via $packageName.",
                            actionTaken = "Kicked out to Home and displayed block screen"
                        )
                        performGlobalAction(GLOBAL_ACTION_HOME)
                        BlockActivity.launch(
                            context = this@LockInAccessibilityService,
                            appName = "Web Entertainment & Games",
                            packageName = packageName,
                            reason = "Online games and entertainment websites on Chrome are blocked during your focus period! Educational and study sites remain accessible."
                        )
                        return@launch
                    }
                }
            } else {
                isBrowserYouTubeActive = false
                isBrowserWebEntertainmentActive = false
            }

            // 5. Tracked App Block Verification (supports Free Fire / Free Fire MAX & YouTube clones aliases)
            val allTracked = repository.getAllTrackedAppsSync()
            val trackedPackages = allTracked.map { it.packageName }.toSet()
            val effectivePackage = DistractionPresets.resolveAlias(packageName, trackedPackages)

            val trackedApp = allTracked.find { it.packageName == effectivePackage }
            if (trackedApp != null && (trackedApp.isBlocked || trackedApp.isQuotaExceeded)) {
                Log.w(TAG, "Tracked app quota exceeded: ${trackedApp.appName} ($packageName). Enforcing immediate block.")
                performGlobalAction(GLOBAL_ACTION_HOME)
                BlockActivity.launch(
                    context = this@LockInAccessibilityService,
                    appName = trackedApp.appName,
                    packageName = trackedApp.packageName,
                    reason = "Daily quota of ${trackedApp.quotaMinutes} minutes used up for this commitment cycle!"
                )
            }
        }
    }

    override fun onInterrupt() {
        Log.w(TAG, "Accessibility Service interrupted")
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceJob.cancel()
        instance = null
        isRunning = false
    }

    companion object {
        private const val TAG = "LockInAccessibility"
        @Volatile var isRunning: Boolean = false
            private set
        @Volatile var currentForegroundPackage: String? = null
            private set
        @Volatile var isBrowserYouTubeActive: Boolean = false
            private set
        @Volatile var isBrowserWebEntertainmentActive: Boolean = false
            private set
        @Volatile var instance: LockInAccessibilityService? = null
            private set

        /**
         * Computes the strict, least-privilege package allowlist for AccessibilityServiceInfo.
         * Payment, UPI, and Banking apps (Google Pay, PhonePe, Paytm, BHIM, etc.) are ALWAYS excluded.
         */
        fun computeScopedPackages(
            isCycleActive: Boolean,
            trackedPackageNames: List<String>,
            ownPackageName: String
        ): Array<String> {
            if (!isCycleActive) {
                return arrayOf(ownPackageName)
            }
            val scoped = LinkedHashSet<String>()
            // 1. Tracked distraction apps + all aliases (Free Fire MAX, YouTube clones, etc.)
            for (pkg in trackedPackageNames) {
                if (pkg == DistractionPresets.PACKAGE_WEB_ENTERTAINMENT) continue
                for (expanded in DistractionPresets.expandAliasesForPackage(pkg)) {
                    if (!DistractionPresets.isPaymentOrBankingApp(expanded)) {
                        scoped.add(expanded)
                    }
                }
            }
            // 2. Browsers (for youtube.com and web games/movies detection)
            scoped.addAll(BrowserUrlDetector.BROWSER_PACKAGES)
            // 3. Guarded Settings, Package Installers, and App Stores (for SettingsGuard & App Update Rejection)
            scoped.addAll(SettingsGuard.ALL_GUARDED_PACKAGES)

            // Final safety guarantee: strip any payment/banking app
            scoped.removeAll { DistractionPresets.isPaymentOrBankingApp(it) }
            return scoped.toTypedArray()
        }

        fun triggerHome() {
            instance?.performGlobalAction(GLOBAL_ACTION_HOME)
        }

        /**
         * Launches BlockActivity from the bound AccessibilityService context (exempt from Android 10+
         * Background Activity Launch restrictions without needing SYSTEM_ALERT_WINDOW overlay permission).
         */
        fun launchBlockScreen(
            fallbackContext: Context,
            appName: String,
            packageName: String,
            reason: String
        ) {
            val svc = instance
            if (svc != null) {
                svc.performGlobalAction(GLOBAL_ACTION_HOME)
                BlockActivity.launch(
                    context = svc,
                    appName = appName,
                    packageName = packageName,
                    reason = reason
                )
            } else {
                BlockActivity.launch(
                    context = fallbackContext,
                    appName = appName,
                    packageName = packageName,
                    reason = reason
                )
            }
        }

        fun scanCurrentBrowserState(): Pair<Boolean, Boolean> {
            val root = try { instance?.rootInActiveWindow } catch (_: Exception) { null } ?: return Pair(false, false)
            val isYt = BrowserUrlDetector.isYouTubeInBrowser(root)
            val isEnt = BrowserUrlDetector.isWebEntertainmentInBrowser(root)
            return Pair(isYt, isEnt)
        }
    }
}
