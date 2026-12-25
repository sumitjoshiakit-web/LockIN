package com.example.ui.onboarding

import android.app.Activity
import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import com.example.receiver.LockInDeviceAdminReceiver
import com.example.service.LockInAccessibilityService

data class PermissionItem(
    val id: String,
    val title: String,
    val description: String,
    val isGranted: Boolean,
    val openSettingsAction: (Context) -> Unit
)

object PermissionsHelper {

    private const val TAG = "PermissionsHelper"

    fun findActivity(context: Context): Activity? {
        var ctx = context
        while (ctx is ContextWrapper) {
            if (ctx is Activity) return ctx
            ctx = ctx.baseContext
        }
        return null
    }

    fun checkUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                android.os.Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun checkAccessibility(context: Context): Boolean {
        if (LockInAccessibilityService.isRunning) return true
        val expectedServiceName = "${context.packageName}/${LockInAccessibilityService::class.java.canonicalName}"
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: ""
        return enabledServices.contains(context.packageName)
    }

    fun checkDeviceAdmin(context: Context): Boolean {
        val dpm = context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val adminComponent = ComponentName(context, LockInDeviceAdminReceiver::class.java)
        return dpm.isAdminActive(adminComponent)
    }

    fun checkBatteryExemption(context: Context): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        return pm.isIgnoringBatteryOptimizations(context.packageName)
    }

    fun checkNotifications(context: Context): Boolean {
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    fun getDeviceAdminIntent(context: Context): Intent {
        val adminComponent = ComponentName(context, LockInDeviceAdminReceiver::class.java)
        // CRITICAL: Do NOT set FLAG_ACTIVITY_NEW_TASK on ACTION_ADD_DEVICE_ADMIN.
        // Android's DeviceAdminAdd activity explicitly checks and calls finish() if FLAG_ACTIVITY_NEW_TASK is present!
        return Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
            putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, adminComponent)
            putExtra(
                DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                "LockIn requires Device Admin status to lock uninstallation during active commitment cycles."
            )
        }
    }

    fun openDeviceAdminSettings(context: Context) {
        val intent = getDeviceAdminIntent(context)
        val activity = findActivity(context)
        try {
            if (activity != null) {
                activity.startActivity(intent)
            } else {
                context.startActivity(intent)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to launch ACTION_ADD_DEVICE_ADMIN directly, opening Device Admin settings", e)
            try {
                // Fallback directly to the system Device Admin list
                val fallbackIntent = Intent("android.settings.DEVICE_ADMIN_SETTINGS").apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(fallbackIntent)
            } catch (e2: Exception) {
                val secIntent = Intent(Settings.ACTION_SECURITY_SETTINGS).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK
                }
                context.startActivity(secIntent)
            }
        }
    }

    fun getPermissionsList(context: Context): List<PermissionItem> {
        return listOf(
            PermissionItem(
                id = "usage_access",
                title = "Usage Access",
                description = "Required to track per-app active time quotas.",
                isGranted = checkUsageAccess(context),
                openSettingsAction = { ctx ->
                    try {
                        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        ctx.startActivity(intent)
                    } catch (e: Exception) {
                        Log.e(TAG, "Could not open usage access settings", e)
                    }
                }
            ),
            PermissionItem(
                id = "accessibility",
                title = "Scoped Accessibility Guard",
                description = "Strictly scoped to tracked distraction apps, browsers & settings. Banking & UPI apps (Google Pay, PhonePe, Paytm) are completely excluded.",
                isGranted = checkAccessibility(context),
                openSettingsAction = { ctx ->
                    try {
                        val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        ctx.startActivity(intent)
                    } catch (e: Exception) {
                        Log.e(TAG, "Could not open accessibility settings", e)
                    }
                }
            ),
            PermissionItem(
                id = "device_admin",
                title = "Device Administrator",
                description = "Prevents premature app uninstallation while a commitment cycle is actively running.",
                isGranted = checkDeviceAdmin(context),
                openSettingsAction = { ctx ->
                    openDeviceAdminSettings(ctx)
                }
            ),
            PermissionItem(
                id = "battery_exemption",
                title = "Battery Optimization Exemption",
                description = "Prevents OEM OS from killing the enforcement service in the background.",
                isGranted = checkBatteryExemption(context),
                openSettingsAction = { ctx ->
                    try {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                            Uri.parse("package:${ctx.packageName}")
                        ).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        ctx.startActivity(intent)
                    } catch (e: Exception) {
                        try {
                            val fallback = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS).apply {
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            ctx.startActivity(fallback)
                        } catch (_: Exception) {}
                    }
                }
            ),
            PermissionItem(
                id = "notifications",
                title = "Notifications",
                description = "Displays the persistent commitment countdown notification.",
                isGranted = checkNotifications(context),
                openSettingsAction = { ctx ->
                    try {
                        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                            putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK
                        }
                        ctx.startActivity(intent)
                    } catch (e: Exception) {
                        try {
                            val appInfo = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                data = Uri.parse("package:${ctx.packageName}")
                                flags = Intent.FLAG_ACTIVITY_NEW_TASK
                            }
                            ctx.startActivity(appInfo)
                        } catch (_: Exception) {}
                    }
                }
            )
        )
    }

    fun areAllGranted(context: Context): Boolean {
        return checkUsageAccess(context) &&
                checkAccessibility(context) &&
                checkDeviceAdmin(context) &&
                checkBatteryExemption(context) &&
                checkNotifications(context)
    }
}
