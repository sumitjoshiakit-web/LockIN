package com.example.guard

import android.view.accessibility.AccessibilityNodeInfo

/**
 * Intelligent detector for Web Entertainment, Online Games, and Video Streaming on browsers.
 * Designed to strictly protect educational, research, and productive websites (Wikipedia,
 * Khan Academy, GeeksforGeeks, Google Docs, etc.) while allowing one-click control over
 * recreational time sinks (Poki, CrazyGames, Hotstar, JioCinema, Netflix, reels).
 */
object WebEntertainmentDetector {

    // 1. Online Browser Gaming Portals
    val GAME_DOMAINS = setOf(
        "poki.com",
        "crazygames.com",
        "now.gg",
        "kizi.com",
        "y8.com",
        "friv.com",
        "miniclip.com",
        "agame.com",
        "armorgames.com",
        "kongregate.com",
        "1001games.com",
        "gameforge.com",
        "roblox.com",
        "playhop.com",
        "bgames.com",
        "silvergames.com",
        "crazy-games.com",
        "iogames.space",
        "slither.io",
        "agar.io",
        "diep.io",
        "survev.io",
        "krunker.io",
        "shellshock.io",
        "paper.io",
        "skribbl.io",
        "coolmathgames.com",
        "itch.io",
        "gamepix.com",
        "arkadium.com",
        "addictinggames.com"
    )

    // 2. Video Streaming, Movies, OTT & Anime Portals
    val ENTERTAINMENT_DOMAINS = setOf(
        "netflix.com",
        "hotstar.com",
        "disneyplus.com",
        "primevideo.com",
        "jiocinema.com",
        "sonyliv.com",
        "zee5.com",
        "mxplayer.in",
        "twitch.tv",
        "kick.com",
        "crunchyroll.com",
        "dailymotion.com",
        "vimeo.com",
        // Anime sites
        "aniwatch.to",
        "9anime.to",
        "9animetv.to",
        "animepahe.ru",
        "animepahe.com",
        "zoro.to",
        "gogoanime3.co",
        "gogoanime.pe",
        "hianime.to",
        // Movie streaming / pirated portals
        "123movies",
        "fmovies",
        "soap2day",
        "vegamovies",
        "filmyzilla",
        "bollyflix",
        "hindilinks4u",
        "cineb.rs",
        "bflix",
        "solarmovie",
        "flixtor",
        "katmovie",
        "moviesmod",
        "hdhub4u"
    )

    // 3. Social Media Reels / Shorts on Web
    val REELS_PATTERNS = listOf(
        "instagram.com/reels",
        "instagram.com/explore",
        "facebook.com/watch",
        "facebook.com/reel",
        "tiktok.com"
    )

    // 4. STRICT WHITELIST: Educational, Study, Work, Reference, Research
    // These must NEVER be blocked under any circumstances!
    val STRICT_STUDY_DOMAINS = setOf(
        "wikipedia.org",
        "khanacademy.org",
        "coursera.org",
        "edx.org",
        "udemy.com",
        "unacademy.com",
        "pw.live",
        "byjus.com",
        "vedantu.com",
        "allen.in",
        "geeksforgeeks.org",
        "w3schools.com",
        "stackoverflow.com",
        "github.com",
        "leetcode.com",
        "hackerrank.com",
        "codechef.com",
        "codeforces.com",
        "developer.android.com",
        "developer.apple.com",
        "developer.mozilla.org",
        "docs.google.com",
        "drive.google.com",
        "classroom.google.com",
        "meet.google.com",
        "mail.google.com",
        "calendar.google.com",
        "keep.google.com",
        "chatgpt.com",
        "openai.com",
        "claude.ai",
        "gemini.google.com",
        "perplexity.ai",
        "huggingface.co",
        "britannica.com",
        "dictionary.com",
        "cambridge.org",
        "merriam-webster.com",
        "archive.org",
        "scholar.google.com",
        "researchgate.net",
        "sciencedirect.com",
        "nature.com",
        "ncert.nic.in",
        "cbse.gov.in",
        "upsc.gov.in",
        "nta.ac.in"
    )

    /**
     * Checks if a URL or title belongs to a trusted study or educational domain.
     * Government (.gov, .nic.in) and educational (.edu, .ac.in) domains are automatically safe.
     */
    fun isSafeStudySite(rawText: String): Boolean {
        val s = rawText.lowercase().trim()
        if (s.isBlank()) return false

        // Check explicit educational domains
        for (safe in STRICT_STUDY_DOMAINS) {
            if (s.contains(safe)) return true
        }

        // Check TLD / institutional domains
        if (s.contains(".edu") || s.contains(".gov") || s.contains(".nic.in") || s.contains(".ac.in")) {
            return true
        }

        // Generic Google Search is safe unless it's an explicit game/movie streaming intent
        if (s.startsWith("https://www.google.com/search") || s.startsWith("google.com/search")) {
            val isGameQuery = s.contains("poki") || s.contains("crazygames") || s.contains("free online game") || s.contains("play game")
            val isMovieStreamQuery = s.contains("watch movie free") || s.contains("full movie download") || s.contains("vegamovies")
            if (!isGameQuery && !isMovieStreamQuery) {
                return true
            }
        }

        return false
    }

    /**
     * Checks if a URL or page title contains online web games, movie streaming, or video reels.
     */
    fun isWebEntertainment(rawText: String): Boolean {
        val s = rawText.lowercase().trim()
        if (s.isBlank()) return false

        // Always check whitelist first! Study sites are never blocked.
        if (isSafeStudySite(s)) return false

        // Check Web Games
        for (game in GAME_DOMAINS) {
            if (s.contains(game)) return true
        }

        // Check Video Streaming / Movies
        for (ent in ENTERTAINMENT_DOMAINS) {
            if (s.contains(ent)) return true
        }

        // Check Reels / Short video patterns
        for (reels in REELS_PATTERNS) {
            if (s.contains(reels)) return true
        }

        // Explicit browser entertainment keywords
        if (s.contains("unblocked games") ||
            s.contains("play online games") ||
            s.contains("free online games") ||
            s.contains("watch full movie online") ||
            s.contains("watch movie online free") ||
            s.contains("watch free movies") ||
            s.contains("stream anime online")
        ) {
            return true
        }

        return false
    }

    /**
     * Scans an accessibility node tree in a browser to determine if entertainment content is visible.
     */
    fun isEntertainmentInBrowser(rootNode: AccessibilityNodeInfo?): Boolean {
        if (rootNode == null) return false

        // Check root and immediate hierarchy
        return scanNodeHierarchy(rootNode, 0)
    }

    private fun scanNodeHierarchy(node: AccessibilityNodeInfo, depth: Int): Boolean {
        if (depth > 30) return false

        val text = node.text?.toString()
        if (text != null && text.isNotBlank()) {
            if (isSafeStudySite(text)) return false
            if (isWebEntertainment(text)) return true
        }

        val desc = node.contentDescription?.toString()
        if (desc != null && desc.isNotBlank()) {
            if (isSafeStudySite(desc)) return false
            if (isWebEntertainment(desc)) return true
        }

        val viewId = try { node.viewIdResourceName } catch (_: Exception) { null }
        if (viewId != null && (viewId.contains("url") || viewId.contains("title") || viewId.contains("toolbar"))) {
            if (text != null && isWebEntertainment(text)) return true
            if (desc != null && isWebEntertainment(desc)) return true
        }

        val count = node.childCount
        for (i in 0 until count) {
            val child = node.getChild(i) ?: continue
            val found = scanNodeHierarchy(child, depth + 1)
            child.recycle()
            if (found) return true
        }
        return false
    }
}
