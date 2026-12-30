package com.focusguard.app

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.TextUtils
import android.view.accessibility.AccessibilityManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.School
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import java.util.Calendar
import java.util.Locale

private val BgDeep = Color(0xFF05060B)
private val SurfaceGlass = Color(0xFF0E121D)
private val SurfaceElevated = Color(0xFF161D2E)
private val BorderHairline = Color(0xFF202A3E)
private val TextPrimary = Color(0xFFF8FAFC)
private val TextSecondary = Color(0xFF94A3B8)
private val TextMuted = Color(0xFF64748B)
private val Emerald = Color(0xFF10B981)
private val Cyan = Color(0xFF06B6D4)
private val Indigo = Color(0xFF6366F1)
private val Violet = Color(0xFF8B5CF6)
private val Rose = Color(0xFFF43F5E)
private val Magenta = Color(0xFFD946EF)
private val Amber = Color(0xFFF59E0B)

private val SocialPackages = setOf(
    "com.instagram.android",
    "com.google.android.youtube",
    "com.snapchat.android",
    "com.facebook.katana",
    "com.twitter.android",
    "com.reddit.frontpage",
    "com.zhiliaoapp.musically"
)

data class AppItem(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap?
)

enum class NavTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Default.Home),
    STUDY("StudyYT", Icons.Default.School),
    FOCUS("Focus", Icons.Default.Timer),
    SHIELD("Shield", Icons.Default.Shield),
    STATS("Stats", Icons.Default.BarChart)
}

enum class ProtectionPreset(val label: String, val desc: String) {
    TRACK("Track", "Auto-shows Dynamic Island & counts Shorts/Reels"),
    LIMIT("Limit", "Tracks live & auto-blocks at daily quota"),
    STRICT("Strict", "Locks distracting apps & blocks all Shorts/Reels")
}

class MainActivity : ComponentActivity() {

    companion object {
        @Volatile
        var isForeground: Boolean = false
    }

    override fun onResume() {
        super.onResume()
        isForeground = true
    }

    override fun onPause() {
        super.onPause()
        isForeground = false
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Emerald,
                    secondary = Indigo,
                    background = BgDeep,
                    surface = SurfaceGlass,
                    onPrimary = Color(0xFF042616),
                    onBackground = TextPrimary,
                    onSurface = TextPrimary
                )
            ) {
                Surface(modifier = Modifier.fillMaxSize(), color = BgDeep) {
                    FocusGuardApp()
                }
            }
        }
    }
}

fun greetingText(): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    return when (hour) {
        in 5..11 -> "Good Morning"
        in 12..16 -> "Good Afternoon"
        in 17..21 -> "Good Evening"
        else -> "Late Night Study"
    }
}

fun formatDurationMinSec(seconds: Int): String {
    val m = seconds / 60
    val s = seconds % 60
    return if (m > 0) "${m}m ${s}s" else "${s}s"
}

fun formatScheduleTime(h: Int, m: Int): String {
    val ampm = if (h >= 12) "PM" else "AM"
    val h12 = when {
        h == 0 -> 12
        h > 12 -> h - 12
        else -> h
    }
    return String.format(Locale.US, "%d:%02d %s", h12, m, ampm)
}

fun isAccessibilityEnabled(context: Context): Boolean {
    if (FocusAccessibilityService.isServiceRunning) return true

    try {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        val enabledList = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        for (info in enabledList) {
            val svcInfo = info.resolveInfo?.serviceInfo
            if (svcInfo != null &&
                svcInfo.packageName == context.packageName &&
                svcInfo.name.contains("FocusAccessibilityService")
            ) {
                return true
            }
        }
    } catch (_: Exception) {
    }

    val comp = ComponentName(context, FocusAccessibilityService::class.java)
    val fullName = comp.flattenToString()
    val shortName = comp.flattenToShortString()
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
    ) ?: return false

    val splitter = TextUtils.SimpleStringSplitter(':')
    splitter.setString(enabledServices)
    while (splitter.hasNext()) {
        val entry = splitter.next()
        if (entry.equals(fullName, ignoreCase = true) ||
            entry.equals(shortName, ignoreCase = true) ||
            (entry.contains(context.packageName, ignoreCase = true) &&
                entry.contains("FocusAccessibilityService", ignoreCase = true))
        ) {
            return true
        }
    }
    return false
}

