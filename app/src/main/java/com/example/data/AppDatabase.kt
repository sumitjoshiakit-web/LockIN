package com.example.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.CommitmentCycleDao
import com.example.data.dao.TamperLogDao
import com.example.data.dao.TrackedAppDao
import com.example.data.model.CommitmentCycle
import com.example.data.model.TamperLog
import com.example.data.model.TrackedApp

@Database(
    entities = [
        TrackedApp::class,
        CommitmentCycle::class,
        TamperLog::class
    ],
    version = 4,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun trackedAppDao(): TrackedAppDao
    abstract fun commitmentCycleDao(): CommitmentCycleDao
    abstract fun tamperLogDao(): TamperLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        /**
         * Non-destructive migration from version 3 to 4:
         * Preserves active commitment timers and removes pause columns cleanly
         * so an app update can never wipe an active commitment cycle.
         */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `commitment_cycle_new` (
                        `id` INTEGER NOT NULL,
                        `isActive` INTEGER NOT NULL,
                        `cycleResetIntervalSeconds` INTEGER NOT NULL,
                        `currentCycleElapsedSeconds` INTEGER NOT NULL,
                        `currentCycleNumber` INTEGER NOT NULL,
                        `totalProgramDurationSeconds` INTEGER NOT NULL,
                        `totalProgramElapsedSeconds` INTEGER NOT NULL,
                        `startElapsedRealtime` INTEGER NOT NULL,
                        `startWallClock` INTEGER NOT NULL,
                        `lastRecordedElapsedRealtime` INTEGER NOT NULL,
                        `lastRecordedWallClock` INTEGER NOT NULL,
                        `isEditWindowOpen` INTEGER NOT NULL,
                        `isDeviceAdminLocked` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO `commitment_cycle_new` (
                        `id`, `isActive`, `cycleResetIntervalSeconds`, `currentCycleElapsedSeconds`,
                        `currentCycleNumber`, `totalProgramDurationSeconds`, `totalProgramElapsedSeconds`,
                        `startElapsedRealtime`, `startWallClock`, `lastRecordedElapsedRealtime`,
                        `lastRecordedWallClock`, `isEditWindowOpen`, `isDeviceAdminLocked`
                    )
                    SELECT
                        `id`, `isActive`, `cycleResetIntervalSeconds`, `currentCycleElapsedSeconds`,
                        `currentCycleNumber`, `totalProgramDurationSeconds`, `totalProgramElapsedSeconds`,
                        `startElapsedRealtime`, `startWallClock`, `lastRecordedElapsedRealtime`,
                        `lastRecordedWallClock`, `isEditWindowOpen`, `isDeviceAdminLocked`
                    FROM `commitment_cycle`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE `commitment_cycle`")
                db.execSQL("ALTER TABLE `commitment_cycle_new` RENAME TO `commitment_cycle`")
            }
        }

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "lockin_database.db"
                )
                    .addMigrations(MIGRATION_3_4)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
