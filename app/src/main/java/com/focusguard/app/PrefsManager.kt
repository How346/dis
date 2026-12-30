package com.focusguard.app

import android.content.Context
import android.content.SharedPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class DailyStat(
    val dateKey: String,
    val dayLabel: String,
    val shorts: Int,
    val reels: Int,
    val scrollSeconds: Int,
    val blocked: Int,
    val focusMinutes: Int
)

data class StudySchedule(
    val id: String,
    val title: String,
    val startHour: Int,
    val startMin: Int,
    val endHour: Int,
    val endMin: Int,
    val enabled: Boolean
)

class PrefsManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("focusguard_prefs_v7", Context.MODE_PRIVATE)

    companion object {
        val DEFAULT_STUDY_KEYWORDS = setOf(
            "physics", "chemistry", "biology", "math", "maths", "mathematics",
            "ncert", "neet", "jee", "lecture", "chapter", "one shot", "oneshot",
            "revision", "derivation", "formula", "organic", "inorganic", "calculus",
            "algebra", "trigonometry", "botany", "zoology", "genetics", "anatomy",
            "coding", "programming", "python", "kotlin", "java", "c++", "algorithm",
            "upsc", "ssc", "exam", "study", "tutorial", "course", "class 10",
            "class 11", "class 12", "solution", "pyq", "mock test", "numerical",
            "physics wallah", "pw", "unacademy", "vedantu", "khan academy", "aakash",
            "allen", "apna college", "codewithharry", "history", "geography",
            "economics", "english", "grammar", "science", "explained", "notes",
            "concept", "learn", "education", "board exam", "cbse"
        )

        val DISTRACTION_KEYWORDS = setOf(
            "prank", "roast", "vlog", "daily vlog", "comedy", "standup", "stand up",
            "meme", "memes", "funny", "reaction", "gaming", "gameplay", "bgmi",
            "free fire", "pubg", "gta", "minecraft", "trailer", "official trailer",
            "full movie", "music video", "official video", "gossip", "controversy",
            "challenge", "unboxing", "haul", "try not to laugh", "shorts", "reels"
        )

        val STUDY_SUBJECTS = listOf("Physics", "Chemistry", "Biology", "Maths", "Coding", "General")
    }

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

    // Core Protection Toggles
    var isStudyModeActive: Boolean
        get() = prefs.getBoolean("study_mode", false)
        set(value) = prefs.edit().putBoolean("study_mode", value).apply()

    var blockShortsReels: Boolean
        get() = prefs.getBoolean("block_shorts_reels", false)
        set(value) = prefs.edit().putBoolean("block_shorts_reels", value).apply()

    var dynamicIslandEnabled: Boolean
        get() = prefs.getBoolean("dynamic_island_enabled", true)
        set(value) = prefs.edit().putBoolean("dynamic_island_enabled", value).apply()

    var islandTopOffsetDp: Int
        get() = prefs.getInt("island_top_offset_dp", 8)
        set(value) = prefs.edit().putInt("island_top_offset_dp", value.coerceIn(0, 64)).apply()

    var mindfulNudgeInterval: Int
        get() = prefs.getInt("mindful_nudge_interval", 10)
        set(value) = prefs.edit().putInt("mindful_nudge_interval", value).apply()

    var dailyReelLimit: Int
        get() = prefs.getInt("daily_reel_limit", 20)
        set(value) = prefs.edit().putInt("daily_reel_limit", value.coerceIn(0, 100)).apply()

    var autoBlockAtLimit: Boolean
        get() = prefs.getBoolean("auto_block_at_limit", true)
        set(value) = prefs.edit().putBoolean("auto_block_at_limit", value).apply()

    var autoStudyOnTimer: Boolean
        get() = prefs.getBoolean("auto_study_on_timer", true)
        set(value) = prefs.edit().putBoolean("auto_study_on_timer", value).apply()

    var dailyFocusGoalMinutes: Int
        get() = prefs.getInt("daily_focus_goal_min", 60)
        set(value) = prefs.edit().putInt("daily_focus_goal_min", value.coerceIn(15, 240)).apply()

    // YouTube Only For Study Settings
    var youtubeStudyMode: Boolean
        get() = prefs.getBoolean("yt_study_mode", false)
        set(value) = prefs.edit().putBoolean("yt_study_mode", value).apply()

    var studyTubeHideFeed: Boolean
        get() = prefs.getBoolean("st_hide_feed", true)
        set(value) = prefs.edit().putBoolean("st_hide_feed", value).apply()

    var studyTubeHideComments: Boolean
        get() = prefs.getBoolean("st_hide_comments", true)
        set(value) = prefs.edit().putBoolean("st_hide_comments", value).apply()

    var customStudyKeywords: Set<String>
        get() = prefs.getStringSet("custom_study_keywords", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("custom_study_keywords", value.toSet()).apply()

    fun addCustomStudyKeyword(keyword: String) {
        val clean = keyword.trim().lowercase(Locale.US)
        if (clean.length < 2) return
        val updated = customStudyKeywords.toMutableSet()
        updated.add(clean)
        customStudyKeywords = updated
    }

    fun removeCustomStudyKeyword(keyword: String) {
        val updated = customStudyKeywords.toMutableSet()
        updated.remove(keyword)
        customStudyKeywords = updated
    }

    fun getAllStudyKeywords(): Set<String> {
        return DEFAULT_STUDY_KEYWORDS + customStudyKeywords
    }

    fun setYoutubeVideoTempPass(untilMs: Long) {
        prefs.edit().putLong("yt_temp_pass_until", untilMs).apply()
    }

    fun isYoutubeTempPassActive(): Boolean {
        return System.currentTimeMillis() < prefs.getLong("yt_temp_pass_until", 0L)
    }

    // Regain-style Mindful Pause Apps (5s breathing check before opening)
    var mindfulPauseApps: Set<String>
        get() = prefs.getStringSet("mindful_pause_apps", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("mindful_pause_apps", value.toSet()).apply()

    fun setMindfulPassUntil(packageName: String, untilMs: Long) {
        prefs.edit().putLong("mindful_pass_$packageName", untilMs).apply()
    }

    fun isMindfulPassActive(packageName: String): Boolean {
        return System.currentTimeMillis() < prefs.getLong("mindful_pass_$packageName", 0L)
    }

    // Study Schedules (Morning / Evening / Sleep)
    var morningScheduleEnabled: Boolean
        get() = prefs.getBoolean("sched_morning", false)
        set(value) = prefs.edit().putBoolean("sched_morning", value).apply()

    var eveningScheduleEnabled: Boolean
        get() = prefs.getBoolean("sched_evening", false)
        set(value) = prefs.edit().putBoolean("sched_evening", value).apply()

    var sleepScheduleEnabled: Boolean
        get() = prefs.getBoolean("sched_sleep", false)
        set(value) = prefs.edit().putBoolean("sched_sleep", value).apply()

    fun getStudySchedules(): List<StudySchedule> {
        return listOf(
            StudySchedule("morning", "Morning Deep Study", 6, 0, 9, 0, morningScheduleEnabled),
            StudySchedule("evening", "Evening Study Block", 17, 0, 21, 0, eveningScheduleEnabled),
            StudySchedule("sleep", "Bedtime Sleep Shield", 23, 0, 6, 0, sleepScheduleEnabled)
        )
    }

    fun isAnyScheduleActiveNow(): StudySchedule? {
        val cal = Calendar.getInstance()
        val nowMins = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        for (s in getStudySchedules()) {
            if (!s.enabled) continue
            val start = s.startHour * 60 + s.startMin
            val end = s.endHour * 60 + s.endMin
            val active = if (start < end) {
                nowMins in start until end
            } else {
                // Overnight schedule (e.g. 23:00 to 06:00)
                nowMins >= start || nowMins < end
            }
            if (active) return s
        }
        return null
    }

    fun isEffectiveStudyModeActive(): Boolean {
        return isStudyModeActive || isAnyScheduleActiveNow() != null
    }

    // Focus Timer & Subject Tag Persistence
    var timerRunning: Boolean
        get() = prefs.getBoolean("timer_running", false)
        set(value) = prefs.edit().putBoolean("timer_running", value).apply()

    var timerEndTimeMs: Long
        get() = prefs.getLong("timer_end_time_ms", 0L)
        set(value) = prefs.edit().putLong("timer_end_time_ms", value).apply()

    var timerPresetMinutes: Int
        get() = prefs.getInt("timer_preset_min", 25)
        set(value) = prefs.edit().putInt("timer_preset_min", value).apply()

    var timerRemainingSecPaused: Int
        get() = prefs.getInt("timer_paused_sec", 25 * 60)
        set(value) = prefs.edit().putInt("timer_paused_sec", value).apply()

    var selectedSubject: String
        get() = prefs.getString("selected_subject", "Physics") ?: "Physics"
        set(value) = prefs.edit().putString("selected_subject", value).apply()

    // Strict Blocked Apps
    var blockedAppsInitialized: Boolean
        get() = prefs.getBoolean("blocked_apps_init", false)
        set(value) = prefs.edit().putBoolean("blocked_apps_init", value).apply()

    var blockedApps: Set<String>
        get() = prefs.getStringSet("blocked_apps", emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit().putStringSet("blocked_apps", value.toSet()).apply()

    fun ensureDefaultBlockedApps(installedPackages: Set<String>) {
        if (!blockedAppsInitialized) {
            val defaults = setOf(
                "com.instagram.android",
                "com.snapchat.android",
                "com.facebook.katana",
                "com.twitter.android",
                "com.zhiliaoapp.musically"
            ).intersect(installedPackages)
            blockedApps = defaults
            // Also enable Mindful Pause by default on Instagram if installed
            if (installedPackages.contains("com.instagram.android")) {
                mindfulPauseApps = setOf("com.instagram.android")
            }
            blockedAppsInitialized = true
        } else {
            val cleaned = blockedApps.intersect(installedPackages)
            if (cleaned.size != blockedApps.size) blockedApps = cleaned
            val cleanedPause = mindfulPauseApps.intersect(installedPackages)
            if (cleanedPause.size != mindfulPauseApps.size) mindfulPauseApps = cleanedPause
        }
    }

    // Per-App Daily Time Limits
    fun getAppDailyLimitMinutes(packageName: String): Int = prefs.getInt("app_limit_$packageName", 0)

    fun setAppDailyLimitMinutes(packageName: String, minutes: Int) {
        if (minutes <= 0) prefs.edit().remove("app_limit_$packageName").apply()
        else prefs.edit().putInt("app_limit_$packageName", minutes).apply()
    }

    fun getAllLimitedApps(): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        for ((k, v) in prefs.all) {
            if (k.startsWith("app_limit_") && v is Int && v > 0) {
                result[k.removePrefix("app_limit_")] = v
            }
        }
        return result
    }

    fun setAppSnoozeUntil(packageName: String, untilMs: Long) {
        prefs.edit().putLong("app_snooze_$packageName", untilMs).apply()
    }

    fun isAppSnoozed(packageName: String): Boolean {
        return System.currentTimeMillis() < prefs.getLong("app_snooze_$packageName", 0L)
    }

    // Daily Counters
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

    fun getTodayScrollSeconds(): Int = prefs.getInt("scroll_sec_${dateKey()}", 0)

    fun addScrollSeconds(deltaSec: Int): Int {
        if (deltaSec <= 0) return getTodayScrollSeconds()
        val key = "scroll_sec_${dateKey()}"
        val updated = prefs.getInt(key, 0) + deltaSec
        prefs.edit().putInt(key, updated).apply()
        return updated
    }

    fun getBlockedAttemptsToday(): Int = prefs.getInt("blocked_${dateKey()}", 0)

    fun incrementBlockedAttempts(): Int {
        val key = "blocked_${dateKey()}"
        val updated = prefs.getInt(key, 0) + 1
        prefs.edit().putInt(key, updated).apply()
        return updated
    }

    fun getTotalFocusMinutesToday(): Int = prefs.getInt("focus_min_${dateKey()}", 0)

    fun addFocusMinutes(minutes: Int, subject: String = selectedSubject) {
        val k = dateKey()
        val key = "focus_min_$k"
        val sessionsKey = "focus_sessions_$k"
        val subKey = "subject_min_${k}_$subject"
        prefs.edit()
            .putInt(key, prefs.getInt(key, 0) + minutes)
            .putInt(sessionsKey, prefs.getInt(sessionsKey, 0) + 1)
            .putInt(subKey, prefs.getInt(subKey, 0) + minutes)
            .apply()
    }

    fun getTodaySubjectMinutes(): Map<String, Int> {
        val k = dateKey()
        val map = mutableMapOf<String, Int>()
        for (sub in STUDY_SUBJECTS) {
            val mins = prefs.getInt("subject_min_${k}_$sub", 0)
            if (mins > 0) map[sub] = mins
        }
        return map
    }

    fun getCompletedSessionsToday(): Int = prefs.getInt("focus_sessions_${dateKey()}", 0)

    fun getFocusStreakDays(): Int {
        var streak = 0
        val startOffset = if (getTotalFocusMinutesToday() > 0) 0 else -1
        for (i in 0 until 60) {
            val k = dateKey(startOffset - i)
            if (prefs.getInt("focus_min_$k", 0) > 0) streak++ else break
        }
        return streak
    }

    fun calculateFocusScore(): Int {
        var score = 75
        val focusMin = getTotalFocusMinutesToday()
        val totalShortsReels = getTodayTotalShortVideos()
        val limit = dailyReelLimit

        score += (focusMin / 2).coerceAtMost(25)

        if (limit > 0) {
            val ratio = totalShortsReels.toFloat() / limit.toFloat()
            if (ratio > 1f) {
                score -= (25 + ((totalShortsReels - limit) * 2)).coerceAtMost(60)
            } else {
                score -= (ratio * 22f).toInt()
            }
        } else {
            score -= (totalShortsReels / 2).coerceAtMost(45)
        }

        return score.coerceIn(10, 100)
    }

    fun getLast7DaysStats(): List<DailyStat> {
        val list = mutableListOf<DailyStat>()
        for (offset in -6..0) {
            val k = dateKey(offset)
            list.add(
                DailyStat(
                    dateKey = k,
                    dayLabel = if (offset == 0) "Today" else dayLabel(offset),
                    shorts = prefs.getInt("shorts_$k", 0),
                    reels = prefs.getInt("reels_$k", 0),
                    scrollSeconds = prefs.getInt("scroll_sec_$k", 0),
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
            .putInt("scroll_sec_$k", 0)
            .putInt("blocked_$k", 0)
            .apply()
    }
}
