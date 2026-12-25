package com.example

import com.example.data.model.CommitmentCycle
import com.example.data.model.TrackedApp
import com.example.guard.BrowserUrlDetector
import com.example.guard.DistractionPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun testTrackedAppQuotaCalculation() {
        val app = TrackedApp(
            packageName = "com.google.android.youtube",
            appName = "YouTube",
            quotaMinutes = 15,
            usedSeconds = 450L
        )

        assertEquals(7, app.usedMinutes)
        assertEquals(450L, app.remainingSeconds)
        assertEquals(7, app.remainingMinutes)
        assertFalse(app.isQuotaExceeded)
        assertEquals(0.5f, app.progressFraction, 0.01f)

        val exceededApp = app.copy(usedSeconds = 900L)
        assertTrue(exceededApp.isQuotaExceeded)
        assertEquals(1f, exceededApp.progressFraction, 0.01f)
    }

    @Test
    fun testCommitmentCycleCalculation() {
        val cycle = CommitmentCycle(
            id = 1,
            isActive = true,
            cycleResetIntervalSeconds = 24 * 3600L,
            currentCycleElapsedSeconds = 3600L,
            totalProgramDurationSeconds = 7 * 24 * 3600L,
            totalProgramElapsedSeconds = 3600L
        )

        assertEquals(86400L, cycle.cycleResetIntervalSeconds)
        assertEquals(82800L, cycle.cycleRemainingSeconds)
        assertEquals(604800L, cycle.totalProgramDurationSeconds)
        assertEquals(601200L, cycle.programRemainingSeconds)
        assertEquals(7, cycle.totalEstimatedCycles)
    }

    @Test
    fun testAppUpdateRejectionDetection() {
        // Package Installer / Play Store / MIUI Installer trying to update LockIn must be rejected
        assertTrue(
            com.example.guard.SettingsGuard.isUpdatePromptText(
                "com.google.android.packageinstaller",
                "LockIn Do you want to update this app? Your existing data will not be lost. Cancel Update"
            )
        )
        assertTrue(
            com.example.guard.SettingsGuard.isUpdatePromptText(
                "com.android.vending",
                "LockIn Update Uninstall Open"
            )
        )
        assertTrue(
            com.example.guard.SettingsGuard.isUpdatePromptText(
                "com.miui.packageinstaller",
                "Install existing application LockIn Reinstall"
            )
        )
        // Sideloading "Install unknown apps" in Settings must be blocked
        assertTrue(
            com.example.guard.SettingsGuard.isUpdatePromptText(
                "com.android.settings",
                "Install unknown apps Allow from this source"
            )
        )

        // Updating an unrelated app (e.g. WhatsApp) must NOT be falsely rejected
        assertFalse(
            com.example.guard.SettingsGuard.isUpdatePromptText(
                "com.android.vending",
                "WhatsApp Messenger Update Open"
            )
        )
        assertFalse(
            com.example.guard.SettingsGuard.isUpdatePromptText(
                "com.google.android.packageinstaller",
                "Calculator Do you want to update this app?"
            )
        )
    }

    @Test
    fun testSettingsAndDateTimeTamperDetection() {
        assertTrue(
            com.example.guard.SettingsGuard.isBypassSettingsText(
                "com.android.settings",
                "Date & time Set time automatically Set date"
            )
        )
        assertTrue(
            com.example.guard.SettingsGuard.isBypassSettingsText(
                "com.android.settings",
                "App info LockIn Force stop Uninstall Storage"
            )
        )
        assertFalse(
            com.example.guard.SettingsGuard.isBypassSettingsText(
                "com.android.settings",
                "Wi-Fi Connected Network"
            )
        )
    }

    @Test
    fun testSealedContractHashChangesOnTamper() {
        val apps = listOf(
            TrackedApp("com.google.android.youtube", "YouTube", quotaMinutes = 30),
            TrackedApp("com.dts.freefireth", "Free Fire", quotaMinutes = 20)
        )
        val hash1 = com.example.data.RedundantBackupManager.computeContractHash(86400L, 604800L, 1000L, apps)
        val hashSame = com.example.data.RedundantBackupManager.computeContractHash(86400L, 604800L, 1000L, apps.reversed())
        assertEquals(hash1, hashSame)

        val tamperedApps = listOf(
            TrackedApp("com.google.android.youtube", "YouTube", quotaMinutes = 60),
            TrackedApp("com.dts.freefireth", "Free Fire", quotaMinutes = 20)
        )
        val hashTampered = com.example.data.RedundantBackupManager.computeContractHash(86400L, 604800L, 1000L, tamperedApps)
        assertFalse(hash1 == hashTampered)
    }

    @Test
    fun testBrowserUrlDetection() {
        assertTrue(BrowserUrlDetector.isYouTubeDomain("https://www.youtube.com/watch?v=123"))
        assertTrue(BrowserUrlDetector.isYouTubeDomain("m.youtube.com/shorts"))
        assertTrue(BrowserUrlDetector.isYouTubeDomain("youtu.be/abc"))
        assertTrue(BrowserUrlDetector.isYouTubePattern("YouTube"))
        assertTrue(BrowserUrlDetector.isYouTubePattern("youtube.com/feed/subscriptions"))
        assertFalse(BrowserUrlDetector.isYouTubeDomain("https://google.com"))
        assertFalse(BrowserUrlDetector.isYouTubeDomain("wikipedia.org"))
    }

    @Test
    fun testFreeFireAliasResolution() {
        val tracked = setOf("com.dts.freefireth")
        // Free Fire MAX should resolve to standard Free Fire if only TH is tracked
        assertEquals("com.dts.freefireth", DistractionPresets.resolveAlias("com.dts.freefiremax", tracked))
        assertEquals("com.dts.freefireth", DistractionPresets.resolveAlias("com.dts.freefireth", tracked))

        val trackedMax = setOf("com.dts.freefiremax")
        assertEquals("com.dts.freefiremax", DistractionPresets.resolveAlias("com.dts.freefireth", trackedMax))
    }

    @Test
    fun testSystemUiFiltering() {
        assertTrue(DistractionPresets.isSystemUiOrKeyboard("com.android.systemui"))
        assertTrue(DistractionPresets.isSystemUiOrKeyboard("com.google.android.inputmethod.latin"))
        assertTrue(DistractionPresets.isSystemUiOrKeyboard("com.samsung.android.honeyboard"))
        assertFalse(DistractionPresets.isSystemUiOrKeyboard("com.dts.freefireth"))
        assertFalse(DistractionPresets.isSystemUiOrKeyboard("com.google.android.youtube"))
        assertFalse(DistractionPresets.isSystemUiOrKeyboard("com.android.chrome"))
    }

    @Test
    fun testExemptPackages() {
        assertTrue(DistractionPresets.isNeverBlock("com.android.phone"))
        assertTrue(DistractionPresets.isNeverBlock("com.google.android.dialer"))
        assertTrue(DistractionPresets.isNeverBlock("com.android.systemui"))
        assertFalse(DistractionPresets.isNeverBlock("com.google.android.youtube"))
        assertFalse(DistractionPresets.isNeverBlock("com.instagram.android"))
        assertFalse(DistractionPresets.isNeverBlock("com.dts.freefireth"))
    }

    @Test
    fun testWebEntertainmentAndStudySites() {
        // Gaming and streaming websites must be detected as entertainment
        assertTrue(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://poki.com"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://www.crazygames.com/game/shellshockio"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://www.hotstar.com/in/movies"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://www.jiocinema.com/movies"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://netflix.com/browse"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://aniwatch.to"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://instagram.com/reels/xyz"))

        // Study, educational, and productive sites must be detected as safe and NOT as entertainment
        assertTrue(com.example.guard.WebEntertainmentDetector.isSafeStudySite("https://en.wikipedia.org/wiki/Computer_science"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isSafeStudySite("https://www.khanacademy.org/math"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isSafeStudySite("https://www.geeksforgeeks.org/data-structures/"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isSafeStudySite("https://docs.google.com/document/d/123"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isSafeStudySite("https://ncert.nic.in/textbook.php"))
        assertTrue(com.example.guard.WebEntertainmentDetector.isSafeStudySite("https://mit.edu/research"))

        // Crucial test: Educational sites must NEVER be flagged as web entertainment!
        assertFalse(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://en.wikipedia.org/wiki/Computer_science"))
        assertFalse(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://www.khanacademy.org/math"))
        assertFalse(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://www.geeksforgeeks.org/data-structures/"))
        assertFalse(com.example.guard.WebEntertainmentDetector.isWebEntertainment("https://docs.google.com/document/d/123"))
    }

    @Test
    fun testBankingAppsExcludedFromAccessibilityScope() {
        // Google Pay, PhonePe, Paytm, BHIM, and bank apps must always be protected & exempted
        val paymentApps = listOf(
            "com.google.android.apps.nbu.paisa.user",
            "com.google.android.apps.walletnfcrel",
            "com.phonepe.app",
            "net.one97.paytm",
            "in.org.npci.upiapp",
            "com.sbi.lotusintouch",
            "com.snapwork.hdfc",
            "com.csam.icici.bank.imobile"
        )
        for (pkg in paymentApps) {
            assertTrue("Expected $pkg to be recognized as payment/banking", DistractionPresets.isPaymentOrBankingApp(pkg))
            assertTrue("Expected $pkg to be never-block", DistractionPresets.isNeverBlock(pkg))
        }

        // Scoped accessibility packages when active must include tracked apps + aliases + browsers + settings,
        // and MUST NEVER include any payment/banking app even if passed in.
        val scoped = com.example.service.LockInAccessibilityService.computeScopedPackages(
            isCycleActive = true,
            trackedPackageNames = listOf(
                "com.dts.freefireth",
                "com.google.android.youtube",
                "com.google.android.apps.nbu.paisa.user"
            ),
            ownPackageName = "com.example"
        ).toSet()

        assertTrue(scoped.contains("com.dts.freefireth"))
        assertTrue(scoped.contains("com.dts.freefiremax"))
        assertTrue(scoped.contains("com.google.android.youtube"))
        assertTrue(scoped.contains("com.android.chrome"))
        assertTrue(scoped.contains("com.android.settings"))
        assertTrue(scoped.contains("com.google.android.packageinstaller"))
        assertFalse(scoped.contains("com.google.android.apps.nbu.paisa.user"))
        assertFalse(scoped.contains("com.phonepe.app"))
        assertFalse(scoped.contains("net.one97.paytm"))

        // When idle, only own package is scoped
        val idleScoped = com.example.service.LockInAccessibilityService.computeScopedPackages(
            isCycleActive = false,
            trackedPackageNames = listOf("com.google.android.youtube"),
            ownPackageName = "com.example"
        ).toSet()
        assertEquals(setOf("com.example"), idleScoped)
    }
}