fun getInstalledApps(context: Context): List<AppItem> {
    val pm = context.packageManager
    val packages = pm.getInstalledApplications(0)
    return packages
        .filter { app ->
            val isSystem = (app.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val isUpdatedSystem = (app.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0
            (!isSystem || isUpdatedSystem) && app.packageName != context.packageName
        }
        .map { app ->
            val iconBitmap = try {
                pm.getApplicationIcon(app).toBitmap(width = 80, height = 80).asImageBitmap()
            } catch (_: Exception) {
                null
            }
            AppItem(
                packageName = app.packageName,
                label = pm.getApplicationLabel(app).toString(),
                icon = iconBitmap
            )
        }
        .sortedBy { it.label.lowercase(Locale.getDefault()) }
}

@Composable
fun FocusGuardApp() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val prefs = remember { PrefsManager(context) }
    val previewIsland = remember { DynamicIslandOverlay(context) }
    val soundPlayer = remember { FocusSoundPlayer() }

    DisposableEffect(Unit) {
        onDispose { soundPlayer.stop() }
    }

    val installedApps = remember {
        val list = getInstalledApps(context)
        prefs.ensureDefaultBlockedApps(list.map { it.packageName }.toSet())
        list
    }
    val appLabelMap = remember(installedApps) {
        installedApps.associate { it.packageName to it.label }
    }

    var currentTab by remember { mutableStateOf(NavTab.HOME) }

    var serviceEnabled by remember { mutableStateOf(isAccessibilityEnabled(context)) }
    var overlayEnabled by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    var usageEnabled by remember { mutableStateOf(UsageStatsHelper.hasUsageStatsPermission(context)) }

    var studyMode by remember { mutableStateOf(prefs.isStudyModeActive) }
    var blockShortsReels by remember { mutableStateOf(prefs.blockShortsReels) }
    var dynamicIslandOn by remember { mutableStateOf(prefs.dynamicIslandEnabled) }
    var islandOffsetDp by remember { mutableStateOf(prefs.islandTopOffsetDp) }
    var mindfulNudge by remember { mutableStateOf(prefs.mindfulNudgeInterval) }
    var dailyLimit by remember { mutableStateOf(prefs.dailyReelLimit) }
    var autoBlockAtLimit by remember { mutableStateOf(prefs.autoBlockAtLimit) }
    var autoStudyOnTimer by remember { mutableStateOf(prefs.autoStudyOnTimer) }
    var dailyFocusGoal by remember { mutableStateOf(prefs.dailyFocusGoalMinutes) }

    // YouTube Study Mode state
    var ytStudyMode by remember { mutableStateOf(prefs.youtubeStudyMode) }
    var stHideFeed by remember { mutableStateOf(prefs.studyTubeHideFeed) }
    var stHideComments by remember { mutableStateOf(prefs.studyTubeHideComments) }
    var customKeywords by remember { mutableStateOf(prefs.customStudyKeywords) }

    // Shield state (Strict + Mindful Pause + Limits + Schedules)
    var blockedApps by remember { mutableStateOf(prefs.blockedApps) }
    var mindfulPauseApps by remember { mutableStateOf(prefs.mindfulPauseApps) }
    var limitedAppsMap by remember { mutableStateOf(prefs.getAllLimitedApps()) }
    var todayUsageMap by remember { mutableStateOf(UsageStatsHelper.getTodayUsageMinutesMap(context)) }
    var schedules by remember { mutableStateOf(prefs.getStudySchedules()) }

    // Metrics
    var shortsCount by remember { mutableStateOf(prefs.getTodayShortsCount()) }
    var reelsCount by remember { mutableStateOf(prefs.getTodayReelsCount()) }
    var scrollSecondsToday by remember { mutableStateOf(prefs.getTodayScrollSeconds()) }
    var blockedAttempts by remember { mutableStateOf(prefs.getBlockedAttemptsToday()) }
    var focusMinutesToday by remember { mutableStateOf(prefs.getTotalFocusMinutesToday()) }
    var sessionsToday by remember { mutableStateOf(prefs.getCompletedSessionsToday()) }
    var focusStreak by remember { mutableStateOf(prefs.getFocusStreakDays()) }
    var focusScore by remember { mutableStateOf(prefs.calculateFocusScore()) }
    var subjectMinutesToday by remember { mutableStateOf(prefs.getTodaySubjectMinutes()) }
    var weeklyStats by remember { mutableStateOf(prefs.getLast7DaysStats()) }

    // Focus Timer & Soundscape
    var selectedPresetMin by remember { mutableStateOf(prefs.timerPresetMinutes) }
    var selectedSubject by remember { mutableStateOf(prefs.selectedSubject) }
    var soundscapeMode by remember { mutableStateOf(SoundscapeMode.OFF) }
    var timerRunning by remember { mutableStateOf(prefs.timerRunning) }
    var secondsLeft by remember {
        mutableStateOf(
            if (prefs.timerRunning) {
                ((prefs.timerEndTimeMs - System.currentTimeMillis()) / 1000L).toInt().coerceAtLeast(0)
            } else {
                prefs.timerRemainingSecPaused
            }
        )
    }

    fun refreshAllState(refreshUsage: Boolean = false) {
        serviceEnabled = isAccessibilityEnabled(context)
        overlayEnabled = Settings.canDrawOverlays(context)
        usageEnabled = UsageStatsHelper.hasUsageStatsPermission(context)
        studyMode = prefs.isStudyModeActive
        blockShortsReels = prefs.blockShortsReels
        ytStudyMode = prefs.youtubeStudyMode
        shortsCount = prefs.getTodayShortsCount()
        reelsCount = prefs.getTodayReelsCount()
        scrollSecondsToday = prefs.getTodayScrollSeconds()
        blockedAttempts = prefs.getBlockedAttemptsToday()
        focusMinutesToday = prefs.getTotalFocusMinutesToday()
        sessionsToday = prefs.getCompletedSessionsToday()
        focusStreak = prefs.getFocusStreakDays()
        focusScore = prefs.calculateFocusScore()
        subjectMinutesToday = prefs.getTodaySubjectMinutes()
        weeklyStats = prefs.getLast7DaysStats()
        limitedAppsMap = prefs.getAllLimitedApps()
        schedules = prefs.getStudySchedules()

        if (refreshUsage && usageEnabled) {
            todayUsageMap = UsageStatsHelper.getTodayUsageMinutesMap(context)
        }

        if (prefs.timerRunning) {
            val remaining = ((prefs.timerEndTimeMs - System.currentTimeMillis()) / 1000L).toInt()
            if (remaining <= 0) {
                prefs.timerRunning = false
                timerRunning = false
                secondsLeft = prefs.timerPresetMinutes * 60
                prefs.timerRemainingSecPaused = secondsLeft
                prefs.addFocusMinutes(prefs.timerPresetMinutes, prefs.selectedSubject)
                focusMinutesToday = prefs.getTotalFocusMinutesToday()
                sessionsToday = prefs.getCompletedSessionsToday()
                focusStreak = prefs.getFocusStreakDays()
                focusScore = prefs.calculateFocusScore()
                subjectMinutesToday = prefs.getTodaySubjectMinutes()
                weeklyStats = prefs.getLast7DaysStats()
            } else {
                secondsLeft = remaining
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshAllState(refreshUsage = true)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        var tick = 0
        while (true) {
            refreshAllState(refreshUsage = tick % 6 == 0)
            tick++
            delay(1500L)
        }
    }

    LaunchedEffect(timerRunning) {
        while (timerRunning) {
            val remaining = ((prefs.timerEndTimeMs - System.currentTimeMillis()) / 1000L).toInt()
            if (remaining <= 0) {
                timerRunning = false
                prefs.timerRunning = false
                soundPlayer.stop()
                soundscapeMode = SoundscapeMode.OFF
                secondsLeft = selectedPresetMin * 60
                prefs.timerRemainingSecPaused = secondsLeft
                prefs.addFocusMinutes(selectedPresetMin, selectedSubject)
                refreshAllState(refreshUsage = false)
                if (overlayEnabled && dynamicIslandOn) {
                    previewIsland.showAlert("$selectedSubject Done! +${selectedPresetMin}m", "#10B981", 3200L)
                }
                break
            } else {
                secondsLeft = remaining
            }
            delay(500L)
        }
    }

    val activePreset = when {
        studyMode || blockShortsReels -> ProtectionPreset.STRICT
        dailyLimit > 0 && autoBlockAtLimit -> ProtectionPreset.LIMIT
        else -> ProtectionPreset.TRACK
    }

    val ambientColor by animateColorAsState(
        targetValue = when {
            studyMode -> Emerald.copy(alpha = 0.16f)
            ytStudyMode -> Violet.copy(alpha = 0.16f)
            dailyLimit > 0 && (shortsCount + reelsCount) >= dailyLimit -> Rose.copy(alpha = 0.15f)
            else -> Indigo.copy(alpha = 0.14f)
        },
        animationSpec = tween(550),
        label = "ambient"
    )

    Scaffold(
        containerColor = BgDeep,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF070910))
                    .padding(horizontal = 12.dp, vertical = 9.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurfaceGlass)
                        .border(1.dp, BorderHairline, RoundedCornerShape(22.dp))
                        .padding(horizontal = 4.dp, vertical = 5.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NavTab.entries.forEach { tab ->
                        val selected = currentTab == tab
                        val itemBg by animateColorAsState(
                            targetValue = if (selected) Emerald.copy(alpha = 0.16f) else Color.Transparent,
                            animationSpec = tween(220),
                            label = "navBg"
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(15.dp))
                                .background(itemBg)
                                .clickable { currentTab = tab }
                                .padding(horizontal = if (selected) 12.dp else 9.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) Emerald else TextMuted,
                                modifier = Modifier.size(20.dp)
                            )
                            if (selected) {
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = tab.label,
                                    color = Emerald,
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(colors = listOf(ambientColor, BgDeep, BgDeep)))
                .padding(innerPadding)
        ) {
            when (currentTab) {
                NavTab.HOME -> HomeTab(
                    serviceEnabled = serviceEnabled,
                    overlayEnabled = overlayEnabled,
                    usageEnabled = usageEnabled,
                    activePreset = activePreset,
                    studyMode = studyMode,
                    ytStudyMode = ytStudyMode,
                    blockShortsReels = blockShortsReels,
                    dynamicIslandOn = dynamicIslandOn,
                    islandOffsetDp = islandOffsetDp,
                    mindfulNudge = mindfulNudge,
                    dailyLimit = dailyLimit,
                    autoBlockAtLimit = autoBlockAtLimit,
                    shortsCount = shortsCount,
                    reelsCount = reelsCount,
                    scrollSecondsToday = scrollSecondsToday,
                    focusMinutesToday = focusMinutesToday,
                    focusStreak = focusStreak,
                    focusScore = focusScore,
                    onOpenStudyTube = { currentTab = NavTab.STUDY },
                    onRequestAccessibility = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    },
                    onRequestOverlay = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}")
                        )
                        context.startActivity(intent)
                    },
                    onRequestUsage = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onSelectPreset = { preset ->
                        when (preset) {
                            ProtectionPreset.TRACK -> {
                                studyMode = false
                                blockShortsReels = false
                                autoBlockAtLimit = false
                                prefs.isStudyModeActive = false
                                prefs.blockShortsReels = false
                                prefs.autoBlockAtLimit = false
                            }
                            ProtectionPreset.LIMIT -> {
                                studyMode = false
                                blockShortsReels = false
                                if (dailyLimit == 0) {
                                    dailyLimit = 20
                                    prefs.dailyReelLimit = 20
                                }
                                autoBlockAtLimit = true
                                prefs.isStudyModeActive = false
                                prefs.blockShortsReels = false
                                prefs.autoBlockAtLimit = true
                            }
                            ProtectionPreset.STRICT -> {
                                studyMode = true
                                prefs.isStudyModeActive = true
                            }
                        }
                    },
                    onToggleStudyMode = {
                        studyMode = it
                        prefs.isStudyModeActive = it
                    },
                    onToggleYtStudyMode = {
                        ytStudyMode = it
                        prefs.youtubeStudyMode = it
                    },
                    onToggleBlockShorts = {
                        blockShortsReels = it
                        prefs.blockShortsReels = it
                    },
                    onToggleDynamicIsland = {
                        dynamicIslandOn = it
                        prefs.dynamicIslandEnabled = it
                    },
                    onChangeIslandOffset = { offset ->
                        islandOffsetDp = offset
                        prefs.islandTopOffsetDp = offset
                    },
                    onCycleMindfulNudge = {
                        val next = when (mindfulNudge) {
                            0 -> 5
                            5 -> 10
                            10 -> 15
                            else -> 0
                        }
                        mindfulNudge = next
                        prefs.mindfulNudgeInterval = next
                    },
                    onChangeDailyLimit = {
                        dailyLimit = it
                        prefs.dailyReelLimit = it
                        focusScore = prefs.calculateFocusScore()
                    },
                    onToggleAutoBlockLimit = {
                        autoBlockAtLimit = it
                        prefs.autoBlockAtLimit = it
                    },
                    onTestIsland = {
                        if (overlayEnabled) {
                            previewIsland.showCounter(
                                platform = "Reels",
                                platformCount = maxOf(reelsCount, 3),
                                totalCount = maxOf(shortsCount + reelsCount, 5),
                                dailyLimit = dailyLimit,
                                todayScrollSeconds = maxOf(scrollSecondsToday, 145),
                                accentColorHex = "#D946EF",
                                animateIncrement = true,
                                autoHideAfterMs = 4500L
                            )
                        } else {
                            val intent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            context.startActivity(intent)
                        }
                    }
                )

                NavTab.STUDY -> StudyTubeScreen(
                    youtubeStudyMode = ytStudyMode,
                    hideFeed = stHideFeed,
                    hideComments = stHideComments,
                    customKeywords = customKeywords,
                    onToggleYoutubeStudyMode = {
                        ytStudyMode = it
                        prefs.youtubeStudyMode = it
                    },
                    onToggleHideFeed = {
                        stHideFeed = it
                        prefs.studyTubeHideFeed = it
                    },
                    onToggleHideComments = {
                        stHideComments = it
                        prefs.studyTubeHideComments = it
                    },
                    onAddKeyword = { kw ->
                        prefs.addCustomStudyKeyword(kw)
                        customKeywords = prefs.customStudyKeywords
                    },
                    onRemoveKeyword = { kw ->
                        prefs.removeCustomStudyKeyword(kw)
                        customKeywords = prefs.customStudyKeywords
                    }
                )

                NavTab.FOCUS -> FocusTab(
                    selectedPresetMin = selectedPresetMin,
                    selectedSubject = selectedSubject,
                    soundscapeMode = soundscapeMode,
                    secondsLeft = secondsLeft,
                    timerRunning = timerRunning,
                    autoStudyOnTimer = autoStudyOnTimer,
                    focusMinutesToday = focusMinutesToday,
                    dailyFocusGoal = dailyFocusGoal,
                    sessionsToday = sessionsToday,
                    focusStreak = focusStreak,
                    onSelectPreset = { mins ->
                        timerRunning = false
                        prefs.timerRunning = false
                        selectedPresetMin = mins
                        prefs.timerPresetMinutes = mins
                        secondsLeft = mins * 60
                        prefs.timerRemainingSecPaused = secondsLeft
                    },
                    onSelectSubject = { sub ->
                        selectedSubject = sub
                        prefs.selectedSubject = sub
                    },
                    onSelectSoundscape = { mode ->
                        soundscapeMode = mode
                        soundPlayer.start(mode)
                    },
                    onToggleRun = {
                        if (!timerRunning) {
                            val startSec = if (secondsLeft <= 0) selectedPresetMin * 60 else secondsLeft
                            prefs.timerEndTimeMs = System.currentTimeMillis() + (startSec * 1000L)
                            prefs.timerRunning = true
                            timerRunning = true
                            if (autoStudyOnTimer) {
                                studyMode = true
                                prefs.isStudyModeActive = true
                            }
                            if (soundscapeMode != SoundscapeMode.OFF) {
                                soundPlayer.start(soundscapeMode)
                            }
                        } else {
                            val remaining = ((prefs.timerEndTimeMs - System.currentTimeMillis()) / 1000L)
                                .toInt().coerceAtLeast(0)
                            secondsLeft = remaining
                            prefs.timerRemainingSecPaused = remaining
                            prefs.timerRunning = false
                            timerRunning = false
                            soundPlayer.stop()
                        }
                    },
                    onReset = {
                        timerRunning = false
                        prefs.timerRunning = false
                        soundPlayer.stop()
                        secondsLeft = selectedPresetMin * 60
                        prefs.timerRemainingSecPaused = secondsLeft
                    },
                    onToggleAutoStudy = {
                        autoStudyOnTimer = it
                        prefs.autoStudyOnTimer = it
                    },
                    onChangeDailyGoal = { goal ->
                        dailyFocusGoal = goal
                        prefs.dailyFocusGoalMinutes = goal
                    }
                )

                NavTab.SHIELD -> ShieldTab(
                    installedApps = installedApps,
                    blockedApps = blockedApps,
                    mindfulPauseApps = mindfulPauseApps,
                    limitedAppsMap = limitedAppsMap,
                    todayUsageMap = todayUsageMap,
                    schedules = schedules,
                    usageEnabled = usageEnabled,
                    onRequestUsage = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onToggleApp = { pkg ->
                        val updated = blockedApps.toMutableSet()
                        if (updated.contains(pkg)) updated.remove(pkg) else updated.add(pkg)
                        blockedApps = updated
                        prefs.blockedApps = updated
                    },
                    onToggleMindfulPause = { pkg ->
                        val updated = mindfulPauseApps.toMutableSet()
                        if (updated.contains(pkg)) updated.remove(pkg) else updated.add(pkg)
                        mindfulPauseApps = updated
                        prefs.mindfulPauseApps = updated
                    },
                    onSetAppLimit = { pkg, mins ->
                        prefs.setAppDailyLimitMinutes(pkg, mins)
                        limitedAppsMap = prefs.getAllLimitedApps()
                    },
                    onToggleSchedule = { id, enabled ->
                        when (id) {
                            "morning" -> prefs.morningScheduleEnabled = enabled
                            "evening" -> prefs.eveningScheduleEnabled = enabled
                            "sleep" -> prefs.sleepScheduleEnabled = enabled
                        }
                        schedules = prefs.getStudySchedules()
                    },
                    onToggleSocialPack = {
                        val installedSocials = installedApps
                            .map { it.packageName }
                            .filter { SocialPackages.contains(it) }
                            .toSet()
                        val allSocialBlocked = installedSocials.isNotEmpty() &&
                            installedSocials.all { blockedApps.contains(it) }
                        val updated = blockedApps.toMutableSet()
                        if (allSocialBlocked) updated.removeAll(installedSocials)
                        else updated.addAll(installedSocials)
                        blockedApps = updated
                        prefs.blockedApps = updated
                    }
                )

                NavTab.STATS -> StatsTab(
                    shortsCount = shortsCount,
                    reelsCount = reelsCount,
                    scrollSecondsToday = scrollSecondsToday,
                    blockedAttempts = blockedAttempts,
                    focusMinutesToday = focusMinutesToday,
                    focusStreak = focusStreak,
                    focusScore = focusScore,
                    subjectMinutesToday = subjectMinutesToday,
                    weeklyStats = weeklyStats,
                    topUsageApps = todayUsageMap.entries
                        .filter { it.key != context.packageName && it.value > 0 }
                        .sortedByDescending { it.value }
                        .take(5)
                        .map { (appLabelMap[it.key] ?: it.key) to it.value },
                    usageEnabled = usageEnabled,
                    onRequestUsage = {
                        context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onResetToday = {
                        prefs.resetTodayCounts()
                        refreshAllState(refreshUsage = true)
                    }
                )
            }
        }
    }
}

