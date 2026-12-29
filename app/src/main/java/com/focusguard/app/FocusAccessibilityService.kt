package com.focusguard.app

import android.accessibilityservice.AccessibilityService
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.util.ArrayDeque

class FocusAccessibilityService : AccessibilityService() {

    companion object {
        @Volatile
        var isServiceRunning: Boolean = false

        @Volatile
        var activeFeedPlatform: String = "" // "", "Shorts", "Reels"
    }

    private lateinit var prefs: PrefsManager
    private lateinit var island: DynamicIslandOverlay
    private lateinit var blockScreen: BlockScreenOverlay
    private val mainHandler = Handler(Looper.getMainLooper())

    private var activeAppPackage: String = ""
    private var currentlyInShortFeed: Boolean = false
    private var lastCountTimeMs: Long = 0L
    private var lastBlockTimeMs: Long = 0L
    private var lastExitFeedTimeMs: Long = 0L
    private var lastUsageRefreshMs: Long = 0L
    private var cachedUsageMap: Map<String, Int> = emptyMap()

    // Scroll & Fingerprint state machine for 1-to-1 accuracy
    private var lastFullScreenScrollMs: Long = 0L
    private var scrollBurstDeltaY: Int = 0
    private var lastPagerIndex: Int = -1
    private var pendingPagerAdvance: Boolean = false
    private var lastCountedFingerprint: String = ""
    private val recentFingerprints = ArrayDeque<String>()

    private val youtubePackages = setOf(
        "com.google.android.youtube",
        "app.revanced.android.youtube"
    )
    private val instagramPackages = setOf(
        "com.instagram.android",
        "com.instagram.lite"
    )

    private val evaluateRunnable = Runnable {
        evaluateActiveWindow()
    }

