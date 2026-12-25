package com.example.guard

import android.view.accessibility.AccessibilityNodeInfo

object BrowserUrlDetector {

    val BROWSER_PACKAGES = setOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.brave.browser",
        "com.microsoft.emmx",
        "com.sec.android.app.sbrowser",
        "com.opera.browser",
        "com.duckduckgo.mobile.android",
        "com.google.android.apps.chrome"
    )

    private val KNOWN_URL_VIEW_IDS = listOf(
        "com.android.chrome:id/url_bar",
        "com.android.chrome:id/location_bar",
        "com.android.chrome:id/search_box_text",
        "com.android.chrome:id/toolbar",
        "com.android.chrome:id/title",
        "com.android.chrome:id/line_1",
        "org.chromium.chrome:id/url_bar",
        "org.mozilla.firefox:id/toolbar",
        "org.mozilla.firefox:id/mozac_browser_toolbar_url_view",
        "com.brave.browser:id/url_bar",
        "com.sec.android.app.sbrowser:id/location_bar_edit_text",
        "com.microsoft.emmx:id/url_bar"
    )

    /**
     * Deep inspection to detect if the browser is currently viewing YouTube.
     * Looks at URL bar widgets, text nodes, content descriptions, and tab titles.
     */
    fun isYouTubeInBrowser(rootNode: AccessibilityNodeInfo?): Boolean {
        if (rootNode == null) return false

        // 1. Check known URL bar view IDs first
        for (viewId in KNOWN_URL_VIEW_IDS) {
            try {
                val nodes = rootNode.findAccessibilityNodeInfosByViewId(viewId)
                for (node in nodes) {
                    val text = node.text?.toString()?.lowercase()
                    if (text != null && isYouTubePattern(text)) {
                        return true
                    }
                    val desc = node.contentDescription?.toString()?.lowercase()
                    if (desc != null && isYouTubePattern(desc)) {
                        return true
                    }
                }
            } catch (_: Exception) {}
        }

        // 2. Recursive hierarchy inspection up to depth 35
        return scanHierarchyForYouTube(rootNode, 0)
    }

    private fun scanHierarchyForYouTube(node: AccessibilityNodeInfo, depth: Int): Boolean {
        if (depth > 35) return false

        val text = node.text?.toString()?.lowercase()
        if (text != null && isYouTubePattern(text)) {
            return true
        }

        val desc = node.contentDescription?.toString()?.lowercase()
        if (desc != null && isYouTubePattern(desc)) {
            return true
        }

        val viewId = try { node.viewIdResourceName } catch (_: Exception) { null }
        if (viewId != null && (viewId.contains("url") || viewId.contains("title") || viewId.contains("search"))) {
            if (text != null && text.contains("youtube")) return true
            if (desc != null && desc.contains("youtube")) return true
        }

        val count = node.childCount
        for (i in 0 until count) {
            val child = node.getChild(i) ?: continue
            val found = scanHierarchyForYouTube(child, depth + 1)
            child.recycle()
            if (found) return true
        }
        return false
    }

    fun isYouTubePattern(str: String): Boolean {
        val s = str.trim().lowercase()
        return s.contains("youtube.com") ||
                s.contains("m.youtube.com") ||
                s.contains("youtu.be") ||
                s.contains("youtube/shorts") ||
                s.contains("youtube.com/shorts") ||
                s.startsWith("youtube -") ||
                s.endsWith("- youtube") ||
                s.contains("youtube – ") ||
                s == "youtube"
    }

    fun extractBrowserUrl(rootNode: AccessibilityNodeInfo?): String? {
        if (rootNode == null) return null
        for (viewId in KNOWN_URL_VIEW_IDS) {
            try {
                val nodes = rootNode.findAccessibilityNodeInfosByViewId(viewId)
                for (node in nodes) {
                    val text = node.text?.toString()
                    if (!text.isNullOrBlank()) {
                        return text.trim()
                    }
                }
            } catch (_: Exception) {}
        }
        return if (isYouTubeInBrowser(rootNode)) "https://m.youtube.com" else null
    }

    fun isYouTubeDomain(url: String): Boolean {
        return isYouTubePattern(url.lowercase())
    }

    /**
     * Checks if browser is displaying online games, movie streaming, or entertainment
     * while NOT being on a safe educational/study site.
     */
    fun isWebEntertainmentInBrowser(rootNode: AccessibilityNodeInfo?): Boolean {
        if (rootNode == null) return false
        return WebEntertainmentDetector.isEntertainmentInBrowser(rootNode)
    }

    /**
     * Checks if the user is currently on an educational, study, or work site.
     */
    fun isSafeStudyInBrowser(rootNode: AccessibilityNodeInfo?): Boolean {
        if (rootNode == null) return false
        val url = extractBrowserUrl(rootNode) ?: return false
        return WebEntertainmentDetector.isSafeStudySite(url)
    }
}