// Regain-Style Glowing Animated Focus Companion ("Lumi")
@Composable
fun FocusCompanionOrb(focusScore: Int, studyMode: Boolean, modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "lumi")
    val pulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(2200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )

    val coreColor = when {
        studyMode -> Emerald
        focusScore >= 75 -> Cyan
        focusScore >= 45 -> Amber
        else -> Rose
    }

    Canvas(modifier = modifier.size(64.dp)) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f

        // Outer breathing aura
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(coreColor.copy(alpha = 0.42f), Color.Transparent),
                center = center,
                radius = r * pulse
            ),
            radius = r * pulse,
            center = center
        )

        // Core glossy sphere
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = 0.85f), coreColor, Color(0xFF0E1424)),
                center = Offset(center.x - r * 0.18f, center.y - r * 0.18f),
                radius = r * 0.72f
            ),
            radius = r * 0.62f,
            center = center
        )

        // Expressive Lumi eyes
        val eyeY = center.y - r * 0.04f
        val eyeOffset = r * 0.2f
        val eyeRadius = r * 0.08f
        drawCircle(color = Color(0xFF05070C), radius = eyeRadius, center = Offset(center.x - eyeOffset, eyeY))
        drawCircle(color = Color(0xFF05070C), radius = eyeRadius, center = Offset(center.x + eyeOffset, eyeY))
    }
}