    // 1-second live scroll duration ticker while inside Shorts/Reels
    private val scrollTickerRunnable = object : Runnable {
        override fun run() {
            if (currentlyInShortFeed && !MainActivity.isForeground) {
                val updatedSec = prefs.addScrollSeconds(1)
                if (prefs.dynamicIslandEnabled) {
                    island.updateLiveTimerOnly(updatedSec)
                }
                mainHandler.postDelayed(this, 1000L)
            }
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        isServiceRunning = true
        prefs = PrefsManager(this)
        initOverlays()
    }

    private fun initOverlays() {
        if (!::island.isInitialized) {
            island = DynamicIslandOverlay(
                context = this,
                onExitFeedRequested = {
                    performGlobalAction(GLOBAL_ACTION_BACK)
                },
                onBlockNowRequested = {
                    prefs.blockShortsReels = true
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
            )
        }
        if (!::blockScreen.isInitialized) {
            blockScreen = BlockScreenOverlay(this) {
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isServiceRunning = false
        activeFeedPlatform = ""
        mainHandler.removeCallbacks(evaluateRunnable)
        mainHandler.removeCallbacks(scrollTickerRunnable)
        if (::island.isInitialized) island.hide()
        if (::blockScreen.isInitialized) blockScreen.dismiss()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!::prefs.isInitialized) prefs = PrefsManager(this)
        initOverlays()

        val pkg = event.packageName?.toString() ?: return

        // CRITICAL FIX: Ignore our own Dynamic Island / Block Screen overlay events!
        // Only treat com.focusguard.app as foreground when MainActivity is genuinely resumed.
        if (pkg == this.packageName) {
            if (MainActivity.isForeground) {
                exitShortFeedIfActive()
                blockScreen.dismiss()
            }
            return
        }

        // Ignore transient system UI (status bar, volume slider, keyboard, launcher transitions)
        if (pkg == "com.android.systemui" ||
            pkg.contains("inputmethod", ignoreCase = true) ||
            pkg.contains("keyboard", ignoreCase = true)
        ) {
            return
        }

        val now = System.currentTimeMillis()
        activeAppPackage = pkg

        // 1. Strict Study Mode: show Mindful Block Shield on blocked apps
        if (prefs.isStudyModeActive && prefs.blockedApps.contains(pkg)) {
            exitShortFeedIfActive(hideIsland = true)
            if (now - lastBlockTimeMs > 1500L) {
                lastBlockTimeMs = now
                prefs.incrementBlockedAttempts()
                val appLabel = getAppLabel(pkg)
                blockScreen.show(
                    appName = appLabel,
                    title = "Strict Study Mode",
                    subtitle = "App locked while studying",
                    allowSnooze = false
                )
            }
            return
        }

        // 2. Per-App Daily Time Limit Check (via UsageStatsManager, cached every 15s)
        val appLimitMin = prefs.getAppDailyLimitMinutes(pkg)
        if (appLimitMin > 0 && !prefs.isAppSnoozed(pkg)) {
            if (now - lastUsageRefreshMs > 15000L) {
                lastUsageRefreshMs = now
                cachedUsageMap = UsageStatsHelper.getTodayUsageMinutesMap(this)
            }
            val usedMin = cachedUsageMap[pkg] ?: 0
            if (usedMin >= appLimitMin) {
                exitShortFeedIfActive(hideIsland = true)
                if (now - lastBlockTimeMs > 1800L) {
                    lastBlockTimeMs = now
                    prefs.incrementBlockedAttempts()
                    val appLabel = getAppLabel(pkg)
                    blockScreen.show(
                        appName = appLabel,
                        title = "Daily Limit Reached",
                        subtitle = "Used ${usedMin}m / ${appLimitMin}m today",
                        allowSnooze = true,
                        onSnooze2Min = {
                            prefs.setAppSnoozeUntil(pkg, System.currentTimeMillis() + 120_000L)
                        }
                    )
                }
                return
            }
        }

        // Dismiss block shield automatically if user navigated away to an allowed app or Home launcher
        blockScreen.dismiss()

        // 3. Only track Shorts/Reels inside YouTube & Instagram
        val isYouTube = youtubePackages.contains(pkg)
        val isInstagram = instagramPackages.contains(pkg)

        if (!isYouTube && !isInstagram) {
            exitShortFeedIfActive()
            return
        }

        // 4. Track genuine vertical full-screen pager swipes
        if (event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED) {
            val dm = resources.displayMetrics
            val source = event.source
            var isMainVerticalPager = false

            if (source != null) {
                val r = Rect()
                source.getBoundsInScreen(r)
                isMainVerticalPager =
                    r.height() > dm.heightPixels * 0.52f &&
                    r.width() > dm.widthPixels * 0.68f
            } else {
                val dy = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    kotlin.math.abs(event.scrollDeltaY)
                } else {
                    0
                }
                if (dy > dm.heightPixels * 0.08f || (event.fromIndex >= 0 && event.toIndex >= 0)) {
                    isMainVerticalPager = true
                }
            }

            if (isMainVerticalPager) {
                if (now - lastFullScreenScrollMs > 900L) {
                    scrollBurstDeltaY = 0
                }
                lastFullScreenScrollMs = now
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    scrollBurstDeltaY += kotlin.math.abs(event.scrollDeltaY)
                }
                val idx = if (event.toIndex >= 0) event.toIndex else event.fromIndex
                if (idx >= 0 && idx != lastPagerIndex) {
                    if (lastPagerIndex != -1 && idx > lastPagerIndex) {
                        pendingPagerAdvance = true
                    }
                    lastPagerIndex = idx
                }
            }
        }

        // Debounce evaluation so mid-swipe animation settles cleanly
        mainHandler.removeCallbacks(evaluateRunnable)
        val delayMs = when {
            !currentlyInShortFeed -> 140L
            event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED -> 260L
            else -> 240L
        }
        mainHandler.postDelayed(evaluateRunnable, delayMs)
    }

    private fun getAppLabel(packageName: String): String {
        return try {
            val info = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(info).toString()
        } catch (_: Exception) {
            packageName
        }
    }

    private fun findTargetAppRoot(targetPkg: String): AccessibilityNodeInfo? {
        // First look through interactive windows so our own overlay window NEVER masks YouTube/Instagram
        try {
            val allWindows = windows
            if (allWindows != null) {
                for (win in allWindows) {
                    if (win.type == AccessibilityWindowInfo.TYPE_APPLICATION) {
                        val r = win.root
                        if (r != null && r.packageName?.toString() == targetPkg) {
                            return r
                        }
                    }
                }
            }
        } catch (_: Exception) {
        }
        val active = rootInActiveWindow
        return if (active?.packageName?.toString() == targetPkg) active else null
    }

    private fun evaluateActiveWindow() {
        if (MainActivity.isForeground) {
            exitShortFeedIfActive()
            return
        }

        val isYouTube = youtubePackages.contains(activeAppPackage)
        val isInstagram = instagramPackages.contains(activeAppPackage)
        if (!isYouTube && !isInstagram) return

        val root = findTargetAppRoot(activeAppPackage) ?: return
        val dm = resources.displayMetrics
        val screenW = dm.widthPixels
        val screenH = dm.heightPixels

        val scan = if (isYouTube) {
            scanYouTubeShorts(root, screenW, screenH)
        } else {
            scanInstagramReels(root, screenW, screenH)
        }

        // Pause counting while user scrolls Comments / Share bottom sheet on top of a Short/Reel
        if (scan.isOverlaySheetOpen && currentlyInShortFeed) {
            pendingPagerAdvance = false
            scrollBurstDeltaY = 0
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
            if (now - lastBlockTimeMs > 1000L) {
                lastBlockTimeMs = now
                prefs.incrementBlockedAttempts()
                performGlobalAction(GLOBAL_ACTION_BACK)
                if (prefs.dynamicIslandEnabled) {
                    val msg = when {
                        limitExceeded -> "Limit Reached ($totalWatched/$limit)"
                        isYouTube -> "Shorts Blocked • Focus"
                        else -> "Reels Blocked • Focus"
                    }
                    island.showAlert(msg, "#F43F5E", 2500L)
                }
            }
            return
        }

        // Tracking Mode: auto-appear Dynamic Island + accurate 1-to-1 counting
        val justEntered = !currentlyInShortFeed
        val platformName = if (isYouTube) "Shorts" else "Reels"
        val accentHex = if (isYouTube) "#FF3B30" else "#D946EF"

        if (justEntered) {
            currentlyInShortFeed = true
            activeFeedPlatform = platformName
            mainHandler.removeCallbacks(scrollTickerRunnable)
            mainHandler.postDelayed(scrollTickerRunnable, 1000L)
        }

        val fp = scan.fingerprint
        val hasFp = fp.isNotEmpty()
        val isUnseenFp = hasFp && fp != lastCountedFingerprint && !recentFingerprints.contains(fp)
        val recentSwipe = (now - lastFullScreenScrollMs) < 2800L
        val largeSwipeGesture = scrollBurstDeltaY > (screenH * 0.20f).toInt()

        val shouldIncrement = when {
            justEntered -> {
                val sameVideoQuickReturn = hasFp &&
                    fp == lastCountedFingerprint &&
                    (now - lastExitFeedTimeMs < 15000L)
                !sameVideoQuickReturn
            }
            isUnseenFp && (recentSwipe || (lastCountedFingerprint.isNotEmpty() && now - lastCountTimeMs > 1400L)) -> {
                true
            }
            !hasFp && (pendingPagerAdvance || largeSwipeGesture) && (now - lastCountTimeMs > 1050L) -> {
                true
            }
            hasFp && pendingPagerAdvance && fp != lastCountedFingerprint && (now - lastCountTimeMs > 950L) -> {
                true
            }
            else -> false
        }

        if (shouldIncrement) {
            lastCountTimeMs = now
            pendingPagerAdvance = false
            scrollBurstDeltaY = 0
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
            val scrollSec = prefs.getTodayScrollSeconds()

            if (prefs.dynamicIslandEnabled) {
                val nudgeStep = prefs.mindfulNudgeInterval
                if (nudgeStep > 0 && updatedTotal > 0 && updatedTotal % nudgeStep == 0 && (limit == 0 || updatedTotal < limit)) {
                    island.showAlert(
                        message = "$updatedTotal watched • Still intentional?",
                        accentColorHex = "#F59E0B",
                        durationMs = 2400L
                    )
                    mainHandler.postDelayed({
                        if (currentlyInShortFeed && prefs.dynamicIslandEnabled) {
                            island.showCounter(
                                platform = platformName,
                                platformCount = if (isYouTube) prefs.getTodayShortsCount() else prefs.getTodayReelsCount(),
                                totalCount = prefs.getTodayTotalShortVideos(),
                                dailyLimit = prefs.dailyReelLimit,
                                todayScrollSeconds = prefs.getTodayScrollSeconds(),
                                accentColorHex = accentHex,
                                animateIncrement = false
                            )
                        }
                    }, 2500L)
                } else {
                    island.showCounter(
                        platform = platformName,
                        platformCount = platformCount,
                        totalCount = updatedTotal,
                        dailyLimit = limit,
                        todayScrollSeconds = scrollSec,
                        accentColorHex = accentHex,
                        animateIncrement = true
                    )
                }
            }
        } else {
            if (hasFp && lastCountedFingerprint.isEmpty()) {
                lastCountedFingerprint = fp
                rememberFingerprint(fp)
            }
            // Guarantee Dynamic Island auto-appears immediately whenever entering Shorts/Reels
            if (justEntered && prefs.dynamicIslandEnabled) {
                val platformCount = if (isYouTube) prefs.getTodayShortsCount() else prefs.getTodayReelsCount()
                island.showCounter(
                    platform = platformName,
                    platformCount = platformCount,
                    totalCount = prefs.getTodayTotalShortVideos(),
                    dailyLimit = limit,
                    todayScrollSeconds = prefs.getTodayScrollSeconds(),
                    accentColorHex = accentHex,
                    animateIncrement = false
                )
            }
        }
    }

    private fun rememberFingerprint(fp: String) {
        if (recentFingerprints.contains(fp)) return
        recentFingerprints.addLast(fp)
        while (recentFingerprints.size > 25) {
            recentFingerprints.removeFirst()
        }
    }

    private fun exitShortFeedIfActive(hideIsland: Boolean = true) {
        if (currentlyInShortFeed) {
            currentlyInShortFeed = false
            activeFeedPlatform = ""
            lastExitFeedTimeMs = System.currentTimeMillis()
            lastPagerIndex = -1
            pendingPagerAdvance = false
            scrollBurstDeltaY = 0
            mainHandler.removeCallbacks(scrollTickerRunnable)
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

    private fun isCenterOnScreen(rect: Rect, screenW: Int, screenH: Int): Boolean {
        if (rect.width() <= 0 || rect.height() <= 0) return false
        val cx = (rect.left + rect.right) / 2
        val cy = (rect.top + rect.bottom) / 2
        return cx in 0..screenW && cy in 0..screenH
    }

    private fun isCompletelyOffScreen(rect: Rect, screenW: Int, screenH: Int): Boolean {
        if (rect.width() <= 0 || rect.height() <= 0) return false
        return rect.right < -20 || rect.left > screenW + 20 || rect.bottom < -20 || rect.top > screenH + 20
    }

    private fun scanYouTubeShorts(root: AccessibilityNodeInfo, screenW: Int, screenH: Int): ScanResult {
        var foundPlayerId = false
        var shortsTabSelected = false
        var regularWatchPlayer = false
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

        while (queue.isNotEmpty() && visited < 650) {
            val node = queue.removeFirst()
            visited++

            node.getBoundsInScreen(rect)
            // Skip entire preloaded off-screen ViewPager page subtrees for speed & accuracy
            if (visited > 1 && isCompletelyOffScreen(rect, screenW, screenH)) {
                continue
            }

            val onScreen = node.isVisibleToUser && isCenterOnScreen(rect, screenW, screenH)
            val viewId = node.viewIdResourceName ?: ""
            val desc = node.contentDescription?.toString()?.trim() ?: ""
            val text = node.text?.toString()?.trim() ?: ""
            val cls = node.className?.toString() ?: ""

            if (onScreen) {
                if (cls.contains("EditText", ignoreCase = true) ||
                    viewId.contains("engagement_panel", ignoreCase = true) ||
                    viewId.contains("comment_composer", ignoreCase = true) ||
                    ((text.equals("Comments", ignoreCase = true) || text.equals("Share", ignoreCase = true)) &&
                        rect.top > screenH * 0.12f && rect.top < screenH * 0.65f)
                ) {
                    isOverlaySheet = true
                }

                if (viewId.contains("reel_player_page_container", ignoreCase = true) ||
                    viewId.contains("reel_watch_fragment_root", ignoreCase = true) ||
                    viewId.contains("reel_recycler", ignoreCase = true) ||
                    viewId.contains("reel_progress_bar", ignoreCase = true) ||
                    viewId.contains("shorts_player_view", ignoreCase = true) ||
                    viewId.contains("reel_pivot_button", ignoreCase = true) ||
                    viewId.contains("reel_dyn_", ignoreCase = true)
                ) {
                    foundPlayerId = true
                }

                if (viewId.contains("watch_while_time_bar", ignoreCase = true) ||
                    viewId.contains("next_gen_watch_layout", ignoreCase = true)
                ) {
                    regularWatchPlayer = true
                }

                if (rect.top > screenH * 0.84f) {
                    if ((desc.equals("Shorts", ignoreCase = true) || text.equals("Shorts", ignoreCase = true)) && node.isSelected) {
                        shortsTabSelected = true
                    }
                }

                // Spatial right-edge vertical action bar (distinctive to YouTube Shorts)
                val onRightEdge = rect.left > screenW * 0.68f && rect.top > screenH * 0.20f && rect.bottom < screenH * 0.93f
                if (onRightEdge) {
                    if (desc.contains("Dislike", ignoreCase = true) ||
                        desc.contains("Remix", ignoreCase = true) ||
                        text.equals("Remix", ignoreCase = true) ||
                        desc.contains("comment", ignoreCase = true) ||
                        desc.contains("Share", ignoreCase = true) ||
                        desc.contains("like this video", ignoreCase = true) ||
                        desc.contains("Sound", ignoreCase = true)
                    ) {
                        rightEdgeActionSignals++
                    }
                    if (commentToken.isEmpty() && desc.contains("comment", ignoreCase = true)) {
                        commentToken = desc.take(26)
                    }
                    if (soundToken.isEmpty() && (desc.contains("Sound", ignoreCase = true) || desc.contains("Audio", ignoreCase = true))) {
                        soundToken = desc.take(26)
                    }
                }

                // Lower-left visible creator handle & title
                val inBottomLeft = rect.top > screenH * 0.52f && rect.bottom < screenH * 0.93f && rect.left < screenW * 0.80f
                if (inBottomLeft) {
                    if (handleToken.isEmpty()) {
                        if (text.startsWith("@") && text.length > 2) {
                            handleToken = text.take(28)
                        } else if (desc.startsWith("Subscribe to ", ignoreCase = true)) {
                            handleToken = desc.removePrefix("Subscribe to ").take(28)
                        } else if (desc.startsWith("Go to channel ", ignoreCase = true)) {
                            handleToken = desc.removePrefix("Go to channel ").take(28)
                        }
                    }
                    if (titleToken.isEmpty() &&
                        text.length >= 5 &&
                        !text.startsWith("@") &&
                        !text.equals("Subscribe", ignoreCase = true) &&
                        !text.equals("Subscribed", ignoreCase = true) &&
                        !text.equals("See more", ignoreCase = true) &&
                        !text.equals("Shorts", ignoreCase = true)
                    ) {
                        titleToken = text.take(32)
                    }
                }
            }

            for (i in 0 until node.childCount) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }

        val isShorts = (foundPlayerId || shortsTabSelected || rightEdgeActionSignals >= 2) &&
            !(regularWatchPlayer && !foundPlayerId && !shortsTabSelected && rightEdgeActionSignals < 2)

        val fp = listOf(handleToken, titleToken, soundToken, commentToken)
            .filter { it.isNotEmpty() }
            .joinToString("|")

        return ScanResult(isShorts, isOverlaySheet, fp)
    }

    private fun scanInstagramReels(root: AccessibilityNodeInfo, screenW: Int, screenH: Int): ScanResult {
        var foundReelsPlayerId = false
        var reelsTabSelected = false
        var rightEdgeActionSignals = 0
        var isOverlaySheet = false

        var authorToken = ""
        var audioToken = ""
        var captionToken = ""
        var commentToken = ""

        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        val rect = Rect()
        var visited = 0

        while (queue.isNotEmpty() && visited < 650) {
            val node = queue.removeFirst()
            visited++

            node.getBoundsInScreen(rect)
            if (visited > 1 && isCompletelyOffScreen(rect, screenW, screenH)) {
                continue
            }

            val onScreen = node.isVisibleToUser && isCenterOnScreen(rect, screenW, screenH)
            val viewId = node.viewIdResourceName ?: ""
            val desc = node.contentDescription?.toString()?.trim() ?: ""
            val text = node.text?.toString()?.trim() ?: ""
            val cls = node.className?.toString() ?: ""

            if (onScreen) {
                if (cls.contains("EditText", ignoreCase = true) ||
                    viewId.contains("comment_composer", ignoreCase = true) ||
                    viewId.contains("bottom_sheet", ignoreCase = true) ||
                    ((text.equals("Comments", ignoreCase = true) || text.equals("Share", ignoreCase = true)) &&
                        rect.top > screenH * 0.12f && rect.top < screenH * 0.65f)
                ) {
                    isOverlaySheet = true
                }

                if (viewId.contains("clips_viewer_view_pager", ignoreCase = true) ||
                    viewId.contains("clips_viewer_video_layout", ignoreCase = true) ||
                    viewId.contains("clips_video_container", ignoreCase = true) ||
                    viewId.contains("clips_swipe_refresh_container", ignoreCase = true) ||
                    viewId.contains("clips_ufi_component", ignoreCase = true) ||
                    viewId.contains("reel_viewer", ignoreCase = true)
                ) {
                    foundReelsPlayerId = true
                }

                if (rect.top > screenH * 0.84f) {
                    if ((desc.equals("Reels", ignoreCase = true) || text.equals("Reels", ignoreCase = true)) && node.isSelected) {
                        reelsTabSelected = true
                    }
                }

                // Vertical right-edge stack (unique to Reels, never on Home feed posts)
                val onRightEdge = rect.left > screenW * 0.68f && rect.top > screenH * 0.25f && rect.bottom < screenH * 0.93f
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
                        commentToken = desc.take(26)
                    }
                }

                // Lower-left visible Reel metadata
                val inLowerArea = rect.top > screenH * 0.52f && rect.bottom < screenH * 0.94f && rect.left < screenW * 0.82f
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
                        text.length >= 5 &&
                        !text.equals("Follow", ignoreCase = true) &&
                        !text.equals("Following", ignoreCase = true) &&
                        !text.equals("Sponsored", ignoreCase = true) &&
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

        val isReels = foundReelsPlayerId || reelsTabSelected || rightEdgeActionSignals >= 3
        val fp = listOf(authorToken, audioToken, captionToken, commentToken)
            .filter { it.isNotEmpty() }
            .joinToString("|")

        return ScanResult(isReels, isOverlaySheet, fp)
    }

    override fun onInterrupt() {
        isServiceRunning = false
        activeFeedPlatform = ""
        mainHandler.removeCallbacks(evaluateRunnable)
        mainHandler.removeCallbacks(scrollTickerRunnable)
        if (::island.isInitialized) island.hide()
        if (::blockScreen.isInitialized) blockScreen.dismiss()
    }
}
