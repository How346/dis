package com.focusguard.app

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class DailyStat(
    val dayLabel: String,
    val shorts: Int,
    val reels: Int,
    val blocked: Int,
    val focusMinutes: Int
)

class PrefsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("focusguard_prefs_v2", Context.MODE_PRIVATE)

    private fun dateKey(offsetDays: Int = 0): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    private fun dayLabel(offsetDays: Int = 0): String {
        val cal = Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, offsetDays)
        return SimpleDateFormat("EEE", Locale.US).format(cal.time)
    }

    var isStudyModeActive: Boolean
        get() = prefs.getBoolean("study_mode", false)
        set(value) = prefs.edit().putBoolean("study_mode", value).apply()

    var blockShortsReels: Boolean
        get() = prefs.getBoolean("block_shorts_reels", false)
        set(value) = prefs.edit().putBoolean("block_shorts_reels", value).apply()

    var dynamicIslandEnabled: Boolean
        get() = prefs.getBoolean("dynamic_island_enabled", true)
        set(value) = prefs.edit().putBoolean("dynamic_island_enabled", value).apply()

    var dailyReelLimit: Int
        get() = prefs.getInt("daily_reel_limit", 20) // 0 = unlimited
        set(value) = prefs.edit().putInt("daily_reel_limit", value).apply()

    var autoBlockAtLimit: Boolean
        get() = prefs.getBoolean("auto_block_at_limit", true)
        set(value) = prefs.edit().putBoolean("auto_block_at_limit", value).apply()

    var autoStudyOnTimer: Boolean
        get() = prefs.getBoolean("auto_study_on_timer", true)
        set(value) = prefs.edit().putBoolean("auto_study_on_timer", value).apply()

    var blockedApps: Set<String>
        get() = prefs.getStringSet(
            "blocked_apps",
            setOf(
                "com.instagram.android",
                "com.google.android.youtube",
                "com.snapchat.android",
                "com.facebook.katana",
                "com.twitter.android",
                "com.zhiliaoapp.musically"
            )
        )?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("blocked_apps", value.toSet()).apply()

    fun getTodayShortsCount(): Int = prefs.getInt("shorts_${dateKey()}", 0)

    fun incrementShortsCount(): Int {
        val key = "shorts_${dateKey()}"
        val updated = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, updated).apply()
        return updated
    }

    fun getTodayReelsCount(): Int = prefs.getInt("reels_${dateKey()}", 0)

    fun incrementReelsCount(): Int {
        val key = "reels_${dateKey()}"
        val updated = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, updated).apply()
        return updated
    }

    fun getTodayTotalShortVideos(): Int = getTodayShortsCount() + getTodayReelsCount()

    fun getBlockedAttemptsToday(): Int = prefs.getInt("blocked_${dateKey()}", 0)

    fun incrementBlockedAttempts(): Int {
        val key = "blocked_${dateKey()}"
        val updated = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, updated).apply()
        return updated
    }

    fun getTotalFocusMinutesToday(): Int = prefs.getInt("focus_min_${dateKey()}", 0)

    fun addFocusMinutes(minutes: Int) {
        val key = "focus_min_${dateKey()}"
        val sessionsKey = "focus_sessions_${dateKey()}"
        prefs.edit()
            .putInt(key, prefs.getInt(key, 0) + minutes)
            .putInt(sessionsKey, prefs.getInt(sessionsKey, 0) + 1)
            .apply()
    }

    fun getCompletedSessionsToday(): Int = prefs.getInt("focus_sessions_${dateKey()}", 0)

    fun getLast7DaysStats(): List<DailyStat> {
        val list = mutableListOf<DailyStat>()
        for (offset in -6..0) {
            val k = dateKey(offset)
            list.add(
                DailyStat(
                    dayLabel = if (offset == 0) "Today" else dayLabel(offset),
                    shorts = prefs.getInt("shorts_$k", 0),
                    reels = prefs.getInt("reels_$k", 0),
                    blocked = prefs.getInt("blocked_$k", 0),
                    focusMinutes = prefs.getInt("focus_min_$k", 0)
                )
            )
        }
        return list
    }

    fun resetTodayCounts() {
        val k = dateKey()
        prefs.edit()
            .putInt("shorts_$k", 0)
            .putInt("reels_$k", 0)
            .putInt("blocked_$k", 0)
            .apply()
    }
}
