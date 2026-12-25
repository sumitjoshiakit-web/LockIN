package com.example.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.data.model.TamperLog
import kotlinx.coroutines.flow.Flow

@Dao
interface TamperLogDao {

    @Query("SELECT * FROM tamper_logs ORDER BY timestamp DESC LIMIT 100")
    fun getAllLogs(): Flow<List<TamperLog>>

    @Insert
    suspend fun insertLog(log: TamperLog)

    @Query("DELETE FROM tamper_logs")
    suspend fun clearLogs()
}