@Composable
fun HomeTab(
    serviceEnabled: Boolean,
    overlayEnabled: Boolean,
    usageEnabled: Boolean,
    activePreset: ProtectionPreset,
    studyMode: Boolean,
    ytStudyMode: Boolean,
    blockShortsReels: Boolean,
    dynamicIslandOn: Boolean,
    islandOffsetDp: Int,
    mindfulNudge: Int,
    dailyLimit: Int,
    autoBlockAtLimit: Boolean,
    shortsCount: Int,
    reelsCount: Int,
    scrollSecondsToday: Int,
    focusMinutesToday: Int,
    focusStreak: Int,
    focusScore: Int,
    onOpenStudyTube: () -> Unit,
    onRequestAccessibility: () -> Unit,
    onRequestOverlay: () -> Unit,
    onRequestUsage: () -> Unit,
    onSelectPreset: (ProtectionPreset) -> Unit,
    onToggleStudyMode: (Boolean) -> Unit,
    onToggleYtStudyMode: (Boolean) -> Unit,
    onToggleBlockShorts: (Boolean) -> Unit,
    onToggleDynamicIsland: (Boolean) -> Unit,
    onChangeIslandOffset: (Int) -> Unit,
    onCycleMindfulNudge: () -> Unit,
    onChangeDailyLimit: (Int) -> Unit,
    onToggleAutoBlockLimit: (Boolean) -> Unit,
    onTestIsland: () -> Unit
) {
    val totalWatched = shortsCount + reelsCount
    val limitProgress = if (dailyLimit > 0) (totalWatched.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(targetValue = limitProgress, animationSpec = tween(450), label = "limit")
    val readyCount = (if (serviceEnabled) 1 else 0) + (if (overlayEnabled) 1 else 0) + (if (usageEnabled) 1 else 0)

    val companionMessage = when {
        studyMode -> "Shield locked! Distractions stay out."
        ytStudyMode -> "YouTube Study Filter is guarding your focus."
        focusScore >= 80 -> "Strong discipline today! Keep going."
        dailyLimit > 0 && totalWatched >= dailyLimit -> "Quota hit - time to get back to books!"
        else -> "Stay intentional. Beat mindless scrolling."
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Luxury Header with Streak & Shield Status
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = greetingText().uppercase(Locale.getDefault()),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = TextMuted,
                        letterSpacing = 1.4.sp
                    )
                    Text(
                        text = "FocusGuard",
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        letterSpacing = (-0.8).sp
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(Amber.copy(alpha = 0.14f))
                            .border(1.dp, Amber.copy(alpha = 0.45f), RoundedCornerShape(50))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LocalFireDepartment, contentDescription = null, tint = Amber, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = "${focusStreak}d",
                            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Amber, fontFeatureSettings = "tnum")
                        )
                    }

                    val coreReady = serviceEnabled && overlayEnabled
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (coreReady) Emerald.copy(alpha = 0.14f) else Rose.copy(alpha = 0.14f))
                            .border(1.dp, if (coreReady) Emerald.copy(alpha = 0.45f) else Rose.copy(alpha = 0.5f), RoundedCornerShape(50))
                            .clickable {
                                if (!serviceEnabled) onRequestAccessibility()
                                else if (!overlayEnabled) onRequestOverlay()
                            }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(if (coreReady) Emerald else Rose))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (coreReady) "Active" else "Setup",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (coreReady) Emerald else Rose
                        )
                    }
                }
            }
        }

        // Permission Setup Card (auto-hides when all 3 granted)
        if (readyCount < 3) {
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                    border = BorderStroke(1.dp, Amber.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Permissions Setup", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                            Text("$readyCount / 3 Ready", fontWeight = FontWeight.Bold, color = Amber, fontSize = 12.sp)
                        }
                        PermissionRow("Accessibility Blocker", "Detects Shorts/Reels & YouTube Study Filter", serviceEnabled, onRequestAccessibility)
                        PermissionRow("Dynamic Island & Shield", "Auto-shows Dynamic Island & Study Shield", overlayEnabled, onRequestOverlay)
                        PermissionRow("Usage Access", "Enables per-app daily timers & screen time", usageEnabled, onRequestUsage)
                    }
                }
            }
        }

        // Regain-Style Companion ("Lumi") + Live Telemetry Hero Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(colors = listOf(Color(0xFF141A2E), Color(0xFF0A0E18))))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FocusCompanionOrb(focusScore = focusScore, studyMode = studyMode)
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Lumi Companion", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Cyan)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .background(Emerald.copy(alpha = 0.16f))
                                        .padding(horizontal = 9.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        text = "Score $focusScore",
                                        style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Emerald, fontFeatureSettings = "tnum")
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(companionMessage, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CompactMetric("Shorts", shortsCount.toString(), Rose, Modifier.weight(1f))
                        CompactMetric("Reels", reelsCount.toString(), Magenta, Modifier.weight(1f))
                        CompactMetric("Scroll", formatDurationMinSec(scrollSecondsToday), Cyan, Modifier.weight(1f))
                        CompactMetric("Focus", "${focusMinutesToday}m", Emerald, Modifier.weight(1f))
                    }
                }
            }
        }

        // Quick YouTube Study Mode Banner (Regain signature feature!)
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.2.dp, if (ytStudyMode) Violet.copy(alpha = 0.65f) else BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.horizontalGradient(listOf(Color(0xFF17132D), Color(0xFF0E121D))))
                        .clickable(onClick = onOpenStudyTube)
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Violet.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.School, contentDescription = null, tint = Violet, modifier = Modifier.size(24.dp))
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("YouTube Only for Study", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                        Text(
                            text = if (ytStudyMode) "Active • Shorts & entertainment blocked" else "Tap for StudyTube or toggle filter",
                            fontSize = 11.5.sp,
                            color = if (ytStudyMode) Cyan else TextSecondary
                        )
                    }
                    Switch(
                        checked = ytStudyMode,
                        onCheckedChange = onToggleYtStudyMode,
                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Violet)
                    )
                }
            }
        }

        // Protection Mode Segmented Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, if (studyMode) Emerald.copy(alpha = 0.55f) else BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Protection Mode", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    Text(activePreset.desc, fontSize = 11.5.sp, color = TextSecondary)

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF070A10))
                            .padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ProtectionPreset.entries.forEach { preset ->
                            val isSelected = activePreset == preset
                            val accent = when (preset) {
                                ProtectionPreset.TRACK -> Cyan
                                ProtectionPreset.LIMIT -> Amber
                                ProtectionPreset.STRICT -> Emerald
                            }
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (isSelected) accent.copy(alpha = 0.2f) else Color.Transparent)
                                    .border(1.dp, if (isSelected) accent.copy(alpha = 0.65f) else Color.Transparent, RoundedCornerShape(11.dp))
                                    .clickable { onSelectPreset(preset) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(preset.label, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = if (isSelected) accent else TextMuted)
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BorderHairline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Strict Study Shield", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Full-screen block shield on distracting apps", fontSize = 11.5.sp, color = TextSecondary)
                        }
                        Switch(
                            checked = studyMode,
                            onCheckedChange = onToggleStudyMode,
                            colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Emerald)
                        )
                    }
                }
            }
        }

        // Auto Dynamic Island Studio Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto Dynamic Island", fontSize = 15.5.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text("Auto-appears on Shorts & Reels with live timer", fontSize = 11.5.sp, color = TextSecondary)
                        }
                        Switch(checked = dynamicIslandOn, onCheckedChange = onToggleDynamicIsland)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF06080E))
                            .border(1.dp, Color(0xFF182032), RoundedCornerShape(16.dp))
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black)
                                .border(1.dp, Color(0xFF334155), RoundedCornerShape(50))
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(Magenta))
                            Spacer(modifier = Modifier.width(7.dp))
                            Text("Reels", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                            Spacer(modifier = Modifier.width(7.dp))
                            Box(modifier = Modifier.width(1.dp).height(10.dp).background(Color(0xFF2A3448)))
                            Spacer(modifier = Modifier.width(7.dp))
                            Text(
                                text = if (dailyLimit > 0) "$reelsCount • $totalWatched/$dailyLimit" else "$reelsCount",
                                style = TextStyle(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = TextPrimary, fontFeatureSettings = "tnum")
                            )
                            Spacer(modifier = Modifier.width(7.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF161F30))
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = formatDurationMinSec(scrollSecondsToday),
                                    style = TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = TextSecondary, fontFeatureSettings = "tnum")
                                )
                            }
                        }
                        TextButton(onClick = onTestIsland) {
                            Text("Test", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0xFF090D16))
                            .clickable(onClick = onCycleMindfulNudge)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, tint = Amber, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Mindful Check-in Nudge", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                        }
                        Text(
                            text = if (mindfulNudge == 0) "Off" else "Every $mindfulNudge videos",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (mindfulNudge == 0) TextMuted else Amber
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Tune, contentDescription = null, tint = TextMuted, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Top Position (Notch Offset)", fontSize = 12.sp, color = TextSecondary)
                        }
                        Text(
                            text = "${islandOffsetDp}dp",
                            style = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Cyan, fontFeatureSettings = "tnum")
                        )
                    }
                    Slider(
                        value = islandOffsetDp.toFloat(),
                        onValueChange = { onChangeIslandOffset(it.toInt()) },
                        valueRange = 0f..56f,
                        colors = SliderDefaults.colors(thumbColor = Cyan, activeTrackColor = Cyan, inactiveTrackColor = SurfaceElevated)
                    )
                }
            }
        }

        // Daily Shorts & Reels Quota Card
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Daily Shorts & Reels Quota", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 15.5.sp)
                        Text(
                            text = if (dailyLimit == 0) "Unlimited" else "$totalWatched / $dailyLimit",
                            style = TextStyle(
                                fontSize = 14.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (dailyLimit > 0 && totalWatched >= dailyLimit) Rose else Emerald,
                                fontFeatureSettings = "tnum"
                            )
                        )
                    }

                    if (dailyLimit > 0) {
                        Spacer(modifier = Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
                            color = when {
                                animatedProgress >= 1f -> Rose
                                animatedProgress >= 0.72f -> Amber
                                else -> Emerald
                            },
                            trackColor = SurfaceElevated
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(10, 20, 30, 50, 0).forEach { q ->
                            val selected = dailyLimit == q
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) Emerald.copy(alpha = 0.18f) else SurfaceElevated)
                                    .border(1.dp, if (selected) Emerald else Color.Transparent, RoundedCornerShape(10.dp))
                                    .clickable { onChangeDailyLimit(q) }
                                    .padding(vertical = 7.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = if (q == 0) "∞" else "$q",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Emerald else TextSecondary
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BorderHairline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Block at Quota", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Exits Shorts/Reels automatically after limit", fontSize = 11.5.sp, color = TextSecondary)
                        }
                        Switch(checked = autoBlockAtLimit, onCheckedChange = onToggleAutoBlockLimit)
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Always Block Shorts & Reels", fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Zero tolerance mode (turn OFF to track)", fontSize = 11.5.sp, color = TextSecondary)
                        }
                        Switch(checked = blockShortsReels, onCheckedChange = onToggleBlockShorts)
                    }
                }
            }
        }
    }
}

