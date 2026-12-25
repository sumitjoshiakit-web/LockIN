package com.example.guard

data class AppPreset(
    val appName: String,
    val packageName: String,
    val category: String,
    val defaultQuotaMinutes: Int
)

object DistractionPresets {

    const val PACKAGE_WEB_ENTERTAINMENT = "com.lockin.guard.web_entertainment"
    const val NAME_WEB_ENTERTAINMENT = "Chrome Games & Movies"

    // UPI, Payment & Banking apps that MUST NEVER be observed, tracked, or blocked
    // so Google Pay, PhonePe, Paytm, BHIM & Bank apps operate smoothly without security alerts
    val PAYMENT_AND_BANKING_PACKAGES = setOf(
        "com.google.android.apps.nbu.paisa.user", // Google Pay (India)
        "com.google.android.apps.walletnfcrel",   // Google Wallet / GPay Global
        "com.phonepe.app",                        // PhonePe
        "com.phonepe.app.business",               // PhonePe Business
        "net.one97.paytm",                        // Paytm
        "com.paytm.business",                     // Paytm for Business
        "in.org.npci.upiapp",                     // BHIM UPI
        "com.dreamplug.androidapp",               // CRED
        "com.bharatpe.app",                       // BharatPe
        "com.mobikwik_new",                       // MobiKwik
        "com.freecharge.android",                 // Freecharge
        "com.whatsapp.w4b",                       // WhatsApp Business
        "com.sbi.lotusintouch",                   // YONO SBI
        "com.sbi.SBIFreedomPlus",                 // YONO Lite SBI
        "com.snapwork.hdfc",                      // HDFC Bank
        "com.hdfcbank.payzapp",                   // PayZapp
        "com.csam.icici.bank.imobile",            // iMobile Pay (ICICI)
        "com.axis.mobile",                        // Axis Mobile
        "com.msf.kbank.mobile",                   // Kotak Mobile Banking
        "com.Version1",                           // PNB ONE
        "com.baroda.mpassbook",                   // BOB World
        "com.bankofbaroda.mconnect",              // BOB World
        "com.canarabank.mobility",                // Canara ai1
        "com.infrasofttech.CentralBank",          // Cent Mobile
        "com.myairtelapp",                        // Airtel Thanks / Payments Bank
        "com.jio.myjio",                          // JioPay / MyJio
        "com.fss.unipay",                         // Union Bank
        "com.idbi.mpassbook",                     // IDBI
        "com.indusind.indusmobile",               // IndusMobile
        "com.yesbank.yesmobile",                  // IRIS by YES Bank
        "com.federalbank.fedmobile",              // FedMobile
        "com.paypal.android.p2pmobile",           // PayPal
        "com.slice.android",                      // Slice
        "com.jupiter.money",                      // Jupiter
        "money.fi.android"                        // Fi Money
    )

    // Apps that must NEVER be blocked
    val NEVER_BLOCK_PACKAGES = setOf(
        "com.android.phone",
        "com.android.server.telecom",
        "com.google.android.dialer",
        "com.samsung.android.dialer",
        "com.android.mms",
        "com.google.android.apps.messaging",
        "com.samsung.android.messaging",
        "com.android.systemui",
        "com.google.android.apps.maps",
        "com.android.emergency",
        "com.example", // LockIn itself
        "com.aistudio.lockin.dxkpmq"
    ) + PAYMENT_AND_BANKING_PACKAGES

