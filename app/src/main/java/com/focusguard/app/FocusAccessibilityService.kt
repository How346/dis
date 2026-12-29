package com.focusguard.app

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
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
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activePackage: String = ""
    private var currentlyInShortFeed: Boolean = false
    private var lastCountTimeMs: Long = 0L
    private var lastBackTimeMs: Long = 0L
    private var lastExitFeedTimeMs: Long = 0L

    // Scroll & Fingerprint state machine for accurate 1-to-1 counting
    private var lastFullScreenScrollMs: Long = 0L
    private var lastPagerIndex: Int = -1
    private var pendingPagerAdvance: Boolean = false
    private var lastCountedFingerprint: String = ""
    private val recentFingerprints = ArrayDeque<String>()

    private val evaluateRunnable = Runnable {
        evaluateActiveWindow()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
        prefs = PrefsManager(this)
        island = DynamicIslandOverlay(this) {
            performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        mainHandler.removeCallbacks(evaluateRunnable)
        if (::island.isInitialized) {
            island.hide()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!::prefs.isInitialized) prefs = PrefsManager(this)
        if (!::island.isInitialized) {
            island = DynamicIslandOverlay(this) {
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
        }

        val packageName = event.packageName?.toString() ?: return

        // Ignore transient system UI (status bar, volume bar, keyboard)
        if (packageName == "com.android.systemui" ||
            packageName.contains("inputmethod", ignoreCase = true) ||
            packageName.contains("keyboard", ignoreCase = true)
        ) {
            return
        }

        activePackage = packageName
        val now = System.currentTimeMillis()

        // If user opened FocusGuard itself, hide the short-feed island cleanly
        if (packageName == this.packageName) {
            exitShortFeedIfActive()
            return
        }

        // 1. Strict Study Mode: immediately block selected distracting apps
        if (prefs.isStudyModeActive && prefs.blockedApps.contains(packageName)) {
            exitShortFeedIfActive(hideIsland = false)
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

        // 2. Only inspect YouTube & Instagram for Shorts/Reels
        val isYouTube = packageName == "com.google.android.youtube"
        val isInstagram = packageName == "com.instagram.android"

        if (!isYouTube && !isInstagram) {
            exitShortFeedIfActive()
            return
        }

        // 3. Detect genuine full-screen vertical swipe on the Shorts/Reels pager
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            val dm = resources.displayMetrics
            val source = event.source
            var isMainVerticalPager = false
            if (source != null) {
                val r = Rect()
                source.getBoundsInScreen(r)
                isMainVerticalPager =
                    r.height() > dm.heightPixels * 0.58f &&
                    r.width() > dm.widthPixels * 0.72f
            } else {
                // Some custom pagers emit null source; check vertical delta safely (API 28+)
                val dy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    kotlin.math.abs(event.scrollDeltaY)
                } else {
                    0
                }
                if (dy > dm.heightPixels * 0.12f || (event.fromIndex >= 0 && event.toIndex >= 0)) {
                    isMainVerticalPager = true
                }
            }

            if (isMainVerticalPager) {
                lastFullScreenScrollMs = now
                val idx = if (event.toIndex >= 0) event.toIndex else event.fromIndex
                if (idx >= 0 && idx != lastPagerIndex) {
                    if (lastPagerIndex != -1 && idx > lastPagerIndex) {
                        pendingPagerAdvance = true
                    }
                    lastPagerIndex = idx
                }
            }
        }

        // Debounce evaluation so mid-swipe animation frames settle before reading visible video
        mainHandler.removeCallbacks(evaluateRunnable)
        val delayMs = if (!currentlyInShortFeed && event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            160L
        } else {
            280L
        }
        mainHandler.postDelayed(evaluateRunnable, delayMs)
    }

    private fun evaluateActiveWindow() {
        val isYouTube = activePackage == "com.google.android.youtube"
        val isInstagram = activePackage == "com.instagram.android"
        if (!isYouTube && !isInstagram) return

        val root = rootInActiveWindow ?: return
        val dm = resources.displayMetrics
        val screenW = dm.widthPixels
        val screenH = dm.heightPixels

        val scan = if (isYouTube) {
            scanYouTubeShorts(root, screenW, screenH)
        } else {
            scanInstagramReels(root, screenW, screenH)
        }

        // If user opened Comments / Share sheet on top of a Short/Reel, freeze state (no false count, no reset)
        if (scan.isOverlaySheetOpen && currentlyInShortFeed) {
            pendingPagerAdvance = false
            return
        }

        if (!scan.isShortFeed) {
            exitShortFeedIfActive()
            return
        }

        val now = System.currentTimeMillis()
        val limit = prefs.dailyReelLimit
        val totalWatched = prefs.getTodayTotalShortVideos()
        val limitExceeded = limit > 0 && totalWatched >= limit && prefs.autoBlockAtLimit
        val shouldBlock = prefs.blockShortsReels || prefs.isStudyModeActive || limitExceeded

        if (shouldBlock) {
            exitShortFeedIfActive(hideIsland = false)
            if (now - lastBackTimeMs > 1000L) {
                lastBackTimeMs = now
                prefs.incrementBlockedAttempts()
                performGlobalAction(GLOBAL_ACTION_BACK)
                if (prefs.dynamicIslandEnabled) {
                    val msg = when {
                        limitExceeded -> "Limit Reached ($totalWatched/$limit)"
                        isYouTube -> "Shorts Blocked • Focus"
                        else -> "Reels Blocked • Focus"
                    }
                    island.showAlert(msg, "#F43F5E", 2400L)
                }
            }
            return
        }

        // Tracking Mode: accurate 1-to-1 counting
        val justEntered = !currentlyInShortFeed
        currentlyInShortFeed = true

        val fp = scan.fingerprint
        val hasFp = fp.isNotEmpty()
        val isNewFp = hasFp && fp != lastCountedFingerprint && !recentFingerprints.contains(fp)
        val recentSwipe = (now - lastFullScreenScrollMs) < 2600L

        val shouldIncrement = when {
            justEntered -> {
                // Avoid double-counting if returning to the exact same video within 12s
                val sameVideoQuickReturn = hasFp && fp == lastCountedFingerprint && (now - lastExitFeedTimeMs < 12000L)
                !sameVideoQuickReturn
            }
            isNewFp && (recentSwipe || (lastCountedFingerprint.isNotEmpty() && now - lastCountTimeMs > 1600L)) -> {
                true
            }
            pendingPagerAdvance && (now - lastCountTimeMs > 950L) -> {
                true
            }
            else -> false
        }

        val platformName = if (isYouTube) "Shorts" else "Reels"
        val accentHex = if (isYouTube) "#FF3B30" else "#D946EF"

        if (shouldIncrement) {
            lastCountTimeMs = now
            pendingPagerAdvance = false
            if (hasFp) {
                lastCountedFingerprint = fp
                rememberFingerprint(fp)
            }
            val platformCount = if (isYouTube) {
                prefs.incrementShortsCount()
            } else {
                prefs.incrementReelsCount()
            }
            val updatedTotal = prefs.getTodayTotalShortVideos()

            if (prefs.dynamicIslandEnabled) {
                island.showCounter(
                    platform = platformName,
                    platformCount = platformCount,
                    totalCount = updatedTotal,
                    dailyLimit = limit,
                    accentColorHex = accentHex,
                    animateIncrement = true
                )
            }
        } else {
            // Keep fingerprint primed & ensure Island stays visible if returning to same video
            if (hasFp && lastCountedFingerprint.isEmpty()) {
                lastCountedFingerprint = fp
                rememberFingerprint(fp)
            }
            if (justEntered && prefs.dynamicIslandEnabled) {
                val platformCount = if (isYouTube) prefs.getTodayShortsCount() else prefs.getTodayReelsCount()
                island.showCounter(
                    platform = platformName,
                    platformCount = platformCount,
                    totalCount = prefs.getTodayTotalShortVideos(),
                    dailyLimit = limit,
                    accentColorHex = accentHex,
                    animateIncrement = false
                )
            }
        }
    }

    private fun rememberFingerprint(fp: String) {
        if (recentFingerprints.contains(fp)) return
        recentFingerprints.addLast(fp)
        while (recentFingerprints.size > 4) {
            recentFingerprints.removeFirst()
        }
    }

    private fun exitShortFeedIfActive(hideIsland: Boolean = true) {
        if (currentlyInShortFeed) {
            currentlyInShortFeed = false
            lastExitFeedTimeMs = System.currentTimeMillis()
            lastPagerIndex = -1
            pendingPagerAdvance = false
            if (hideIsland && ::island.isInitialized) {
                island.hide()
            }
        }
    }

    private data class ScanResult(
        val isShortFeed: Boolean,
        val isOverlaySheetOpen: Boolean,
        val fingerprint: String
    )

    private fun isNodeVisibleOnScreen(node: AccessibilityNodeInfo, screenW: Int, screenH: Int, outRect: Rect): Boolean {
        if (!node.isVisibleToUser) return false
        node.getBoundsInScreen(outRect)
        if (outRect.width() <= 0 || outRect.height() <= 0) return false
        // Ignore off-screen preloaded ViewPager pages (left/right or completely above/below screen)
        val centerX = (outRect.left + outRect.right) / 2
        val centerY = (outRect.top + outRect.bottom) / 2
        return centerX in 0..screenW && centerY in 0..screenH
    }

    private fun scanYouTubeShorts(root: AccessibilityNodeInfo, screenW: Int, screenH: Int): ScanResult {
        var foundPlayerId = false
        var shortsTabSelected = false
        var isHomeTabSelected = false
        var rightEdgeActionSignals = 0
        var isOverlaySheet = false

        var handleToken = ""
        var titleToken = ""
        var commentToken = ""
        var soundToken = ""

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val rect = Rect()
        var visited = 0

        while (queue.isNotEmpty() && visited < 260) {
            val node = queue.removeFirst()
            visited++

            val visible = isNodeVisibleOnScreen(node, screenW, screenH, rect)
            val viewId = node.viewIdResourceName ?: ""
            val desc = node.contentDescription?.toString()?.trim() ?: ""
            val text = node.text?.toString()?.trim() ?: ""
            val cls = node.className?.toString() ?: ""

            if (visible) {
                // Detect Comments / Share / Description bottom sheet
                if (cls.contains("EditText", ignoreCase = true) ||
                    viewId.contains("engagement_panel", ignoreCase = true) ||
                    viewId.contains("comment_composer", ignoreCase = true) ||
                    ((text.equals("Comments", ignoreCase = true) || text.equals("Share", ignoreCase = true)) &&
                        rect.top > screenH * 0.12f && rect.top < screenH * 0.65f)
                ) {
                    isOverlaySheet = true
                }

                // Strong Shorts Player IDs
                if (viewId.contains("reel_player_page_container", ignoreCase = true) ||
                    viewId.contains("reel_watch_fragment_root", ignoreCase = true) ||
                    viewId.contains("reel_recycler", ignoreCase = true) ||
                    viewId.contains("reel_progress_bar", ignoreCase = true) ||
                    viewId.contains("shorts_player_view", ignoreCase = true) ||
                    viewId.contains("reel_dyn_", ignoreCase = true)
                ) {
                    foundPlayerId = true
                }

                // Bottom navigation tab state
                if (rect.top > screenH * 0.85f) {
                    if ((desc.equals("Home", ignoreCase = true) || text.equals("Home", ignoreCase = true)) && node.isSelected) {
                        isHomeTabSelected = true
                    }
                    if ((desc.equals("Shorts", ignoreCase = true) || text.equals("Shorts", ignoreCase = true)) && node.isSelected) {
                        shortsTabSelected = true
                    }
                }

                // Spatial right-edge vertical action bar detection (unique to Shorts player)
                val onRightEdge = rect.left > screenW * 0.72f && rect.top > screenH * 0.25f && rect.bottom < screenH * 0.92f
                if (onRightEdge) {
                    if (desc.contains("Dislike", ignoreCase = true) ||
                        desc.contains("Remix", ignoreCase = true) ||
                        text.equals("Remix", ignoreCase = true) ||
                        desc.contains("comment", ignoreCase = true) ||
                        desc.contains("Share", ignoreCase = true) ||
                        desc.contains("like this video", ignoreCase = true)
                    ) {
                        rightEdgeActionSignals++
                    }
                    if (commentToken.isEmpty() && desc.contains("comment", ignoreCase = true)) {
                        commentToken = desc.take(28)
                    }
                    if (soundToken.isEmpty() && (desc.contains("Sound", ignoreCase = true) || desc.contains("Audio", ignoreCase = true))) {
                        soundToken = desc.take(28)
                    }
                }

                // Visible channel handle & caption in lower-left zone
                val inBottomLeft = rect.top > screenH * 0.55f && rect.bottom < screenH * 0.92f && rect.left < screenW * 0.78f
                if (inBottomLeft) {
                    if (handleToken.isEmpty() && text.startsWith("@") && text.length > 2) {
                        handleToken = text.take(28)
                    } else if (titleToken.isEmpty() &&
                        text.length >= 6 &&
                        !text.startsWith("@") &&
                        !text.equals("Subscribe", ignoreCase = true) &&
                        !text.equals("Subscribed", ignoreCase = true) &&
                        !text.equals("See more", ignoreCase = true)
                    ) {
                        titleToken = text.take(32)
                    }
                }
            }

            // Enqueue children (still traverse containers even if container bounds are full screen)
            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val isShorts = !isHomeTabSelected && (foundPlayerId || shortsTabSelected || rightEdgeActionSignals >= 2)
        val fp = listOf(handleToken, titleToken, commentToken, soundToken)
            .filter { it.isNotEmpty() }
            .joinToString("|")

        return ScanResult(isShorts, isOverlaySheet, fp)
    }

    private fun scanInstagramReels(root: AccessibilityNodeInfo, screenW: Int, screenH: Int): ScanResult {
        var foundReelsPlayerId = false
        var reelsTabSelected = false
        var isHomeTabSelected = false
        var rightEdgeActionSignals = 0
        var isOverlaySheet = false

        var authorToken = ""
        var audioToken = ""
        var commentToken = ""
        var captionToken = ""

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val rect = Rect()
        var visited = 0

        while (queue.isNotEmpty() && visited < 260) {
            val node = queue.removeFirst()
            visited++

            val visible = isNodeVisibleOnScreen(node, screenW, screenH, rect)
            val viewId = node.viewIdResourceName ?: ""
            val desc = node.contentDescription?.toString()?.trim() ?: ""
            val text = node.text?.toString()?.trim() ?: ""
            val cls = node.className?.toString() ?: ""

            if (visible) {
                // Detect Comments / Share sheet
                if (cls.contains("EditText", ignoreCase = true) ||
                    viewId.contains("comment_composer", ignoreCase = true) ||
                    viewId.contains("bottom_sheet", ignoreCase = true) ||
                    ((text.equals("Comments", ignoreCase = true) || text.equals("Share", ignoreCase = true)) &&
                        rect.top > screenH * 0.12f && rect.top < screenH * 0.65f)
                ) {
                    isOverlaySheet = true
                }

                // Strong Reels Player IDs
                if (viewId.contains("clips_viewer_view_pager", ignoreCase = true) ||
                    viewId.contains("clips_viewer_video_layout", ignoreCase = true) ||
                    viewId.contains("clips_video_container", ignoreCase = true) ||
                    viewId.contains("clips_swipe_refresh_container", ignoreCase = true) ||
                    viewId.contains("reel_viewer", ignoreCase = true)
                ) {
                    foundReelsPlayerId = true
                }

                // Bottom nav tabs
                if (rect.top > screenH * 0.85f) {
                    if ((desc.equals("Home", ignoreCase = true) || viewId.contains("feed_tab", ignoreCase = true)) && node.isSelected) {
                        isHomeTabSelected = true
                    }
                    if ((desc.equals("Reels", ignoreCase = true) || text.equals("Reels", ignoreCase = true)) && node.isSelected) {
                        reelsTabSelected = true
                    }
                }

                // Spatial right-edge vertical action bar (Like, Comment, Share, More on Reels)
                val onRightEdge = rect.left > screenW * 0.72f && rect.top > screenH * 0.30f && rect.bottom < screenH * 0.92f
                if (onRightEdge) {
                    if (desc.equals("Like", ignoreCase = true) ||
                        desc.equals("Unlike", ignoreCase = true) ||
                        desc.contains("Comment", ignoreCase = true) ||
                        desc.contains("Send", ignoreCase = true) ||
                        desc.contains("Share", ignoreCase = true) ||
                        desc.contains("Audio", ignoreCase = true) ||
                        desc.contains("More", ignoreCase = true)
                    ) {
                        rightEdgeActionSignals++
                    }
                    if (commentToken.isEmpty() && desc.contains("Comment", ignoreCase = true)) {
                        commentToken = desc.take(28)
                    }
                }

                // Author, Audio, Caption in visible Reel area
                val inLowerArea = rect.top > screenH * 0.55f && rect.bottom < screenH * 0.94f && rect.left < screenW * 0.80f
                if (inLowerArea) {
                    if (authorToken.isEmpty()) {
                        if (viewId.contains("clips_author_username", ignoreCase = true) && text.isNotBlank()) {
                            authorToken = text.take(28)
                        } else if (desc.contains("Reel by", ignoreCase = true)) {
                            authorToken = desc.take(32)
                        } else if (desc.startsWith("Profile picture of", ignoreCase = true)) {
                            authorToken = desc.take(32)
                        }
                    }
                    if (audioToken.isEmpty() && (desc.contains("Audio", ignoreCase = true) || text.contains("Original audio", ignoreCase = true))) {
                        audioToken = (if (desc.isNotEmpty()) desc else text).take(30)
                    }
                    if (captionToken.isEmpty() &&
                        text.length >= 6 &&
                        !text.equals("Follow", ignoreCase = true) &&
                        !text.equals("Following", ignoreCase = true) &&
                        !text.equals("Original audio", ignoreCase = true)
                    ) {
                        captionToken = text.take(30)
                    }
                }
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val isReels = !isHomeTabSelected && (foundReelsPlayerId || reelsTabSelected || rightEdgeActionSignals >= 3)
        val fp = listOf(authorToken, audioToken, captionToken, commentToken)
            .filter { it.isNotEmpty() }
            .joinToString("|")

        return ScanResult(isReels, isOverlaySheet, fp)
    }

    override fun onInterrupt() {
        isServiceRunning = false
        mainHandler.removeCallbacks(evaluateRunnable)
        if (::island.isInitialized) {
            island.hide()
        }
    }
}