@Composable
fun PermissionRow(title: String, subtitle: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(if (granted) Emerald.copy(alpha = 0.08f) else Color(0xFF141824))
            .clickable(enabled = !granted, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = if (granted) Icons.Default.CheckCircle else Icons.Default.Warning,
            contentDescription = null,
            tint = if (granted) Emerald else Amber,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
            Text(subtitle, fontSize = 11.sp, color = TextSecondary)
        }
        Text(
            text = if (granted) "Done" else "Allow",
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            color = if (granted) Emerald else Amber
        )
    }
}

@Composable
fun CompactMetric(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0xFF0A0E17))
            .border(1.dp, BorderHairline, RoundedCornerShape(13.dp))
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = TextStyle(fontSize = 15.5.sp, fontWeight = FontWeight.ExtraBold, color = accent, fontFeatureSettings = "tnum"),
            maxLines = 1
        )
        Text(text = label, fontSize = 10.sp, color = TextSecondary, maxLines = 1)
    }
}

@Composable
fun FocusTab(
    selectedPresetMin: Int,
    selectedSubject: String,
    soundscapeMode: SoundscapeMode,
    secondsLeft: Int,
    timerRunning: Boolean,
    autoStudyOnTimer: Boolean,
    focusMinutesToday: Int,
    dailyFocusGoal: Int,
    sessionsToday: Int,
    focusStreak: Int,
    onSelectPreset: (Int) -> Unit,
    onSelectSubject: (String) -> Unit,
    onSelectSoundscape: (SoundscapeMode) -> Unit,
    onToggleRun: () -> Unit,
    onReset: () -> Unit,
    onToggleAutoStudy: (Boolean) -> Unit,
    onChangeDailyGoal: (Int) -> Unit
) {
    val totalSeconds = (selectedPresetMin * 60).coerceAtLeast(1)
    val progress = (secondsLeft.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(targetValue = progress * 360f, animationSpec = tween(350), label = "sweep")
    val goalProgress = (focusMinutesToday.toFloat() / dailyFocusGoal.toFloat()).coerceIn(0f, 1f)
    val mins = secondsLeft / 60
    val secs = secondsLeft % 60

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                Text("Deep Focus", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text(
                    text = "$focusMinutesToday / ${dailyFocusGoal}m goal  •  $sessionsToday sessions  •  ${focusStreak}d streak",
                    fontSize = 12.sp,
                    color = TextSecondary
                )
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { goalProgress },
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .clickable {
                            val next = when (dailyFocusGoal) {
                                30 -> 45
                                45 -> 60
                                60 -> 90
                                90 -> 120
                                else -> 30
                            }
                            onChangeDailyGoal(next)
                        },
                    color = Emerald,
                    trackColor = SurfaceElevated
                )
            }
        }

        // Subject Tag Selector
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PrefsManager.STUDY_SUBJECTS.forEach { subject ->
                    val selected = selectedSubject == subject
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (selected) Indigo.copy(alpha = 0.24f) else SurfaceGlass)
                            .border(1.dp, if (selected) Indigo else BorderHairline, RoundedCornerShape(50))
                            .clickable { onSelectSubject(subject) }
                            .padding(horizontal = 13.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = subject,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selected) Cyan else TextSecondary
                        )
                    }
                }
            }
        }

        // Focus Ring Timer
        item {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.size(235.dp)) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 14.dp.toPx()
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    val topLeft = Offset(stroke / 2f, stroke / 2f)

                    drawArc(
                        color = SurfaceElevated,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                    drawArc(
                        brush = Brush.sweepGradient(listOf(Emerald, Cyan, Indigo, Emerald)),
                        startAngle = -90f,
                        sweepAngle = animatedSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = String.format(Locale.getDefault(), "%02d:%02d", mins, secs),
                        style = TextStyle(fontSize = 48.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary, fontFeatureSettings = "tnum")
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (timerRunning) Emerald.copy(alpha = 0.16f) else SurfaceElevated)
                            .padding(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = if (timerRunning) "STUDYING $selectedSubject".uppercase(Locale.getDefault()) else selectedSubject.uppercase(Locale.getDefault()),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (timerRunning) Emerald else TextSecondary,
                            letterSpacing = 1.2.sp
                        )
                    }
                }
            }
        }

        // Duration Presets
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(15, 25, 45, 60, 90).forEach { preset ->
                    val isSelected = selectedPresetMin == preset
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(13.dp))
                            .background(if (isSelected) Emerald.copy(alpha = 0.2f) else SurfaceGlass)
                            .border(1.dp, if (isSelected) Emerald else BorderHairline, RoundedCornerShape(13.dp))
                            .clickable { onSelectPreset(preset) }
                            .padding(horizontal = 13.dp, vertical = 9.dp)
                    ) {
                        Text("${preset}m", color = if (isSelected) Emerald else TextSecondary, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    }
                }
            }
        }

        // Primary Start/Pause & Reset Controls
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                Button(
                    onClick = onToggleRun,
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = if (timerRunning) Amber else Emerald),
                    modifier = Modifier.height(52.dp).width(172.dp)
                ) {
                    Icon(if (timerRunning) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null, tint = Color.Black)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (timerRunning) "Pause" else "Start Focus", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                }

                OutlinedButton(
                    onClick = onReset,
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.height(52.dp)
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = TextPrimary)
                }
            }
        }

        // Offline Focus Soundscapes Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (soundscapeMode == SoundscapeMode.OFF) Icons.Default.VolumeOff else Icons.Default.VolumeUp,
                            contentDescription = null,
                            tint = if (soundscapeMode == SoundscapeMode.OFF) TextMuted else Cyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Offline Focus Soundscapes", fontSize = 14.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                        SoundscapeMode.entries.forEach { mode ->
                            val selected = soundscapeMode == mode
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(if (selected) Cyan.copy(alpha = 0.2f) else SurfaceElevated)
                                    .border(1.dp, if (selected) Cyan else Color.Transparent, RoundedCornerShape(11.dp))
                                    .clickable { onSelectSoundscape(mode) }
                                    .padding(vertical = 8.dp, horizontal = 4.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = mode.label,
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) Cyan else TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        // Auto Study Shield Toggle
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = Emerald)
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("Auto-Enable Study Shield", fontWeight = FontWeight.SemiBold, color = TextPrimary, fontSize = 14.sp)
                            Text("Locks distracting apps when timer starts", fontSize = 11.5.sp, color = TextSecondary)
                        }
                    }
                    Switch(checked = autoStudyOnTimer, onCheckedChange = onToggleAutoStudy)
                }
            }
        }
    }
}

