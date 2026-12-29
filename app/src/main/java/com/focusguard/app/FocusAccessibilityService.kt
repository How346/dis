package com.focusguard.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import java.util.ArrayDeque

class FocusAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var isServiceRunning: Boolean = false
    }

    private lateinit var prefs: PrefsManager
    private lateinit var island: DynamicIslandOverlay

    private var lastCountTimeMs: Long = 0L
    private var lastBackTimeMs: Long = 0L
    private var lastScanTimeMs: Long = 0L
    private var currentlyInShortFeed: Boolean = false
    private var lastVideoSignature: String = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
        prefs = PrefsManager(this)
        island = DynamicIslandOverlay(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        if (::island.isInitialized) {
            island.hide()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!::prefs.isInitialized) prefs = PrefsManager(this)
        if (!::island.isInitialized) island = DynamicIslandOverlay(this)

        val packageName = event.packageName?.toString() ?: return

        // Ignore SystemUI (notification shade / volume / keyboard) so pill doesn't flicker
        if (packageName == "com.android.systemui") return

        if (packageName == this.packageName) {
            if (currentlyInShortFeed) {
                currentlyInShortFeed = false
                lastVideoSignature = ""
                island.hide()
            }
            return
        }

        val now = System.currentTimeMillis()

        // 1. Strict Study Mode: block selected distracting apps immediately
        if (prefs.isStudyModeActive && prefs.blockedApps.contains(packageName)) {
            if (currentlyInShortFeed) {
                currentlyInShortFeed = false
                lastVideoSignature = ""
            }
            if (now - lastBackTimeMs > 1200L) {
                lastBackTimeMs = now
                prefs.incrementBlockedAttempts()
                performGlobalAction(GLOBAL_ACTION_HOME)
                if (prefs.dynamicIslandEnabled) {
                    island.showAlert("Study Mode • App Blocked", "#10B981", 2400L)
                }
            }
            return
        }

        // 2. YouTube Shorts & Instagram Reels Detection
        val isYouTube = packageName == "com.google.android.youtube"
        val isInstagram = packageName == "com.instagram.android"

        if (!isYouTube && !isInstagram) {
            if (currentlyInShortFeed) {
                currentlyInShortFeed = false
                lastVideoSignature = ""
                island.hide()
            }
            return
        }

        val isScrollEvent = event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED
        if (!isScrollEvent && now - lastScanTimeMs < 200L) return
        lastScanTimeMs = now

        val rootNode = rootInActiveWindow ?: return

        val detection = if (isYouTube) {
            detectYouTubeShorts(rootNode)
        } else {
            detectInstagramReels(rootNode)
        }

        if (!detection.isShortFeed) {
            if (currentlyInShortFeed) {
                currentlyInShortFeed = false
                lastVideoSignature = ""
                island.hide()
            }
            return
        }

        val limit = prefs.dailyReelLimit
        val totalWatched = prefs.getTodayTotalShortVideos()
        val limitExceeded = limit > 0 && totalWatched >= limit && prefs.autoBlockAtLimit
        val shouldBlock = prefs.blockShortsReels || prefs.isStudyModeActive || limitExceeded

        if (shouldBlock) {
            currentlyInShortFeed = false
            lastVideoSignature = ""
            if (now - lastBackTimeMs > 1000L) {
                lastBackTimeMs = now
                prefs.incrementBlockedAttempts()
                performGlobalAction(GLOBAL_ACTION_BACK)
                if (prefs.dynamicIslandEnabled) {
                    val msg = if (limitExceeded) {
                        "Limit Reached ($totalWatched/$limit) • Blocked"
                    } else if (isYouTube) {
                        "Shorts Blocked • Stay Focused"
                    } else {
                        "Reels Blocked • Stay Focused"
                    }
                    island.showAlert(msg, "#F43F5E", 2500L)
                }
            }
            return
        }

        // 3. Tracking Mode: Increment accurately on enter, creator/title change, or swipe
        val justEntered = !currentlyInShortFeed
        currentlyInShortFeed = true

        val signatureChanged = detection.signature.isNotEmpty() &&
            lastVideoSignature.isNotEmpty() &&
            detection.signature != lastVideoSignature

        val shouldIncrement = justEntered ||
            (signatureChanged && now - lastCountTimeMs > 900L) ||
            (isScrollEvent && now - lastCountTimeMs > 1500L)

        if (shouldIncrement) {
            lastCountTimeMs = now
            if (detection.signature.isNotEmpty()) {
                lastVideoSignature = detection.signature
            }
            val platformCount = if (isYouTube) {
                prefs.incrementShortsCount()
            } else {
                prefs.incrementReelsCount()
            }
            val updatedTotal = prefs.getTodayTotalShortVideos()

            if (prefs.dynamicIslandEnabled) {
                island.showCounter(
                    platform = if (isYouTube) "Shorts" else "Reels",
                    platformCount = platformCount,
                    totalCount = updatedTotal,
                    dailyLimit = limit,
                    accentColorHex = if (isYouTube) "#FF3B30" else "#D946EF"
                )
            }
        } else if (detection.signature.isNotEmpty() && lastVideoSignature.isEmpty()) {
            lastVideoSignature = detection.signature
        }
    }

    private data class DetectionResult(
        val isShortFeed: Boolean,
        val signature: String
    )

    private fun detectYouTubeShorts(root: AccessibilityNodeInfo): DetectionResult {
        var foundPlayerId = false
        var shortsTabSelected = false
        var hasRemix = false
        var hasDislike = false
        var hasComments = false
        var hasSubscribe = false
        var isHomeFeed = false
        var signatureBuilder = ""

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < 200) {
            val node = queue.removeFirst()
            visited++

            val viewId = node.viewIdResourceName ?: ""
            val desc = node.contentDescription?.toString() ?: ""
            val text = node.text?.toString() ?: ""

            // Strict full-screen Shorts player IDs (avoids false positives on Home feed Shorts shelf)
            if (viewId.contains("reel_player_page_container", ignoreCase = true) ||
                viewId.contains("reel_watch_fragment_root", ignoreCase = true) ||
                viewId.contains("reel_recycler", ignoreCase = true) ||
                viewId.contains("reel_progress_bar", ignoreCase = true) ||
                viewId.contains("shorts_player_view", ignoreCase = true)
            ) {
                foundPlayerId = true
            }

            if ((desc.equals("Home", ignoreCase = true) || text.equals("Home", ignoreCase = true)) &&
                node.isSelected
            ) {
                isHomeFeed = true
            }

            if ((desc.equals("Shorts", ignoreCase = true) || text.equals("Shorts", ignoreCase = true)) &&
                node.isSelected
            ) {
                shortsTabSelected = true
            }

            if (desc.contains("Remix", ignoreCase = true) || text.equals("Remix", ignoreCase = true)) {
                hasRemix = true
            }
            if (desc.contains("Dislike", ignoreCase = true)) {
                hasDislike = true
            }
            if (desc.contains("comment", ignoreCase = true)) {
                hasComments = true
            }
            if (desc.contains("Subscribe", ignoreCase = true) || text.equals("Subscribe", ignoreCase = true)) {
                hasSubscribe = true
            }

            if (signatureBuilder.length < 48) {
                if (text.startsWith("@") && text.length > 2) {
                    signatureBuilder += text
                } else if (viewId.contains("reel_main_title", ignoreCase = true) && text.isNotBlank()) {
                    signatureBuilder += text.take(24)
                }
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val isShorts = foundPlayerId ||
            (shortsTabSelected && !isHomeFeed) ||
            (!isHomeFeed && hasRemix && (hasDislike || hasComments || hasSubscribe))

        return DetectionResult(isShorts, signatureBuilder)
    }

    private fun detectInstagramReels(root: AccessibilityNodeInfo): DetectionResult {
        var foundReelsPlayerId = false
        var reelsTabSelected = false
        var isHomeTabSelected = false
        var hasReelDesc = false
        var hasAudio = false
        var hasLike = false
        var hasComment = false
        var signatureBuilder = ""

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0

        while (queue.isNotEmpty() && visited < 200) {
            val node = queue.removeFirst()
            visited++

            val viewId = node.viewIdResourceName ?: ""
            val desc = node.contentDescription?.toString() ?: ""
            val text = node.text?.toString() ?: ""

            if (viewId.contains("clips_viewer_view_pager", ignoreCase = true) ||
                viewId.contains("clips_viewer_video_layout", ignoreCase = true) ||
                viewId.contains("clips_video_container", ignoreCase = true) ||
                viewId.contains("clips_swipe_refresh_container", ignoreCase = true) ||
                viewId.contains("reel_viewer", ignoreCase = true)
            ) {
                foundReelsPlayerId = true
            }

            if ((desc.equals("Home", ignoreCase = true) || viewId.contains("feed_tab", ignoreCase = true)) &&
                node.isSelected
            ) {
                isHomeTabSelected = true
            }

            if ((desc.equals("Reels", ignoreCase = true) || text.equals("Reels", ignoreCase = true)) &&
                node.isSelected
            ) {
                reelsTabSelected = true
            }

            if (desc.contains("Reel by", ignoreCase = true)) {
                hasReelDesc = true
            }
            if (desc.contains("Audio", ignoreCase = true) || desc.contains("Original audio", ignoreCase = true)) {
                hasAudio = true
            }
            if (desc.equals("Like", ignoreCase = true) || desc.equals("Unlike", ignoreCase = true)) {
                hasLike = true
            }
            if (desc.equals("Comment", ignoreCase = true)) {
                hasComment = true
            }

            if (signatureBuilder.length < 48) {
                if (viewId.contains("clips_author_username", ignoreCase = true) && text.isNotBlank()) {
                    signatureBuilder += text
                } else if (desc.contains("Reel by", ignoreCase = true)) {
                    signatureBuilder += desc.take(30)
                }
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val isReels = foundReelsPlayerId ||
            (reelsTabSelected && !isHomeTabSelected) ||
            (!isHomeTabSelected && hasReelDesc && (hasLike || hasComment)) ||
            (!isHomeTabSelected && hasAudio && hasLike && hasComment)

        return DetectionResult(isReels, signatureBuilder)
    }

    override fun onInterrupt() {
        isServiceRunning = false
        if (::island.isInitialized) {
            island.hide()
        }
    }
}
