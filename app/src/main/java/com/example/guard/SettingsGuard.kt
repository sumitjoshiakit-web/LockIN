package com.example.guard

import android.view.accessibility.AccessibilityNodeInfo

object SettingsGuard {

    private val SETTINGS_PACKAGES = setOf(
        "com.android.settings",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.miui.securitycenter",
        "com.coloros.safecenter",
        "com.oplus.appdetail",
        "com.coloros.appdetail",
        "com.huawei.systemmanager",
        "com.samsung.android.settings",
        "com.samsung.android.sm"
    )

    private val UPDATE_INSTALLER_AND_STORE_PACKAGES = setOf(
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.packageinstaller",
        "com.oplus.appdetail",
        "com.coloros.appdetail",
        "com.android.vending",
        "com.sec.android.app.samsungapps",
        "com.xiaomi.mipicks",
        "com.huawei.appmarket",
        "com.heytap.market",
        "com.oppo.market",
        "com.vivo.appstore",
        "com.amazon.venezia",
        "com.android.settings"
    )

    val ALL_GUARDED_PACKAGES: Set<String> = SETTINGS_PACKAGES + UPDATE_INSTALLER_AND_STORE_PACKAGES

    private val UPDATE_ACTION_KEYWORDS = listOf(
        "do you want to update",
        "update this app",
        "update this application",
        "install an update",
        "update",
        "reinstall",
        "install",
        "downgrade",
        "replace",
        "existing app",
        "existing application",
        "modify",
        "install unknown apps",
        "unknown sources"
    )

    private val LOCKIN_IDENTIFIERS = listOf(
        "lockin",
        "lock in",
        "com.example"
    )

    /**
     * Inspects package name and node hierarchy to detect any attempt to install, update,
     * reinstall, or sideload LockIn while a commitment timer is actively running.
     */
    fun isAttemptingAppUpdate(packageName: CharSequence?, rootNode: AccessibilityNodeInfo?): Boolean {
        if (packageName == null || rootNode == null) return false
        val pkg = packageName.toString()
        if (!UPDATE_INSTALLER_AND_STORE_PACKAGES.contains(pkg)) {
            return false
        }
        val visibleText = extractVisibleText(rootNode)
        return isUpdatePromptText(pkg, visibleText)
    }

    /**
     * Pure testable text matcher for app update / APK sideload detection.
     */
    fun isUpdatePromptText(packageName: String, visibleText: String): Boolean {
        if (!UPDATE_INSTALLER_AND_STORE_PACKAGES.contains(packageName)) {
            return false
        }
        val lower = visibleText.lowercase()

        // 1. Block "Install unknown apps" settings page while timer is active to stop APK sideloading
        if (packageName.contains("settings") &&
            (lower.contains("install unknown apps") || lower.contains("allow from this source"))
        ) {
            return true
        }

        // 2. Check if the package installer or app store is targeting LockIn
        val referencesLockIn = LOCKIN_IDENTIFIERS.any { lower.contains(it) }
        if (!referencesLockIn) {
            return false
        }

        // 3. If LockIn is shown in a Package Installer or App Store with any update/install prompt -> REJECT!
        return UPDATE_ACTION_KEYWORDS.any { lower.contains(it) }
    }

    /**
     * Inspects package name and node hierarchy.
     * Returns true if user is attempting to manipulate LockIn, alter system time, or bypass via Settings.
     */
    fun isAttemptingBypass(packageName: CharSequence?, rootNode: AccessibilityNodeInfo?): Boolean {
        if (packageName == null) return false
        val pkg = packageName.toString()

        if (!SETTINGS_PACKAGES.contains(pkg)) {
            return false
        }

        if (rootNode != null) {
            val textContent = extractVisibleText(rootNode)
            return isBypassSettingsText(pkg, textContent)
        }

        return false
    }

    /**
     * Pure testable text matcher for Settings anti-tamper detection.
     */
    fun isBypassSettingsText(packageName: String, visibleText: String): Boolean {
        if (!SETTINGS_PACKAGES.contains(packageName)) {
            return false
        }
        val textContent = visibleText.lowercase()

        // If user is inside App Info for LockIn
        if (textContent.contains("lockin")) {
            if (textContent.contains("force stop") ||
                textContent.contains("uninstall") ||
                textContent.contains("storage") ||
                textContent.contains("clear") ||
                textContent.contains("permissions") ||
                textContent.contains("accessibility") ||
                textContent.contains("update") ||
                textContent.contains("disable")
            ) {
                return true
            }
        }

        // Block System Date & Time manipulation to prevent cheating app timers
        if (textContent.contains("date & time") ||
            textContent.contains("date and time") ||
            textContent.contains("set time") ||
            textContent.contains("set date") ||
            textContent.contains("set time automatically") ||
            textContent.contains("use network-provided time")
        ) {
            return true
        }

        // If user is trying to deactivate Device Admin or access Developer Options / ADB sideloading
        if (textContent.contains("developer options") || textContent.contains("usb debugging")) {
            return true
        }

        if ((textContent.contains("device admin") || textContent.contains("device administrators")) &&
            textContent.contains("deactivate")
        ) {
            return true
        }

        return false
    }

    private fun extractVisibleText(node: AccessibilityNodeInfo, depth: Int = 0): String {
        if (depth > 6) return ""
        val sb = StringBuilder()
        node.text?.let { sb.append(" ").append(it) }
        node.contentDescription?.let { sb.append(" ").append(it) }

        for (i in 0 until node.childCount) {
            val child = node.getChild(i) ?: continue
            sb.append(" ").append(extractVisibleText(child, depth + 1))
            child.recycle()
        }
        return sb.toString()
    }
}