@Composable
fun ShieldTab(
    installedApps: List<AppItem>,
    blockedApps: Set<String>,
    mindfulPauseApps: Set<String>,
    limitedAppsMap: Map<String, Int>,
    todayUsageMap: Map<String, Int>,
    schedules: List<StudySchedule>,
    usageEnabled: Boolean,
    onRequestUsage: () -> Unit,
    onToggleApp: (String) -> Unit,
    onToggleMindfulPause: (String) -> Unit,
    onSetAppLimit: (String, Int) -> Unit,
    onToggleSchedule: (String, Boolean) -> Unit,
    onToggleSocialPack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var filterMode by remember { mutableStateOf(0) } // 0=All, 1=Strict, 2=Pause, 3=Timed
    var limitDialogApp by remember { mutableStateOf<AppItem?>(null) }

    val installedPkgSet = remember(installedApps) { installedApps.map { it.packageName }.toSet() }
    val activeBlockedCount = remember(blockedApps, installedPkgSet) { blockedApps.count { installedPkgSet.contains(it) } }
    val activePauseCount = remember(mindfulPauseApps, installedPkgSet) { mindfulPauseApps.count { installedPkgSet.contains(it) } }
    val activeTimedCount = remember(limitedAppsMap, installedPkgSet) { limitedAppsMap.keys.count { installedPkgSet.contains(it) } }

    val filtered = remember(installedApps, searchQuery, filterMode, blockedApps, mindfulPauseApps, limitedAppsMap) {
        installedApps.filter { app ->
            val matchesQuery = searchQuery.isBlank() ||
                app.label.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = when (filterMode) {
                1 -> blockedApps.contains(app.packageName)
                2 -> mindfulPauseApps.contains(app.packageName)
                3 -> (limitedAppsMap[app.packageName] ?: 0) > 0
                else -> true
            }
            matchesQuery && matchesFilter
        }
    }

    limitDialogApp?.let { app ->
        val currentLimit = limitedAppsMap[app.packageName] ?: 0
        AlertDialog(
            onDismissRequest = { limitDialogApp = null },
            containerColor = SurfaceGlass,
            title = { Text("Daily Limit • ${app.label}", color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (usageEnabled) "Lock ${app.label} automatically after daily screen time:"
                        else "Allow Usage Access first so FocusGuard can measure daily app time.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                    if (!usageEnabled) {
                        Button(onClick = {
                            limitDialogApp = null
                            onRequestUsage()
                        }) { Text("Enable Usage Access") }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                            listOf(0, 15, 30, 45, 60).forEach { mins ->
                                val selected = currentLimit == mins
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) Cyan.copy(alpha = 0.22f) else SurfaceElevated)
                                        .border(1.dp, if (selected) Cyan else Color.Transparent, RoundedCornerShape(10.dp))
                                        .clickable {
                                            onSetAppLimit(app.packageName, mins)
                                            limitDialogApp = null
                                        }
                                        .padding(vertical = 10.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(if (mins == 0) "Off" else "${mins}m", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (selected) Cyan else TextPrimary)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { limitDialogApp = null }) { Text("Close", color = TextSecondary) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 14.dp, bottom = 22.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("App Shield & Schedules", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                    Text("Strict Lock • 5s Mindful Pause • Timers", fontSize = 12.sp, color = TextSecondary)
                }
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(Indigo.copy(alpha = 0.18f))
                        .border(1.dp, Indigo.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .clickable(onClick = onToggleSocialPack)
                        .padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Default.Bolt, contentDescription = null, tint = Indigo, modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(3.dp))
                    Text("Social Pack", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                }
            }
        }

        // Regain-Style Automatic Focus Schedules Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Schedule, contentDescription = null, tint = Cyan, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Auto Study Schedules", fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                    }
                    schedules.forEach { s ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0A0E17))
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(s.title, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                Text(
                                    text = "${formatScheduleTime(s.startHour, s.startMin)} - ${formatScheduleTime(s.endHour, s.endMin)}",
                                    fontSize = 11.sp,
                                    color = if (s.enabled) Emerald else TextMuted
                                )
                            }
                            Switch(
                                checked = s.enabled,
                                onCheckedChange = { onToggleSchedule(s.id, it) }
                            )
                        }
                    }
                }
            }
        }

        // Search & Filter Pills
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search installed apps...", color = TextMuted) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextMuted) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = SurfaceGlass,
                    unfocusedContainerColor = SurfaceGlass,
                    focusedBorderColor = Emerald,
                    unfocusedBorderColor = BorderHairline,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterPill("All (${installedApps.size})", filterMode == 0) { filterMode = 0 }
                FilterPill("Strict ($activeBlockedCount)", filterMode == 1) { filterMode = 1 }
                FilterPill("Pause ($activePauseCount)", filterMode == 2) { filterMode = 2 }
                FilterPill("Timed ($activeTimedCount)", filterMode == 3) { filterMode = 3 }
            }
        }

        items(filtered, key = { it.packageName }) { app ->
            val isBlocked = blockedApps.contains(app.packageName)
            val isPause = mindfulPauseApps.contains(app.packageName)
            val limitMin = limitedAppsMap[app.packageName] ?: 0
            val usedMin = todayUsageMap[app.packageName] ?: 0

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(if (isBlocked) Color(0xFF1A121D) else SurfaceGlass)
                    .border(1.dp, if (isBlocked) Rose.copy(alpha = 0.45f) else BorderHairline, RoundedCornerShape(16.dp))
                    .clickable { onToggleApp(app.packageName) }
                    .padding(horizontal = 11.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (app.icon != null) {
                    Image(bitmap = app.icon, contentDescription = app.label, modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)))
                } else {
                    Box(
                        modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(SurfaceElevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Apps, contentDescription = null, tint = TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(app.label, color = TextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = when {
                            limitMin > 0 -> "${usedMin}m / ${limitMin}m limit"
                            isPause -> "5s Mindful Pause ON"
                            usedMin > 0 -> "Used ${usedMin}m today"
                            else -> app.packageName
                        },
                        color = when {
                            limitMin > 0 && usedMin >= limitMin -> Rose
                            isPause -> Cyan
                            else -> TextMuted
                        },
                        fontSize = 10.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Mindful Pause (Breathing Icon) Toggle
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (isPause) Indigo.copy(alpha = 0.24f) else SurfaceElevated)
                        .border(1.dp, if (isPause) Indigo else BorderHairline, RoundedCornerShape(10.dp))
                        .clickable { onToggleMindfulPause(app.packageName) }
                        .padding(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.SelfImprovement,
                        contentDescription = "Mindful Pause",
                        tint = if (isPause) Cyan else TextMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                // Per-App Timer Chip
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (limitMin > 0) Cyan.copy(alpha = 0.16f) else SurfaceElevated)
                        .border(1.dp, if (limitMin > 0) Cyan.copy(alpha = 0.5f) else BorderHairline, RoundedCornerShape(10.dp))
                        .clickable { limitDialogApp = app }
                        .padding(horizontal = 7.dp, vertical = 6.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.AccessTime, contentDescription = "Limit", tint = if (limitMin > 0) Cyan else TextMuted, modifier = Modifier.size(14.dp))
                        if (limitMin > 0) {
                            Spacer(modifier = Modifier.width(2.dp))
                            Text("${limitMin}m", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Cyan)
                        }
                    }
                }

                Spacer(modifier = Modifier.width(6.dp))

                Switch(
                    checked = isBlocked,
                    onCheckedChange = { onToggleApp(app.packageName) },
                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Rose)
                )
            }
        }
    }
}

