package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "commitment_cycle")
data class CommitmentCycle(
    @PrimaryKey
    val id: Int = 1,
    val isActive: Boolean = false,

    // Timer 1: Recurring Cycle Reset Window (e.g. 24 hours, or custom days + hrs + mins)
    val cycleResetIntervalSeconds: Long = 24 * 3600L,
    val currentCycleElapsedSeconds: Long = 0L,
    val currentCycleNumber: Int = 1,

    // Timer 3: Overall Program Duration / Campaign Duration (e.g. 7 days, or custom days + hrs + mins)
    val totalProgramDurationSeconds: Long = 7 * 24 * 3600L,
    val totalProgramElapsedSeconds: Long = 0L,

    // Trusted Clock Anchors
    val startElapsedRealtime: Long = 0L,
    val startWallClock: Long = 0L,
    val lastRecordedElapsedRealtime: Long = 0L,
    val lastRecordedWallClock: Long = 0L,

    val isEditWindowOpen: Boolean = true,
    val isDeviceAdminLocked: Boolean = false
) {
    fun getEffectiveProgramElapsedSeconds(): Long {
        if (!isActive) return 0L
        val now = try { android.os.SystemClock.elapsedRealtime() } catch (_: Throwable) { 0L }
        return if (now > 0 && lastRecordedElapsedRealtime > 0 && now >= lastRecordedElapsedRealtime) {
            val liveOffset = (now - lastRecordedElapsedRealtime) / 1000L
            totalProgramElapsedSeconds + liveOffset
        } else {
            totalProgramElapsedSeconds
        }
    }

    // Timer 3: Remaining seconds until entire program commitment finishes (Live monotonic precision)
    val programRemainingSeconds: Long
        get() {
            if (!isActive) return 0L
            return (totalProgramDurationSeconds - getEffectiveProgramElapsedSeconds()).coerceAtLeast(0L)
        }

    val currentCycleElapsedSecondsComputed: Long
        get() {
            if (!isActive || cycleResetIntervalSeconds <= 0L) return 0L
            return getEffectiveProgramElapsedSeconds() % cycleResetIntervalSeconds
        }

    // Timer 1: Remaining seconds until daily/cycle quotas reset (Live monotonic precision)
    val cycleRemainingSeconds: Long
        get() {
            if (!isActive) return 0L
            return (cycleResetIntervalSeconds - currentCycleElapsedSecondsComputed).coerceAtLeast(0L)
        }

    val programProgressFraction: Float
        get() {
            if (!isActive || totalProgramDurationSeconds <= 0L) return 0f
            return (getEffectiveProgramElapsedSeconds().toFloat() / totalProgramDurationSeconds.toFloat()).coerceIn(0f, 1f)
        }

    val cycleProgressFraction: Float
        get() {
            if (!isActive || cycleResetIntervalSeconds <= 0L) return 0f
            return (currentCycleElapsedSecondsComputed.toFloat() / cycleResetIntervalSeconds.toFloat()).coerceIn(0f, 1f)
        }

    val totalEstimatedCycles: Int
        get() {
            if (cycleResetIntervalSeconds <= 0) return 1
            return ((totalProgramDurationSeconds + cycleResetIntervalSeconds - 1) / cycleResetIntervalSeconds).toInt().coerceAtLeast(1)
        }
}
