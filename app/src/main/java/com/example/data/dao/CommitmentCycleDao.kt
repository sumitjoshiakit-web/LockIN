package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.model.CommitmentCycle
import kotlinx.coroutines.flow.Flow

@Dao
interface CommitmentCycleDao {

    @Query("SELECT * FROM commitment_cycle WHERE id = 1 LIMIT 1")
    fun getCycle(): Flow<CommitmentCycle?>

    @Query("SELECT * FROM commitment_cycle WHERE id = 1 LIMIT 1")
    suspend fun getCycleSync(): CommitmentCycle?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdate(cycle: CommitmentCycle)

    @Update
    suspend fun update(cycle: CommitmentCycle)

    @Query("UPDATE commitment_cycle SET isActive = 0, isEditWindowOpen = 1, isDeviceAdminLocked = 0 WHERE id = 1")
    suspend fun finishCycleAndOpenEditWindow()
}
