package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.data.model.CommitmentCycle
import com.example.data.model.TrackedApp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest

data class UpdateIntegrityResult(
    val isTamperedOrUpdated: Boolean,
    val isAppBinaryUpdated: Boolean,
    val reason: String,
    val restoredCycle: CommitmentCycle?,
    val restoredApps: List<TrackedApp>?
)

class RedundantBackupManager(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_VAULT_NAME, Context.MODE_PRIVATE)

    fun getCurrentAppVersionSignature(): Pair<Long, Long> {
        return try {
            val pm = context.packageManager
            val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, 0)
            }
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pkgInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                pkgInfo.versionCode.toLong()
            }
            Pair(versionCode, pkgInfo.lastUpdateTime)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to read package info", e)
            Pair(0L, 0L)
        }
    }

    /**
     * Seals a brand new commitment contract together with the current app binary signature
     * (versionCode + lastUpdateTime) and a SHA-256 contract hash.
     */
    fun sealNewCommitment(cycle: CommitmentCycle, apps: List<TrackedApp>) {
        val (versionCode, lastUpdateTime) = getCurrentAppVersionSignature()
        writeVault(
            cycle = cycle,
            apps = apps,
            sealedVersionCode = versionCode,
            sealedLastUpdateTime = lastUpdateTime
        )
    }

    /**
     * Updates ongoing progress in the vault while preserving the original sealed app version
     * signature and refusing any regression in timer parameters or app usage.
     */
    fun backupCycleState(cycle: CommitmentCycle, apps: List<TrackedApp>) {
        val existingJson = readBackupJson()
        val (currentVersion, currentUpdateTime) = getCurrentAppVersionSignature()
        val sealedVersion = existingJson?.optLong("sealedVersionCode", currentVersion) ?: currentVersion
        val sealedUpdateTime = existingJson?.optLong("sealedLastUpdateTime", currentUpdateTime) ?: currentUpdateTime

        writeVault(
            cycle = cycle,
            apps = apps,
            sealedVersionCode = sealedVersion,
            sealedLastUpdateTime = sealedUpdateTime
        )
    }

    private fun writeVault(
        cycle: CommitmentCycle,
        apps: List<TrackedApp>,
        sealedVersionCode: Long,
        sealedLastUpdateTime: Long
    ) {
        try {
            val contractHash = computeContractHash(
                cycleResetIntervalSeconds = cycle.cycleResetIntervalSeconds,
                totalProgramDurationSeconds = cycle.totalProgramDurationSeconds,
                startWallClock = cycle.startWallClock,
                apps = apps
            )

            val json = JSONObject().apply {
                put("isActive", cycle.isActive)
                put("cycleResetIntervalSeconds", cycle.cycleResetIntervalSeconds)
                put("currentCycleElapsedSeconds", cycle.currentCycleElapsedSeconds)
                put("currentCycleNumber", cycle.currentCycleNumber)
                put("totalProgramDurationSeconds", cycle.totalProgramDurationSeconds)
                put("totalProgramElapsedSeconds", cycle.totalProgramElapsedSeconds)
                put("startElapsedRealtime", cycle.startElapsedRealtime)
                put("startWallClock", cycle.startWallClock)
                put("lastRecordedElapsedRealtime", cycle.lastRecordedElapsedRealtime)
                put("lastRecordedWallClock", cycle.lastRecordedWallClock)
                put("isEditWindowOpen", cycle.isEditWindowOpen)
                put("isDeviceAdminLocked", cycle.isDeviceAdminLocked)

                // Sealed binary & contract integrity anchors
                put("sealedVersionCode", sealedVersionCode)
                put("sealedLastUpdateTime", sealedLastUpdateTime)
                put("contractHash", contractHash)

                val appsArray = JSONArray()
                apps.forEach { app ->
                    val appObj = JSONObject().apply {
                        put("packageName", app.packageName)
                        put("appName", app.appName)
                        put("quotaMinutes", app.quotaMinutes)
                        put("usedSeconds", app.usedSeconds)
                        put("isBlocked", app.isBlocked)
                        put("isCustomPackage", app.isCustomPackage)
                    }
                    appsArray.put(appObj)
                }
                put("apps", appsArray)
                put("backupTimestamp", System.currentTimeMillis())
            }

            val jsonString = json.toString()

            // 1. Save in SharedPreferences
            prefs.edit().putString(KEY_VAULT_DATA, jsonString).commit()

            // 2. Redundant file in filesDir
            val backupFile1 = File(context.filesDir, "lockin_vault_primary.json")
            backupFile1.writeText(jsonString)

            // 3. Secondary file in external files or cache
            val externalDir = context.getExternalFilesDir(null) ?: context.cacheDir
            val backupFile2 = File(externalDir, "lockin_vault_redundant.json")
            backupFile2.writeText(jsonString)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to backup cycle state", e)
        }
    }

    fun hasActiveBackup(): Boolean {
        val data = readBackupJson() ?: return false
        return data.optBoolean("isActive", false)
    }

    /**
     * Verifies whether an app update or timer/quota modification occurred while a commitment is active.
     * If tampering or an app update is detected, returns the sealed backup so incoming modifications
     * are strictly rejected and original timers/usage are preserved.
     */
    fun checkUpdateAndContractIntegrity(
        currentCycle: CommitmentCycle?,
        currentApps: List<TrackedApp>
    ): UpdateIntegrityResult {
        val json = readBackupJson()
            ?: return UpdateIntegrityResult(false, false, "", null, null)

        val backupActive = json.optBoolean("isActive", false)
        if (!backupActive) {
            return UpdateIntegrityResult(false, false, "", null, null)
        }

        val restoredPair = restoreBackupFromJson(json)
            ?: return UpdateIntegrityResult(false, false, "", null, null)
        val sealedCycle = restoredPair.first
        val sealedApps = restoredPair.second

        val (currentVersion, currentUpdateTime) = getCurrentAppVersionSignature()
        val sealedVersion = json.optLong("sealedVersionCode", currentVersion)
        val sealedUpdateTime = json.optLong("sealedLastUpdateTime", currentUpdateTime)

        val binaryChanged = (sealedVersion > 0L && currentVersion > 0L && currentVersion != sealedVersion) ||
                (sealedUpdateTime > 0L && currentUpdateTime > 0L && currentUpdateTime != sealedUpdateTime)

        val reasons = mutableListOf<String>()

        if (binaryChanged) {
            reasons.add("App APK update/reinstall detected while timer is running (v$sealedVersion -> v$currentVersion)")
        }

        if (currentCycle == null || !currentCycle.isActive) {
            reasons.add("Active commitment cycle was cleared or deactivated")
        } else {
            if (currentCycle.totalProgramDurationSeconds != sealedCycle.totalProgramDurationSeconds) {
                reasons.add("Total program duration was modified")
            }
            if (currentCycle.cycleResetIntervalSeconds != sealedCycle.cycleResetIntervalSeconds) {
                reasons.add("Cycle reset window was modified")
            }
            if (currentCycle.totalProgramElapsedSeconds < sealedCycle.totalProgramElapsedSeconds) {
                reasons.add("Program elapsed time was rolled back")
            }
        }

        // Verify tracked apps & quotas weren't removed, loosened, or had usedSeconds reduced
        val currentMap = currentApps.associateBy { it.packageName }
        for (sealedApp in sealedApps) {
            val curr = currentMap[sealedApp.packageName]
            if (curr == null) {
                reasons.add("Tracked app '${sealedApp.appName}' was removed during active timer")
            } else {
                if (curr.quotaMinutes > sealedApp.quotaMinutes) {
                    reasons.add("Quota for '${sealedApp.appName}' was increased (${sealedApp.quotaMinutes}m -> ${curr.quotaMinutes}m)")
                }
                // Only flag usedSeconds rollback within the same cycle number
                if (currentCycle != null &&
                    currentCycle.currentCycleNumber == sealedCycle.currentCycleNumber &&
                    curr.usedSeconds < sealedApp.usedSeconds
                ) {
                    reasons.add("Usage time for '${sealedApp.appName}' was reduced")
                }
            }
        }

        if (reasons.isEmpty()) {
            return UpdateIntegrityResult(false, false, "", null, null)
        }

        // Merge: always enforce original sealed contract & keep the higher usedSeconds / elapsedSeconds
        val safeCycle = if (currentCycle != null &&
            currentCycle.isActive &&
            currentCycle.totalProgramDurationSeconds == sealedCycle.totalProgramDurationSeconds &&
            currentCycle.cycleResetIntervalSeconds == sealedCycle.cycleResetIntervalSeconds &&
            currentCycle.totalProgramElapsedSeconds >= sealedCycle.totalProgramElapsedSeconds
        ) {
            currentCycle.copy(isActive = true, isEditWindowOpen = false, isDeviceAdminLocked = true)
        } else {
            sealedCycle.copy(isActive = true, isEditWindowOpen = false, isDeviceAdminLocked = true)
        }

        val safeApps = sealedApps.map { sealedApp ->
            val curr = currentMap[sealedApp.packageName]
            val sameCycle = currentCycle?.currentCycleNumber == sealedCycle.currentCycleNumber
            val preservedUsed = if (curr != null && sameCycle) {
                maxOf(sealedApp.usedSeconds, curr.usedSeconds)
            } else {
                sealedApp.usedSeconds
            }
            val quotaSeconds = sealedApp.quotaMinutes * 60L
            sealedApp.copy(
                usedSeconds = preservedUsed,
                isBlocked = sealedApp.isBlocked || preservedUsed >= quotaSeconds
            )
        }

        return UpdateIntegrityResult(
            isTamperedOrUpdated = true,
            isAppBinaryUpdated = binaryChanged,
            reason = reasons.joinToString("; "),
            restoredCycle = safeCycle,
            restoredApps = safeApps
        )
    }

    /**
     * Acknowledge current binary signature ONLY after force-restoring the sealed active state,
     * so we don't loop alerts infinitely while keeping the sealed timers & quotas intact.
     */
    fun rebindBinarySignatureKeepingSealedContract(cycle: CommitmentCycle, apps: List<TrackedApp>) {
        val (currentVersion, currentUpdateTime) = getCurrentAppVersionSignature()
        writeVault(
            cycle = cycle,
            apps = apps,
            sealedVersionCode = currentVersion,
            sealedLastUpdateTime = currentUpdateTime
        )
    }

    fun restoreBackup(): Pair<CommitmentCycle, List<TrackedApp>>? {
        val json = readBackupJson() ?: return null
        return restoreBackupFromJson(json)
    }

    private fun restoreBackupFromJson(json: JSONObject): Pair<CommitmentCycle, List<TrackedApp>>? {
        return try {
            val cycle = CommitmentCycle(
                id = 1,
                isActive = json.optBoolean("isActive", false),
                cycleResetIntervalSeconds = json.optLong("cycleResetIntervalSeconds", 24 * 3600L),
                currentCycleElapsedSeconds = json.optLong("currentCycleElapsedSeconds", 0L),
                currentCycleNumber = json.optInt("currentCycleNumber", 1),
                totalProgramDurationSeconds = json.optLong("totalProgramDurationSeconds", 7 * 24 * 3600L),
                totalProgramElapsedSeconds = json.optLong("totalProgramElapsedSeconds", 0L),
                startElapsedRealtime = json.optLong("startElapsedRealtime", 0L),
                startWallClock = json.optLong("startWallClock", 0L),
                lastRecordedElapsedRealtime = json.optLong("lastRecordedElapsedRealtime", 0L),
                lastRecordedWallClock = json.optLong("lastRecordedWallClock", 0L),
                isEditWindowOpen = json.optBoolean("isEditWindowOpen", true),
                isDeviceAdminLocked = json.optBoolean("isDeviceAdminLocked", false)
            )

            val apps = mutableListOf<TrackedApp>()
            val appsArray = json.optJSONArray("apps")
            if (appsArray != null) {
                for (i in 0 until appsArray.length()) {
                    val item = appsArray.getJSONObject(i)
                    apps.add(
                        TrackedApp(
                            packageName = item.getString("packageName"),
                            appName = item.getString("appName"),
                            quotaMinutes = item.getInt("quotaMinutes"),
                            usedSeconds = item.optLong("usedSeconds", 0L),
                            isBlocked = item.optBoolean("isBlocked", false),
                            isCustomPackage = item.optBoolean("isCustomPackage", false)
                        )
                    )
                }
            }
            Pair(cycle, apps)
        } catch (e: Exception) {
            Log.e(TAG, "Error restoring backup", e)
            null
        }
    }

    private fun readBackupJson(): JSONObject? {
        // Try Prefs first
        prefs.getString(KEY_VAULT_DATA, null)?.let {
            try { return JSONObject(it) } catch (_: Exception) {}
        }

        // Try primary file
        val backupFile1 = File(context.filesDir, "lockin_vault_primary.json")
        if (backupFile1.exists()) {
            try { return JSONObject(backupFile1.readText()) } catch (_: Exception) {}
        }

        // Try redundant file
        val externalDir = context.getExternalFilesDir(null) ?: context.cacheDir
        val backupFile2 = File(externalDir, "lockin_vault_redundant.json")
        if (backupFile2.exists()) {
            try { return JSONObject(backupFile2.readText()) } catch (_: Exception) {}
        }

        return null
    }

    fun clearBackup() {
        prefs.edit().clear().commit()
        File(context.filesDir, "lockin_vault_primary.json").delete()
        val externalDir = context.getExternalFilesDir(null) ?: context.cacheDir
        File(externalDir, "lockin_vault_redundant.json").delete()
    }

    companion object {
        private const val TAG = "RedundantBackupManager"
        private const val PREFS_VAULT_NAME = "lockin_secure_vault"
        private const val KEY_VAULT_DATA = "vault_cycle_data"

        fun computeContractHash(
            cycleResetIntervalSeconds: Long,
            totalProgramDurationSeconds: Long,
            startWallClock: Long,
            apps: List<TrackedApp>
        ): String {
            val raw = buildString {
                append(cycleResetIntervalSeconds).append('|')
                append(totalProgramDurationSeconds).append('|')
                append(startWallClock).append('|')
                apps.sortedBy { it.packageName }.forEach {
                    append(it.packageName).append(':').append(it.quotaMinutes).append(';')
                }
            }
            return try {
                val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray())
                digest.joinToString("") { "%02x".format(it) }
            } catch (_: Exception) {
                raw.hashCode().toString()
            }
        }
    }
}