@Composable
fun StatsTab(
    shortsCount: Int,
    reelsCount: Int,
    scrollSecondsToday: Int,
    blockedAttempts: Int,
    focusMinutesToday: Int,
    focusStreak: Int,
    focusScore: Int,
    subjectMinutesToday: Map<String, Int>,
    weeklyStats: List<DailyStat>,
    topUsageApps: List<Pair<String, Int>>,
    usageEnabled: Boolean,
    onRequestUsage: () -> Unit,
    onResetToday: () -> Unit
) {
    var showConfirmReset by remember { mutableStateOf(false) }
    var selectedDayIndex by remember { mutableStateOf(weeklyStats.lastIndex.coerceAtLeast(0)) }

    val inspectedDay = weeklyStats.getOrNull(selectedDayIndex)
    val weeklyTotalVideos = weeklyStats.sumOf { it.shorts + it.reels }
    val weeklyAvg = weeklyTotalVideos / 7
    val estSavedMinutes = ((blockedAttempts * 45) / 60).coerceAtLeast(0)

    if (showConfirmReset) {
        AlertDialog(
            onDismissRequest = { showConfirmReset = false },
            containerColor = SurfaceGlass,
            title = { Text("Reset Today's Counts?", color = TextPrimary) },
            text = { Text("Resets today's Shorts, Reels, Scroll Time, and Blocked counters to 0.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmReset = false
                    onResetToday()
                }) { Text("Reset", color = Rose, fontWeight = FontWeight.Bold) }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmReset = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Digital Wellbeing", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                    Text("Tap any bar to inspect daily activity", fontSize = 12.5.sp, color = TextSecondary)
                }
                IconButton(onClick = { showConfirmReset = true }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset today", tint = TextSecondary)
                }
            }
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                CompactMetric("7-Day Avg", "$weeklyAvg/d", Cyan, Modifier.weight(1f))
                CompactMetric("Est. Saved", "${estSavedMinutes}m", Emerald, Modifier.weight(1f))
                CompactMetric("Streak", "${focusStreak}d", Amber, Modifier.weight(1f))
            }
        }

        // 7-Day Interactive Stacked Chart
        item {
            val maxTotal = (weeklyStats.maxOfOrNull { it.shorts + it.reels } ?: 1).coerceAtLeast(5)
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("7-Day Shorts & Reels", fontWeight = FontWeight.Bold, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LegendDot("Shorts", Rose)
                            LegendDot("Reels", Magenta)
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth().height(155.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        weeklyStats.forEachIndexed { idx, day ->
                            val total = day.shorts + day.reels
                            val barHeightFraction = (total.toFloat() / maxTotal.toFloat()).coerceIn(0.06f, 1f)
                            val shortsFraction = if (total > 0) day.shorts.toFloat() / total.toFloat() else 0.5f
                            val isSelected = idx == selectedDayIndex

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) SurfaceElevated.copy(alpha = 0.75f) else Color.Transparent)
                                    .clickable { selectedDayIndex = idx }
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = total.toString(),
                                    style = TextStyle(fontSize = 11.sp, color = if (isSelected || total > 0) TextPrimary else TextMuted, fontWeight = FontWeight.Bold, fontFeatureSettings = "tnum")
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Column(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .height((100f * barHeightFraction).dp)
                                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                ) {
                                    if (total == 0) {
                                        Box(modifier = Modifier.fillMaxSize().background(SurfaceElevated))
                                    } else {
                                        if (day.reels > 0) {
                                            Box(modifier = Modifier.fillMaxWidth().weight((1f - shortsFraction).coerceAtLeast(0.01f)).background(Magenta))
                                        }
                                        if (day.shorts > 0) {
                                            Box(modifier = Modifier.fillMaxWidth().weight(shortsFraction.coerceAtLeast(0.01f)).background(Rose))
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = day.dayLabel.take(3),
                                    fontSize = 11.sp,
                                    color = if (isSelected) Emerald else TextSecondary,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }

        // Subject-Wise Study Focus Card
        if (subjectMinutesToday.isNotEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                    border = BorderStroke(1.dp, BorderHairline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Today's Study Subjects", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
                        subjectMinutesToday.entries.sortedByDescending { it.value }.forEach { (subject, mins) ->
                            StatRow(subject, "${mins} mins", Cyan)
                        }
                    }
                }
            }
        }

        // Selected Day Breakdown
        item {
            val title = if (inspectedDay == null || inspectedDay.dayLabel == "Today") "Today's Breakdown" else "${inspectedDay.dayLabel} (${inspectedDay.dateKey})"
            val sCount = inspectedDay?.shorts ?: shortsCount
            val rCount = inspectedDay?.reels ?: reelsCount
            val scSec = inspectedDay?.scrollSeconds ?: scrollSecondsToday
            val bCount = inspectedDay?.blocked ?: blockedAttempts
            val fMin = inspectedDay?.focusMinutes ?: focusMinutesToday

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(11.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(title, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
                        Text("Score $focusScore", color = Emerald, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    StatRow("YouTube Shorts Watched", "$sCount videos", Rose)
                    StatRow("Instagram Reels Watched", "$rCount videos", Magenta)
                    StatRow("Total Short-Video Time", formatDurationMinSec(scSec), Cyan)
                    StatRow("Distractions Blocked", "$bCount times", Indigo)
                    StatRow("Deep Focus Completed", "$fMin mins", Emerald)
                }
            }
        }

        // Top Screen-Time Apps Today
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Top Apps Today", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
                    if (!usageEnabled) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(SurfaceElevated)
                                .clickable(onClick = onRequestUsage)
                                .padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Enable Usage Access to view screen time", fontSize = 12.5.sp, color = TextSecondary)
                            Text("Allow", fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = Cyan)
                        }
                    } else if (topUsageApps.isEmpty()) {
                        Text("No app usage recorded yet today.", fontSize = 13.sp, color = TextMuted)
                    } else {
                        val maxMin = topUsageApps.maxOf { it.second }.coerceAtLeast(1)
                        topUsageApps.forEach { (name, mins) ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(name, color = TextPrimary, fontSize = 13.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                                    Text("${mins}m", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                                LinearProgressIndicator(
                                    progress = { (mins.toFloat() / maxMin.toFloat()).coerceIn(0.05f, 1f) },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(50)),
                                    color = Indigo,
                                    trackColor = SurfaceElevated
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Emerald.copy(alpha = 0.18f) else SurfaceGlass)
            .border(1.dp, if (selected) Emerald else BorderHairline, RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .padding(horizontal = 13.dp, vertical = 7.dp)
    ) {
        Text(text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (selected) Emerald else TextSecondary)
    }
}

@Composable
fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(color))
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, fontSize = 11.sp, color = TextSecondary)
    }
}

@Composable
fun StatRow(label: String, value: String, accent: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = TextSecondary, fontSize = 13.5.sp)
        Text(
            text = value,
            style = TextStyle(color = accent, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, fontFeatureSettings = "tnum")
        )
    }
}
