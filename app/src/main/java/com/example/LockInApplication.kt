package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import com.example.data.AppDatabase
import com.example.data.LockInRepository
import com.example.data.RedundantBackupManager

class LockInApplication : Application() {

    lateinit var database: AppDatabase
        private set

    lateinit var repository: LockInRepository
        private set

    lateinit var backupManager: RedundantBackupManager
        private set

    override fun onCreate() {
        super.onCreate()
        instance = this

        database = AppDatabase.getInstance(this)
        backupManager = RedundantBackupManager(this)
        repository = LockInRepository(database, backupManager, this)

        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ENFORCEMENT_ID,
                "LockIn Active Enforcement",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows active commitment cycle progress and quota status"
                setShowBadge(false)
            }

            val alertChannel = NotificationChannel(
                CHANNEL_ALERTS_ID,
                "LockIn Security Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for anti-tamper triggers and quota exhaustion"
            }

            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
            notificationManager.createNotificationChannel(alertChannel)
        }
    }

    companion object {
        const val CHANNEL_ENFORCEMENT_ID = "lockin_enforcement_channel"
        const val CHANNEL_ALERTS_ID = "lockin_alerts_channel"

        lateinit var instance: LockInApplication
            private set
    }
}
