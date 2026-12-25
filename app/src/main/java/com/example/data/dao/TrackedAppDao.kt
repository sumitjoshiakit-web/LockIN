package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.TrackedApp
import kotlinx.coroutines.flow.Flow

@Dao
interface TrackedAppDao {

    @Query("SELECT * FROM tracked_apps ORDER BY appName ASC")
    fun getAllTrackedApps(): Flow<List<TrackedApp>>

    @Query("SELECT * FROM tracked_apps")
    suspend fun getAllTrackedAppsSync(): List<TrackedApp>

    @Query("SELECT * FROM tracked_apps WHERE packageName = :packageName LIMIT 1")
    suspend fun getAppByPackage(packageName: String): TrackedApp?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateApp(app: TrackedApp)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateApps(apps: List<TrackedApp>)

    @Update
    suspend fun updateApp(app: TrackedApp)

    @Query("UPDATE tracked_apps SET usedSeconds = usedSeconds + :seconds WHERE packageName = :packageName")
    suspend fun incrementUsedSeconds(packageName: String, seconds: Long)

    @Query("UPDATE tracked_apps SET isBlocked = :blocked WHERE packageName = :packageName")
    suspend fun setBlockedStatus(packageName: String, blocked: Boolean)

    @Query("UPDATE tracked_apps SET usedSeconds = 0, isBlocked = 0")
    suspend fun resetAllUsageCounters()

    @Query("DELETE FROM tracked_apps WHERE packageName = :packageName")
    suspend fun deleteApp(packageName: String)

    @Query("DELETE FROM tracked_apps")
    suspend fun clearAll()
}
