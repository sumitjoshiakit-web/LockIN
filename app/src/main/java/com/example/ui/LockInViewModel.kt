package com.example.ui

import android.app.Application
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.LockInApplication
import com.example.data.model.CommitmentCycle
import com.example.data.model.TamperLog
import com.example.data.model.TrackedApp
import com.example.guard.DistractionPresets
import com.example.service.LockInEnforcementService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val isSystemApp: Boolean = false
)

class LockInViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = (application as LockInApplication).repository

    val trackedApps: StateFlow<List<TrackedApp>> = repository.trackedAppsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cycle: StateFlow<CommitmentCycle?> = repository.cycleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val tamperLogs: StateFlow<List<TamperLog>> = repository.tamperLogsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val updateRejectionAlert: StateFlow<String?> = repository.updateRejectionAlert

    // All installed apps on device
    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    // Search query for apps
    val appSearchQuery = MutableStateFlow("")

    val filteredInstalledApps: StateFlow<List<InstalledAppInfo>> = combine(
        _installedApps,
        appSearchQuery
    ) { apps, query ->
        if (query.isBlank()) apps
        else {
            val q = query.trim().lowercase()
            apps.filter { it.appName.lowercase().contains(q) || it.packageName.lowercase().contains(q) }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Configured apps to lock in
    val configuredApps = MutableStateFlow<List<TrackedApp>>(emptyList())

    // Timer 1: Cycle Reset Window (Days, Hours, Minutes) - default 1 day / 24 hours
    val timer1Days = MutableStateFlow(1)
    val timer1Hours = MutableStateFlow(0)
    val timer1Minutes = MutableStateFlow(0)

    // Timer 3: Total Program Duration (Days, Hours, Minutes) - default 7 days
    val timer3Days = MutableStateFlow(7)
    val timer3Hours = MutableStateFlow(0)
    val timer3Minutes = MutableStateFlow(0)

    init {
        loadInstalledApps()
        LockInEnforcementService.start(application)

        // Preload default apps if none tracked
        viewModelScope.launch {
            val current = repository.trackedAppsFlow.stateIn(viewModelScope).value
            if (current.isEmpty()) {
                configuredApps.value = listOf(
                    TrackedApp(
                        packageName = "com.google.android.youtube",
                        appName = "YouTube",
                        quotaMinutes = 30 // 30 mins
                    ),
                    TrackedApp(
                        packageName = "com.instagram.android",
                        appName = "Instagram",
                        quotaMinutes = 20
                    ),
                    TrackedApp(
                        packageName = "com.zhiliaoapp.musically",
                        appName = "TikTok",
                        quotaMinutes = 20
                    )
                )
            } else {
                configuredApps.value = current
            }
        }
    }

    fun dismissUpdateRejectionAlert() {
        repository.clearRejectionAlert()
    }

    private fun rejectIfTimerActive(actionDescription: String): Boolean {
        if (cycle.value?.isActive == true) {
            val msg = "Update Rejected! '$actionDescription' is strictly blocked while a commitment timer is running to prevent tampering with app time usage."
            repository.emitRejectionAlert(msg)
            viewModelScope.launch {
                repository.logTamper(
                    eventType = "TIMER_UPDATE_REJECTED",
                    description = "Attempted '$actionDescription' while commitment timer is active.",
                    actionTaken = "Update rejected immediately"
                )
            }
            return true
        }
        return false
    }

    fun loadInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            val pm = getApplication<Application>().packageManager
            val allApps = mutableListOf<InstalledAppInfo>()
            val seenPackages = mutableSetOf<String>()

            // 1. Get launcher activities
            val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
                addCategory(Intent.CATEGORY_LAUNCHER)
            }
            val launcherResolveInfos = pm.queryIntentActivities(mainIntent, 0)
            val launcherPackages = launcherResolveInfos.map { it.activityInfo.packageName }.toSet()

            // 2. Query all installed applications (including packages, browsers, games, tools)
            val installedAppsList = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getInstalledApplications(PackageManager.ApplicationInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getInstalledApplications(PackageManager.GET_META_DATA)
            }

            for (appInfo in installedAppsList) {
                val pkg = appInfo.packageName
                if (seenPackages.contains(pkg)) continue
                if (DistractionPresets.isNeverBlock(pkg)) continue

                val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                val isUpdatedSystem = (appInfo.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
                val hasLaunchIntent = pm.getLaunchIntentForPackage(pkg) != null

                // Include all launcher apps, user-installed apps, and openable system apps
                if (launcherPackages.contains(pkg) || hasLaunchIntent || !isSystem || isUpdatedSystem) {
                    val label = try {
                        appInfo.loadLabel(pm).toString()
                    } catch (_: Exception) {
                        pkg
                    }
                    allApps.add(
                        InstalledAppInfo(
                            packageName = pkg,
                            appName = if (label.isNotBlank()) label else pkg,
                            isSystemApp = isSystem && !isUpdatedSystem
                        )
                    )
                    seenPackages.add(pkg)
                }
            }

            // Also ensure preset apps (YouTube clones etc.) are available even if not installed
            DistractionPresets.PRESET_APPS.forEach { preset ->
                if (!seenPackages.contains(preset.packageName)) {
                    allApps.add(
                        InstalledAppInfo(
                            packageName = preset.packageName,
                            appName = preset.appName,
                            isSystemApp = false
                        )
                    )
                    seenPackages.add(preset.packageName)
                }
            }

            _installedApps.value = allApps.sortedBy { it.appName.lowercase() }
        }
    }

    fun addOrUpdateConfiguredApp(packageName: String, appName: String, quotaHours: Int, quotaMinutesPart: Int) {
        if (rejectIfTimerActive("Modify app '$appName'")) return
        val totalMinutes = (quotaHours * 60) + quotaMinutesPart
        val current = configuredApps.value.toMutableList()
        val index = current.indexOfFirst { it.packageName == packageName }
        if (index >= 0) {
            current[index] = current[index].copy(quotaMinutes = totalMinutes.coerceAtLeast(1))
        } else {
            current.add(
                TrackedApp(
                    packageName = packageName,
                    appName = appName,
                    quotaMinutes = totalMinutes.coerceAtLeast(1)
                )
            )
        }
        configuredApps.value = current
    }

    fun removeConfiguredApp(packageName: String) {
        if (rejectIfTimerActive("Remove tracked app")) return
        configuredApps.value = configuredApps.value.filter { it.packageName != packageName }
    }

    fun updateConfiguredAppQuota(packageName: String, totalMinutes: Int) {
        if (rejectIfTimerActive("Change app quota")) return
        configuredApps.value = configuredApps.value.map {
            if (it.packageName == packageName) it.copy(quotaMinutes = totalMinutes.coerceAtLeast(0)) else it
        }
    }

    fun toggleWebEntertainmentGuard(enabled: Boolean, defaultQuotaMinutes: Int = 0) {
        if (rejectIfTimerActive("Toggle Web Entertainment Guard")) return
        val current = configuredApps.value.toMutableList()
        val exists = current.any { it.packageName == DistractionPresets.PACKAGE_WEB_ENTERTAINMENT }
        if (enabled && !exists) {
            current.add(
                0, // Place at top for immediate visibility
                TrackedApp(
                    packageName = DistractionPresets.PACKAGE_WEB_ENTERTAINMENT,
                    appName = DistractionPresets.NAME_WEB_ENTERTAINMENT,
                    quotaMinutes = defaultQuotaMinutes // 0m = 100% block, or customizable
                )
            )
            configuredApps.value = current
        } else if (!enabled && exists) {
            configuredApps.value = current.filter { it.packageName != DistractionPresets.PACKAGE_WEB_ENTERTAINMENT }
        }
    }

    fun startCycleWithThreeTimers(
        timer1ResetSeconds: Long,
        timer3ProgramSeconds: Long
    ) {
        if (rejectIfTimerActive("Start / overwrite commitment timers")) return
        viewModelScope.launch {
            val apps = configuredApps.value
            val started = repository.startCommitmentCycle(
                cycleResetIntervalSeconds = timer1ResetSeconds,
                totalProgramDurationSeconds = timer3ProgramSeconds,
                apps = apps
            )
            if (started) {
                LockInEnforcementService.start(getApplication())
            }
        }
    }

    fun unlockAndUninstall(onSuccess: () -> Unit, onBlocked: (remainingDays: Long, remainingHours: Long, remainingMins: Long) -> Unit) {
        viewModelScope.launch {
            val cycleVal = repository.getCycleSync()
            if (cycleVal?.isActive == true) {
                val remSec = cycleVal.programRemainingSeconds
                val days = remSec / 86400
                val hours = (remSec % 86400) / 3600
                val mins = (remSec % 3600) / 60
                onBlocked(days, hours, mins)
            } else {
                val ok = repository.unlockAndDeactivateAdmin()
                if (ok) onSuccess()
            }
        }
    }

    fun testSetYouTube1MinQuota() {
        if (rejectIfTimerActive("Modify YouTube quota")) return
        viewModelScope.launch {
            val ytApp = TrackedApp(
                packageName = "com.google.android.youtube",
                appName = "YouTube (Test Quota)",
                quotaMinutes = 1,
                usedSeconds = 0L,
                isBlocked = false
            )
            val ok = repository.addOrUpdateApp(ytApp)
            if (ok) {
                addOrUpdateConfiguredApp("com.google.android.youtube", "YouTube", 0, 1)
            }
        }
    }

    fun forceFinishCycleDebug() {
        viewModelScope.launch {
            repository.debugForceFinishCycle()
        }
    }

    fun simulateDailyResetDebug() {
        viewModelScope.launch {
            repository.debugSimulateDailyReset()
        }
    }
}
