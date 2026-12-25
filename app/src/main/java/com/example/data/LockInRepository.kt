package com.example.data

import android.content.Context
import android.os.SystemClock
import com.example.data.model.CommitmentCycle
import com.example.data.model.TamperLog
import com.example.data.model.TrackedApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LockInRepository(
    private val database: AppDatabase,
    private val backupManager: RedundantBackupManager,
    private val context: Context
) {
    private val trackedAppDao = database.trackedAppDao()
    private val cycleDao = database.commitmentCycleDao()
    private val tamperLogDao = database.tamperLogDao()
    private val repoScope = CoroutineScope(Dispatchers.IO)

    private val _updateRejectionAlert = MutableStateFlow<String?>(null)
    val updateRejectionAlert: StateFlow<String?> = _updateRejectionAlert.asStateFlow()

    init {
        // Strict startup integrity check: reject any unauthorized update or DB reset
        repoScope.launch {
            checkAndRestoreIntegrity()
        }
    }

    val trackedAppsFlow: Flow<List<TrackedApp>> = trackedAppDao.getAllTrackedApps()
    val cycleFlow: Flow<CommitmentCycle?> = cycleDao.getCycle()
    val tamperLogsFlow: Flow<List<TamperLog>> = tamperLogDao.getAllLogs()

    fun emitRejectionAlert(message: String) {
        _updateRejectionAlert.value = message
    }

    fun clearRejectionAlert() {
        _updateRejectionAlert.value = null
    }

    private suspend fun checkAndRestoreIntegrity() = withContext(Dispatchers.IO) {
        val currentCycle = cycleDao.getCycleSync()
        val currentApps = trackedAppDao.getAllTrackedAppsSync()

        // 1. Verify against sealed backup vault (detects APK updates, DB clears, quota/usage tampering)
        val integrity = backupManager.checkUpdateAndContractIntegrity(currentCycle, currentApps)
        if (integrity.isTamperedOrUpdated && integrity.restoredCycle != null && integrity.restoredApps != null) {
            cycleDao.insertOrUpdate(integrity.restoredCycle)
            trackedAppDao.clearAll()
            trackedAppDao.insertOrUpdateApps(integrity.restoredApps)
            backupManager.rebindBinarySignatureKeepingSealedContract(
                integrity.restoredCycle,
                integrity.restoredApps
            )

            val eventCode = if (integrity.isAppBinaryUpdated) "APP_UPDATE_REJECTED" else "TAMPER_UPDATE_REJECTED"
            val alertMsg = if (integrity.isAppBinaryUpdated) {
                "App Update Rejected! Timer is actively running (${integrity.reason}). All incoming changes to timers and app usage were rejected and your original commitment remains locked."
            } else {
                "Unauthorized Modification Rejected! (${integrity.reason}). Sealed commitment timers and usage counters have been restored."
            }

            logTamper(
                eventType = eventCode,
                description = integrity.reason,
                actionTaken = "Incoming update rejected; sealed timers & app usage restored"
            )
            _updateRejectionAlert.value = alertMsg
            return@withContext
        }

        // 2. Fallback: initial creation of default cycle entity if DB is empty and no active backup exists
        if (currentCycle == null) {
            val restored = backupManager.restoreBackup()
            if (restored != null && restored.first.isActive) {
                cycleDao.insertOrUpdate(restored.first)
                trackedAppDao.insertOrUpdateApps(restored.second)
                logTamper(
                    eventType = "INTEGRITY_RESTORED",
                    description = "Active commitment cycle was restored from redundant backup vault.",
                    actionTaken = "Enforcement resumed without loss of state"
                )
            } else {
                cycleDao.insertOrUpdate(
                    CommitmentCycle(
                        id = 1,
                        isActive = false,
                        cycleResetIntervalSeconds = 24 * 3600L,
                        totalProgramDurationSeconds = 7 * 24 * 3600L,
                        isEditWindowOpen = true,
                        isDeviceAdminLocked = false
                    )
                )
            }
        }
    }

    /**
     * Publicly callable verification hook invoked on package replacement or watchdog ticks.
     * Returns true if an unauthorized app update or timer tamper was detected and rejected.
     */
    suspend fun verifyAndRejectUnauthorizedUpdate(source: String): Boolean = withContext(Dispatchers.IO) {
        val currentCycle = cycleDao.getCycleSync()
        val currentApps = trackedAppDao.getAllTrackedAppsSync()
        val integrity = backupManager.checkUpdateAndContractIntegrity(currentCycle, currentApps)

        if (integrity.isTamperedOrUpdated && integrity.restoredCycle != null && integrity.restoredApps != null) {
            cycleDao.insertOrUpdate(integrity.restoredCycle)
            trackedAppDao.clearAll()
            trackedAppDao.insertOrUpdateApps(integrity.restoredApps)
            backupManager.rebindBinarySignatureKeepingSealedContract(
                integrity.restoredCycle,
                integrity.restoredApps
            )

            logTamper(
                eventType = "APP_UPDATE_REJECTED",
                description = "[$source] ${integrity.reason}",
                actionTaken = "Update changes strictly rejected; sealed timers & app usage enforced"
            )
            _updateRejectionAlert.value =
                "Update Rejected! An attempt to update or modify LockIn while the timer is active was blocked. Original timers and app usage remain strictly enforced."
            return@withContext true
        }
        return@withContext false
    }

    /**
     * Starts a new commitment cycle. Strictly rejected if a cycle is already active!
     */
    suspend fun startCommitmentCycle(
        cycleResetIntervalSeconds: Long,
        totalProgramDurationSeconds: Long,
        apps: List<TrackedApp>
    ): Boolean = withContext(Dispatchers.IO) {
        val existingCycle = cycleDao.getCycleSync()
        if (existingCycle?.isActive == true || backupManager.hasActiveBackup()) {
            logTamper(
                eventType = "TIMER_UPDATE_REJECTED",
                description = "Attempted to overwrite or update an already active commitment cycle.",
                actionTaken = "Update strictly rejected while timer is running"
            )
            _updateRejectionAlert.value =
                "Update Rejected! A commitment timer is already active. You cannot modify timers, quotas, or start a new cycle until the current timer completes."
            return@withContext false
        }

        val nowElapsed = SystemClock.elapsedRealtime()
        val nowWall = System.currentTimeMillis()

        val newCycle = CommitmentCycle(
            id = 1,
            isActive = true,
            cycleResetIntervalSeconds = cycleResetIntervalSeconds,
            currentCycleElapsedSeconds = 0L,
            currentCycleNumber = 1,
            totalProgramDurationSeconds = totalProgramDurationSeconds,
            totalProgramElapsedSeconds = 0L,
            startElapsedRealtime = nowElapsed,
            startWallClock = nowWall,
            lastRecordedElapsedRealtime = nowElapsed,
            lastRecordedWallClock = nowWall,
            isEditWindowOpen = false,
            isDeviceAdminLocked = true
        )

        // Reset usage counters on all tracked apps
        val preparedApps = apps.map { it.copy(usedSeconds = 0L, isBlocked = false) }

        cycleDao.insertOrUpdate(newCycle)
        trackedAppDao.clearAll()
        trackedAppDao.insertOrUpdateApps(preparedApps)

        // Cryptographically seal the contract + binary version signature into redundant storage
        backupManager.sealNewCommitment(newCycle, preparedApps)

        val resetHours = cycleResetIntervalSeconds / 3600
        val programDays = totalProgramDurationSeconds / 86400
        logTamper(
            eventType = "CYCLE_LOCKED",
            description = "Commitment sealed for $programDays days total. Daily reset every $resetHours hours. ${apps.size} apps tracked.",
            actionTaken = "All timer edits & app updates locked until program completes"
        )
        return@withContext true
    }

    suspend fun tickCycleProgress(deltaSeconds: Long): Boolean = withContext(Dispatchers.IO) {
        if (deltaSeconds < 0L) return@withContext false
        val cycle = cycleDao.getCycleSync() ?: return@withContext false
        if (!cycle.isActive) return@withContext false

        val currentElapsed = SystemClock.elapsedRealtime()
        val currentWall = System.currentTimeMillis()

        val newProgramElapsed = cycle.totalProgramElapsedSeconds + deltaSeconds
        val newCycleElapsed = cycle.currentCycleElapsedSeconds + deltaSeconds

        // 1. Check if Timer 3 (Total Program Duration) has finished
        if (newProgramElapsed >= cycle.totalProgramDurationSeconds) {
            cycleDao.finishCycleAndOpenEditWindow()
            trackedAppDao.resetAllUsageCounters()
            backupManager.clearBackup()

            logTamper(
                eventType = "PROGRAM_COMPLETED",
                description = "Entire commitment program completed successfully! (${cycle.totalProgramDurationSeconds / 86400} days)",
                actionTaken = "Edit window opened; quotas and limits reset"
            )
            return@withContext true
        }

        // 2. Check if Timer 1 (Cycle Reset Interval, e.g. 24h) has elapsed
        if (newCycleElapsed >= cycle.cycleResetIntervalSeconds) {
            val cyclesPassed = (newCycleElapsed / cycle.cycleResetIntervalSeconds).toInt().coerceAtLeast(1)
            val overflow = newCycleElapsed % cycle.cycleResetIntervalSeconds
            val nextCycleNum = cycle.currentCycleNumber + cyclesPassed

            // RESET ALL USAGE COUNTERS & UNBLOCK ALL APPS FOR NEXT CYCLE
            trackedAppDao.resetAllUsageCounters()

            val updated = cycle.copy(
                totalProgramElapsedSeconds = newProgramElapsed,
                currentCycleElapsedSeconds = overflow,
                currentCycleNumber = nextCycleNum,
                lastRecordedElapsedRealtime = currentElapsed,
                lastRecordedWallClock = currentWall
            )
            cycleDao.update(updated)
            val apps = trackedAppDao.getAllTrackedAppsSync()
            backupManager.backupCycleState(updated, apps)

            logTamper(
                eventType = "DAILY_RESET",
                description = "Cycle reset window elapsed ($cyclesPassed cycle(s) passed). Starting cycle #$nextCycleNum. App quotas refreshed to 0.",
                actionTaken = "All quotas renewed for the next cycle window"
            )
            return@withContext false
        } else {
            // Normal increment tick
            val updated = cycle.copy(
                totalProgramElapsedSeconds = newProgramElapsed,
                currentCycleElapsedSeconds = newCycleElapsed,
                lastRecordedElapsedRealtime = currentElapsed,
                lastRecordedWallClock = currentWall
            )
            cycleDao.update(updated)
            val apps = trackedAppDao.getAllTrackedAppsSync()
            backupManager.backupCycleState(updated, apps)
            return@withContext false
        }
    }

    suspend fun recordAppUsage(packageName: String, deltaSeconds: Long): Boolean = withContext(Dispatchers.IO) {
        if (deltaSeconds <= 0L) return@withContext false
        val app = trackedAppDao.getAppByPackage(packageName) ?: return@withContext false
        val newUsed = app.usedSeconds + deltaSeconds
        val quotaSeconds = app.quotaMinutes * 60L
        val isNowBlocked = newUsed >= quotaSeconds

        trackedAppDao.incrementUsedSeconds(packageName, deltaSeconds)
        if (isNowBlocked && !app.isBlocked) {
            trackedAppDao.setBlockedStatus(packageName, true)
            logTamper(
                eventType = "QUOTA_EXHAUSTED",
                description = "${app.appName} used ${app.quotaMinutes}m quota in current cycle.",
                actionTaken = "App blocked until next cycle window reset"
            )
        }
        return@withContext isNowBlocked
    }

    suspend fun getApp(packageName: String): TrackedApp? = withContext(Dispatchers.IO) {
        trackedAppDao.getAppByPackage(packageName)
    }

    suspend fun getAllTrackedAppsSync(): List<TrackedApp> = withContext(Dispatchers.IO) {
        trackedAppDao.getAllTrackedAppsSync()
    }

    suspend fun addOrUpdateApp(app: TrackedApp): Boolean = withContext(Dispatchers.IO) {
        val cycle = cycleDao.getCycleSync()
        if (cycle?.isActive == true || backupManager.hasActiveBackup()) {
            logTamper(
                eventType = "TIMER_UPDATE_REJECTED",
                description = "Attempted to add or edit app '${app.appName}' while timer is active.",
                actionTaken = "Update rejected"
            )
            _updateRejectionAlert.value =
                "Update Rejected! Cannot modify '${app.appName}' quota while a commitment timer is active."
            return@withContext false
        }
        trackedAppDao.insertOrUpdateApp(app)
        return@withContext true
    }

    suspend fun removeApp(packageName: String): Boolean = withContext(Dispatchers.IO) {
        val cycle = cycleDao.getCycleSync()
        if (cycle?.isActive == true || backupManager.hasActiveBackup()) {
            logTamper(
                eventType = "TIMER_UPDATE_REJECTED",
                description = "Attempted to remove tracked app $packageName while timer is active.",
                actionTaken = "Removal rejected"
            )
            _updateRejectionAlert.value =
                "Update Rejected! Cannot remove tracked apps while a commitment timer is active."
            return@withContext false
        }
        trackedAppDao.deleteApp(packageName)
        return@withContext true
    }

    suspend fun unlockAndDeactivateAdmin(): Boolean = withContext(Dispatchers.IO) {
        val cycle = cycleDao.getCycleSync()
        if (cycle?.isActive == true || backupManager.hasActiveBackup()) {
            logTamper(
                eventType = "UNINSTALL_BLOCKED",
                description = "Attempted to unlock or deactivate admin while commitment program is active.",
                actionTaken = "Device Admin locked until program finishes"
            )
            return@withContext false
        }
        cycleDao.finishCycleAndOpenEditWindow()
        backupManager.clearBackup()
        return@withContext true
    }

    suspend fun logTamper(eventType: String, description: String, actionTaken: String) = withContext(Dispatchers.IO) {
        tamperLogDao.insertLog(
            TamperLog(
                eventType = eventType,
                description = description,
                actionTaken = actionTaken
            )
        )
    }

    suspend fun getCycleSync(): CommitmentCycle? = withContext(Dispatchers.IO) {
        cycleDao.getCycleSync()
    }

    /**
     * Strictly rejected while a commitment timer is active so Diagnostics cannot be abused to bypass timers!
     */
    suspend fun debugForceFinishCycle(): Boolean = withContext(Dispatchers.IO) {
        val cycle = cycleDao.getCycleSync()
        if (cycle?.isActive == true || backupManager.hasActiveBackup()) {
            logTamper(
                eventType = "TIMER_UPDATE_REJECTED",
                description = "Attempted to force-finish active commitment timer via Diagnostics.",
                actionTaken = "Rejected — active timer cannot be ended early"
            )
            _updateRejectionAlert.value =
                "Update Rejected! Active commitment timers cannot be force-finished or reset until the contract naturally completes."
            return@withContext false
        }
        cycleDao.finishCycleAndOpenEditWindow()
        trackedAppDao.resetAllUsageCounters()
        backupManager.clearBackup()
        return@withContext true
    }

    /**
     * Strictly rejected while a commitment timer is active so quotas cannot be artificially reset!
     */
    suspend fun debugSimulateDailyReset(): Boolean = withContext(Dispatchers.IO) {
        val cycle = cycleDao.getCycleSync()
        if (cycle?.isActive == true || backupManager.hasActiveBackup()) {
            logTamper(
                eventType = "TIMER_UPDATE_REJECTED",
                description = "Attempted to simulate quota reset while commitment timer is active.",
                actionTaken = "Rejected — app time usage cannot be tampered with"
            )
            _updateRejectionAlert.value =
                "Update Rejected! App usage quotas cannot be manually reset while a commitment timer is active."
            return@withContext false
        }
        return@withContext false
    }
}
