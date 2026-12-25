package com.example.data.model

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tracked_apps")
data class TrackedApp(
    @PrimaryKey
    val packageName: String,
    val appName: String,
    val quotaMinutes: Int, // Timer 2: Quota per cycle in minutes
    val usedSeconds: Long = 0L,
    val isBlocked: Boolean = false,
    val isCustomPackage: Boolean = false,
    val lastActiveTimestamp: Long = 0L
) {
    val usedMinutes: Int
        get() = (usedSeconds / 60).toInt()

    val remainingSeconds: Long
        get() = ((quotaMinutes * 60L) - usedSeconds).coerceAtLeast(0L)

    val remainingMinutes: Int
        get() = (remainingSeconds / 60).toInt()

    val progressFraction: Float
        get() = if (quotaMinutes <= 0) 1f else (usedSeconds.toFloat() / (quotaMinutes * 60f)).coerceIn(0f, 1f)

    val isQuotaExceeded: Boolean
        get() = usedSeconds >= (quotaMinutes * 60L)

    val quotaHours: Int
        get() = quotaMinutes / 60

    val quotaRemainingMinutesPart: Int
        get() = quotaMinutes % 60

    val formattedQuota: String
        get() {
            val h = quotaHours
            val m = quotaRemainingMinutesPart
            return when {
                h == 0 && m == 0 -> "0m (Strict Block)"
                h > 0 && m > 0 -> "${h}h ${m}m"
                h > 0 -> "${h}h"
                else -> "${m}m"
            }
        }

    val formattedUsed: String
        get() {
            val usedM = usedMinutes
            val h = usedM / 60
            val m = usedM % 60
            return when {
                h > 0 && m > 0 -> "${h}h ${m}m"
                h > 0 -> "${h}h"
                else -> "${m}m"
            }
        }
}
