package com.focusguard.app

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class FocusAccessibilityService : AccessibilityService() {

    private lateinit var prefs: PrefsManager
    private lateinit var island: DynamicIslandOverlay

    private var lastCountTimeMs: Long = 0L
    private var lastBackTimeMs: Long = 0L
    private var currentlyInShortFeed: Boolean = false

    override fun onServiceConnected() {
        super.onServiceConnected()
        prefs = PrefsManager(this)
        island = DynamicIslandOverlay(this)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::island.isInitialized) {
            island.hide()
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (!::prefs.isInitialized) prefs = PrefsManager(this)
        if (!::island.isInitialized) island = DynamicIslandOverlay(this)

        val packageName = event.packageName?.toString() ?: return
        if (packageName == this.packageName) {
            if (currentlyInShortFeed) {
                currentlyInShortFeed = false
                island.hide()
            }
            return
        }

        val now = System.currentTimeMillis()

        // 1. Strict Study Mode: block selected distracting apps completely
        if (prefs.isStudyModeActive && prefs.blockedApps.contains(packageName)) {
            if (currentlyInShortFeed) {
                currentlyInShortFeed = false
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

        // 2. Check YouTube Shorts & Instagram Reels
        val isYouTube = packageName == "com.google.android.youtube"
        val isInstagram = packageName == "com.instagram.android"

        if (!isYouTube && !isInstagram) {
            if (currentlyInShortFeed) {
                currentlyInShortFeed = false
                island.hide()
            }
            return
        }

        val rootNode = rootInActiveWindow ?: return
        val inShorts = isYouTube && isInsideYouTubeShorts(rootNode)
        val inReels = isInstagram && isInsideInstagramReels(rootNode)

        if (!inShorts && !inReels) {
            if (currentlyInShortFeed) {
                currentlyInShortFeed = false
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
            if (now - lastBackTimeMs > 1000L) {
                lastBackTimeMs = now
                prefs.incrementBlockedAttempts()
                performGlobalAction(GLOBAL_ACTION_BACK)
                if (prefs.dynamicIslandEnabled) {
                    val msg = if (limitExceeded) {
                        "Limit Reached ($totalWatched/$limit) • Blocked"
                    } else if (inShorts) {
                        "Shorts Blocked • Stay Focused"
                    } else {
                        "Reels Blocked • Stay Focused"
                    }
                    island.showAlert(msg, "#F43F5E", 2500L)
                }
            }
            return
        }

        // 3. Tracking Mode: show Dynamic Island & count scrolls
        val justEntered = !currentlyInShortFeed
        currentlyInShortFeed = true

        val isScrollOrWindow = event.eventType == AccessibilityEvent.TYPE_VIEW_SCROLLED ||
            event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED

        if (justEntered || (isScrollOrWindow && now - lastCountTimeMs > 1800L)) {
            lastCountTimeMs = now
            val platformCount = if (inShorts) {
                prefs.incrementShortsCount()
            } else {
                prefs.incrementReelsCount()
            }
            val updatedTotal = prefs.getTodayTotalShortVideos()

            if (prefs.dynamicIslandEnabled) {
                island.showCounter(
                    platform = if (inShorts) "Shorts" else "Reels",
                    platformCount = platformCount,
                    totalCount = updatedTotal,
                    dailyLimit = limit,
                    accentColorHex = if (inShorts) "#FF3B30" else "#D946EF"
                )
            }
        }
    }

    private fun isInsideYouTubeShorts(root: AccessibilityNodeInfo): Boolean {
        val shortsViewIds = listOf(
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/reel_watch_fragment_root",
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_progress_bar",
            "com.google.android.youtube:id/shorts_player_view"
        )
        for (id in shortsViewIds) {
            if (root.findAccessibilityNodeInfosByViewId(id).isNotEmpty()) {
                return true
            }
        }
        return false
    }

    private fun isInsideInstagramReels(root: AccessibilityNodeInfo): Boolean {
        val reelsViewIds = listOf(
            "com.instagram.android:id/clips_viewer_view_pager",
            "com.instagram.android:id/clips_viewer_video_layout",
            "com.instagram.android:id/clips_video_container",
            "com.instagram.android:id/clips_swipe_refresh_container"
        )
        for (id in reelsViewIds) {
            if (root.findAccessibilityNodeInfosByViewId(id).isNotEmpty()) {
                return true
            }
        }
        return false
    }

    override fun onInterrupt() {
        if (::island.isInitialized) {
            island.hide()
        }
    }
}