    val PRESET_APPS = listOf(
        AppPreset("YouTube", "com.google.android.youtube", "Video", 15),
        AppPreset("Free Fire", "com.dts.freefireth", "Games", 30),
        AppPreset("Free Fire MAX", "com.dts.freefiremax", "Games", 30),
        AppPreset("YouTube Vanced (Clone)", "com.vanced.android.youtube", "Clones", 15),
        AppPreset("ReVanced (Clone)", "app.revanced.android.youtube", "Clones", 15),
        AppPreset("NewPipe (Clone)", "org.schabi.newpipe", "Clones", 15),
        AppPreset("Instagram", "com.instagram.android", "Social", 20),
        AppPreset("TikTok", "com.zhiliaoapp.musically", "Social", 15),
        AppPreset("Twitter / X", "com.twitter.android", "Social", 20),
        AppPreset("Reddit", "com.reddit.frontpage", "Social", 25),
        AppPreset("Facebook", "com.facebook.katana", "Social", 20),
        AppPreset("Snapchat", "com.snapchat.android", "Social", 15),
        AppPreset("Netflix", "com.netflix.mediaclient", "Entertainment", 30)
    )

    private val YOUTUBE_ALIASES = setOf(
        "com.google.android.youtube",
        "com.vanced.android.youtube",
        "app.revanced.android.youtube",
        "org.schabi.newpipe",
        "com.google.android.youtube.tv"
    )

    private val FREE_FIRE_ALIASES = setOf(
        "com.dts.freefireth",
        "com.dts.freefiremax"
    )

    fun isPaymentOrBankingApp(packageName: String): Boolean {
        if (PAYMENT_AND_BANKING_PACKAGES.contains(packageName)) return true
        val lower = packageName.lowercase()
        return lower.contains(".nbu.paisa") ||
                lower.contains("npci") ||
                lower.contains("upi") ||
                lower.contains("phonepe") ||
                lower.contains("paytm") ||
                lower.contains("walletnfcrel") ||
                lower.contains("mobilebanking") ||
                lower.contains(".bank.") ||
                lower.endsWith(".bank") ||
                lower.contains("hdfcbank") ||
                lower.contains("icicibank") ||
                lower.contains("axisbank") ||
                lower.contains("kotak") ||
                lower.contains("canarabank")
    }

    fun isNeverBlock(packageName: String): Boolean {
        if (NEVER_BLOCK_PACKAGES.contains(packageName)) return true
        if (isPaymentOrBankingApp(packageName)) return true
        if (packageName.startsWith("com.android.providers.telephony")) return true
        return false
    }

    /**
     * System components like keyboard, volume dialogs, or system bar touches
     * must never replace the active tracked application in the foreground.
     */
    fun isSystemUiOrKeyboard(packageName: String): Boolean {
        val lower = packageName.lowercase()
        return lower.contains("systemui") ||
                lower.contains("inputmethod") ||
                lower.contains("honeyboard") ||
                lower.contains("swiftkey") ||
                lower.contains("latin") ||
                lower == "android"
    }

    /**
     * Expands a tracked package into all of its enforced alias packages (e.g. Free Fire -> Free Fire MAX,
     * YouTube -> Vanced / ReVanced / NewPipe) for scoped Accessibility monitoring.
     */
    fun expandAliasesForPackage(packageName: String): Set<String> {
        return when {
            FREE_FIRE_ALIASES.contains(packageName) -> FREE_FIRE_ALIASES
            YOUTUBE_ALIASES.contains(packageName) -> YOUTUBE_ALIASES
            else -> setOf(packageName)
        }
    }

    /**
     * Resolves app aliases so tracking Free Fire covers both standard Free Fire and Free Fire MAX,
     * and tracking YouTube covers browser YouTube and popular clones.
     */
    fun resolveAlias(targetPackage: String, trackedPackages: Set<String>): String {
        if (trackedPackages.contains(targetPackage)) return targetPackage

        // Free Fire aliases
        if (targetPackage == "com.dts.freefireth" && trackedPackages.contains("com.dts.freefiremax")) {
            return "com.dts.freefiremax"
        }
        if (targetPackage == "com.dts.freefiremax" && trackedPackages.contains("com.dts.freefireth")) {
            return "com.dts.freefireth"
        }

        // YouTube aliases
        if (YOUTUBE_ALIASES.contains(targetPackage)) {
            for (alias in YOUTUBE_ALIASES) {
                if (trackedPackages.contains(alias)) return alias
            }
        }

        return targetPackage
    }
}
