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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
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

private val BgDeep = Color(0xFF05060A)
private val SurfaceGlass = Color(0xFF0E121C)
private val SurfaceElevated = Color(0xFF161C2B)
private val BorderHairline = Color(0xFF1F273A)
private val TextPrimary = Color(0xFFF8FAFC)
private val TextSecondary = Color(0xFF94A3B8)
private val TextMuted = Color(0xFF64748B)
private val Emerald = Color(0xFF10B981)
private val Cyan = Color(0xFF06B6D4)
private val Indigo = Color(0xFF6366F1)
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
    FOCUS("Focus", Icons.Default.Timer),
    APPS("Apps", Icons.Default.Apps),
    STATS("Stats", Icons.Default.BarChart)
}

enum class ProtectionPreset(val label: String, val desc: String) {
    TRACK("Track", "Counts Shorts & Reels live via Dynamic Island"),
    LIMIT("Limit", "Counts live & auto-blocks once daily quota is hit"),
    STRICT("Strict", "Locks all selected apps + blocks all Shorts/Reels")
}

class MainActivity : ComponentActivity() {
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
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = BgDeep
                ) {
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
        else -> "Late Night Focus"
    }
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

    val installedApps = remember {
        val list = getInstalledApps(context)
        prefs.ensureDefaultBlockedApps(list.map { it.packageName }.toSet())
        list
    }

    var currentTab by remember { mutableStateOf(NavTab.HOME) }

    var serviceEnabled by remember { mutableStateOf(isAccessibilityEnabled(context)) }
    var overlayEnabled by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    var studyMode by remember { mutableStateOf(prefs.isStudyModeActive) }
    var blockShortsReels by remember { mutableStateOf(prefs.blockShortsReels) }
    var dynamicIslandOn by remember { mutableStateOf(prefs.dynamicIslandEnabled) }
    var islandOffsetDp by remember { mutableStateOf(prefs.islandTopOffsetDp) }
    var dailyLimit by remember { mutableStateOf(prefs.dailyReelLimit) }
    var autoBlockAtLimit by remember { mutableStateOf(prefs.autoBlockAtLimit) }
    var autoStudyOnTimer by remember { mutableStateOf(prefs.autoStudyOnTimer) }
    var blockedApps by remember { mutableStateOf(prefs.blockedApps) }

    var shortsCount by remember { mutableStateOf(prefs.getTodayShortsCount()) }
    var reelsCount by remember { mutableStateOf(prefs.getTodayReelsCount()) }
    var blockedAttempts by remember { mutableStateOf(prefs.getBlockedAttemptsToday()) }
    var focusMinutesToday by remember { mutableStateOf(prefs.getTotalFocusMinutesToday()) }
    var sessionsToday by remember { mutableStateOf(prefs.getCompletedSessionsToday()) }
    var focusScore by remember { mutableStateOf(prefs.calculateFocusScore()) }
    var weeklyStats by remember { mutableStateOf(prefs.getLast7DaysStats()) }

    var selectedPresetMin by remember { mutableStateOf(prefs.timerPresetMinutes) }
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

    fun refreshAllState() {
        serviceEnabled = isAccessibilityEnabled(context)
        overlayEnabled = Settings.canDrawOverlays(context)
        shortsCount = prefs.getTodayShortsCount()
        reelsCount = prefs.getTodayReelsCount()
        blockedAttempts = prefs.getBlockedAttemptsToday()
        focusMinutesToday = prefs.getTotalFocusMinutesToday()
        sessionsToday = prefs.getCompletedSessionsToday()
        focusScore = prefs.calculateFocusScore()
        weeklyStats = prefs.getLast7DaysStats()

        if (prefs.timerRunning) {
            val remaining = ((prefs.timerEndTimeMs - System.currentTimeMillis()) / 1000L).toInt()
            if (remaining <= 0) {
                prefs.timerRunning = false
                timerRunning = false
                secondsLeft = prefs.timerPresetMinutes * 60
                prefs.timerRemainingSecPaused = secondsLeft
                prefs.addFocusMinutes(prefs.timerPresetMinutes)
                focusMinutesToday = prefs.getTotalFocusMinutesToday()
                sessionsToday = prefs.getCompletedSessionsToday()
                focusScore = prefs.calculateFocusScore()
                weeklyStats = prefs.getLast7DaysStats()
            } else {
                secondsLeft = remaining
            }
        }
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshAllState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            refreshAllState()
            delay(1500L)
        }
    }

    LaunchedEffect(timerRunning) {
        while (timerRunning) {
            val remaining = ((prefs.timerEndTimeMs - System.currentTimeMillis()) / 1000L).toInt()
            if (remaining <= 0) {
                timerRunning = false
                prefs.timerRunning = false
                secondsLeft = selectedPresetMin * 60
                prefs.timerRemainingSecPaused = secondsLeft
                prefs.addFocusMinutes(selectedPresetMin)
                refreshAllState()
                if (overlayEnabled && dynamicIslandOn) {
                    previewIsland.showAlert("Focus Complete! +${selectedPresetMin}m", "#10B981", 3200L)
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
            studyMode -> Emerald.copy(alpha = 0.14f)
            dailyLimit > 0 && (shortsCount + reelsCount) >= dailyLimit -> Rose.copy(alpha = 0.14f)
            else -> Indigo.copy(alpha = 0.12f)
        },
        animationSpec = tween(500),
        label = "ambient"
    )

    Scaffold(
        containerColor = BgDeep,
        bottomBar = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF07090F))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(SurfaceGlass)
                        .border(1.dp, BorderHairline, RoundedCornerShape(22.dp))
                        .padding(horizontal = 6.dp, vertical = 6.dp),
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
                                .clip(RoundedCornerShape(16.dp))
                                .background(itemBg)
                                .clickable { currentTab = tab }
                                .padding(horizontal = if (selected) 16.dp else 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                tint = if (selected) Emerald else TextMuted,
                                modifier = Modifier.size(21.dp)
                            )
                            if (selected) {
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = tab.label,
                                    color = Emerald,
                                    fontSize = 12.5.sp,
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
                .background(
                    Brush.verticalGradient(
                        colors = listOf(ambientColor, BgDeep, BgDeep)
                    )
                )
                .padding(innerPadding)
        ) {
            when (currentTab) {
                NavTab.HOME -> HomeTab(
                    serviceEnabled = serviceEnabled,
                    overlayEnabled = overlayEnabled,
                    activePreset = activePreset,
                    studyMode = studyMode,
                    blockShortsReels = blockShortsReels,
                    dynamicIslandOn = dynamicIslandOn,
                    islandOffsetDp = islandOffsetDp,
                    dailyLimit = dailyLimit,
                    autoBlockAtLimit = autoBlockAtLimit,
                    shortsCount = shortsCount,
                    reelsCount = reelsCount,
                    blockedAttempts = blockedAttempts,
                    focusMinutesToday = focusMinutesToday,
                    focusScore = focusScore,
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

                NavTab.FOCUS -> FocusTab(
                    selectedPresetMin = selectedPresetMin,
                    secondsLeft = secondsLeft,
                    timerRunning = timerRunning,
                    autoStudyOnTimer = autoStudyOnTimer,
                    focusMinutesToday = focusMinutesToday,
                    sessionsToday = sessionsToday,
                    onSelectPreset = { mins ->
                        timerRunning = false
                        prefs.timerRunning = false
                        selectedPresetMin = mins
                        prefs.timerPresetMinutes = mins
                        secondsLeft = mins * 60
                        prefs.timerRemainingSecPaused = secondsLeft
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
                        } else {
                            val remaining = ((prefs.timerEndTimeMs - System.currentTimeMillis()) / 1000L)
                                .toInt().coerceAtLeast(0)
                            secondsLeft = remaining
                            prefs.timerRemainingSecPaused = remaining
                            prefs.timerRunning = false
                            timerRunning = false
                        }
                    },
                    onReset = {
                        timerRunning = false
                        prefs.timerRunning = false
                        secondsLeft = selectedPresetMin * 60
                        prefs.timerRemainingSecPaused = secondsLeft
                    },
                    onToggleAutoStudy = {
                        autoStudyOnTimer = it
                        prefs.autoStudyOnTimer = it
                    }
                )

                NavTab.APPS -> AppsTab(
                    installedApps = installedApps,
                    blockedApps = blockedApps,
                    onToggleApp = { pkg ->
                        val updated = blockedApps.toMutableSet()
                        if (updated.contains(pkg)) updated.remove(pkg) else updated.add(pkg)
                        blockedApps = updated
                        prefs.blockedApps = updated
                    },
                    onToggleSocialPack = {
                        val installedSocials = installedApps
                            .map { it.packageName }
                            .filter { SocialPackages.contains(it) }
                            .toSet()
                        val allSocialBlocked = installedSocials.isNotEmpty() &&
                            installedSocials.all { blockedApps.contains(it) }
                        val updated = blockedApps.toMutableSet()
                        if (allSocialBlocked) {
                            updated.removeAll(installedSocials)
                        } else {
                            updated.addAll(installedSocials)
                        }
                        blockedApps = updated
                        prefs.blockedApps = updated
                    }
                )

                NavTab.STATS -> StatsTab(
                    shortsCount = shortsCount,
                    reelsCount = reelsCount,
                    blockedAttempts = blockedAttempts,
                    focusMinutesToday = focusMinutesToday,
                    focusScore = focusScore,
                    weeklyStats = weeklyStats,
                    onResetToday = {
                        prefs.resetTodayCounts()
                        refreshAllState()
                    }
                )
            }
        }
    }
}

@Composable
fun HomeTab(
    serviceEnabled: Boolean,
    overlayEnabled: Boolean,
    activePreset: ProtectionPreset,
    studyMode: Boolean,
    blockShortsReels: Boolean,
    dynamicIslandOn: Boolean,
    islandOffsetDp: Int,
    dailyLimit: Int,
    autoBlockAtLimit: Boolean,
    shortsCount: Int,
    reelsCount: Int,
    blockedAttempts: Int,
    focusMinutesToday: Int,
    focusScore: Int,
    onRequestAccessibility: () -> Unit,
    onRequestOverlay: () -> Unit,
    onSelectPreset: (ProtectionPreset) -> Unit,
    onToggleStudyMode: (Boolean) -> Unit,
    onToggleBlockShorts: (Boolean) -> Unit,
    onToggleDynamicIsland: (Boolean) -> Unit,
    onChangeIslandOffset: (Int) -> Unit,
    onChangeDailyLimit: (Int) -> Unit,
    onToggleAutoBlockLimit: (Boolean) -> Unit,
    onTestIsland: () -> Unit
) {
    val totalWatched = shortsCount + reelsCount
    val limitProgress = if (dailyLimit > 0) (totalWatched.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(targetValue = limitProgress, animationSpec = tween(450), label = "limit")
    val animatedScoreSweep by animateFloatAsState(targetValue = (focusScore / 100f) * 260f, animationSpec = tween(600), label = "score")

    val scoreColor = when {
        focusScore >= 75 -> Emerald
        focusScore >= 45 -> Amber
        else -> Rose
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 26.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Minimal Luxury Header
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
                        fontSize = 28.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        letterSpacing = (-0.8).sp
                    )
                }

                val allReady = serviceEnabled && overlayEnabled
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (allReady) Emerald.copy(alpha = 0.14f) else Rose.copy(alpha = 0.14f))
                        .border(1.dp, if (allReady) Emerald.copy(alpha = 0.45f) else Rose.copy(alpha = 0.5f), RoundedCornerShape(50))
                        .clickable {
                            if (!serviceEnabled) onRequestAccessibility()
                            else if (!overlayEnabled) onRequestOverlay()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (allReady) Emerald else Rose)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (allReady) "Shield Active" else "Setup Needed",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (allReady) Emerald else Rose
                    )
                }
            }
        }

        // Only show Permission Setup Cards if something is missing
        if (!serviceEnabled || !overlayEnabled) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (!serviceEnabled) {
                        SetupActionCard(
                            title = "Accessibility",
                            subtitle = "Tap to turn ON",
                            icon = Icons.Default.Warning,
                            accent = Rose,
                            onClick = onRequestAccessibility,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (!overlayEnabled) {
                        SetupActionCard(
                            title = "Island Overlay",
                            subtitle = "Allow on top",
                            icon = Icons.Default.Layers,
                            accent = Amber,
                            onClick = onRequestOverlay,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Hero Focus Score & Live Telemetry Card
        item {
            Card(
                shape = RoundedCornerShape(24.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF121827), Color(0xFF0B0F18))
                            )
                        )
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Circular Focus Gauge
                    Box(
                        modifier = Modifier.size(96.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 9.dp.toPx()
                            val arcSize = Size(size.width - stroke, size.height - stroke)
                            val topLeft = Offset(stroke / 2f, stroke / 2f)

                            drawArc(
                                color = SurfaceElevated,
                                startAngle = 140f,
                                sweepAngle = 260f,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = scoreColor,
                                startAngle = 140f,
                                sweepAngle = animatedScoreSweep,
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(
                                text = "$focusScore",
                                style = TextStyle(
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = TextPrimary,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                            Text(
                                text = "SCORE",
                                fontSize = 9.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = scoreColor,
                                letterSpacing = 1.sp
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(18.dp))

                    // 2x2 Crisp Metric Grid
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CompactMetric("Shorts", shortsCount.toString(), Rose, Modifier.weight(1f))
                            CompactMetric("Reels", reelsCount.toString(), Magenta, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CompactMetric("Blocked", blockedAttempts.toString(), Indigo, Modifier.weight(1f))
                            CompactMetric("Focus", "${focusMinutesToday}m", Emerald, Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Segmented 3-Mode Control Bar + Strict Study Switch
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, if (studyMode) Emerald.copy(alpha = 0.55f) else BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (studyMode) Emerald.copy(alpha = 0.18f) else SurfaceElevated),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = if (studyMode) Emerald else TextSecondary,
                                    modifier = Modifier.size(21.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = "Protection Mode",
                                    fontSize = 15.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = activePreset.desc,
                                    fontSize = 11.5.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Segmented Pill Switcher
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF080B12))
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
                                    .border(
                                        1.dp,
                                        if (isSelected) accent.copy(alpha = 0.65f) else Color.Transparent,
                                        RoundedCornerShape(11.dp)
                                    )
                                    .clickable { onSelectPreset(preset) }
                                    .padding(vertical = 9.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = preset.label,
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) accent else TextMuted
                                )
                            }
                        }
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 13.dp), color = BorderHairline)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Strict Study Lock", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = TextPrimary)
                            Text("Immediately closes selected distracting apps", fontSize = 11.5.sp, color = TextSecondary)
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

        // Dynamic Island Studio Card (Preview + Test + Notch Position Slider)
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
                            Text("Dynamic Island", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
                            Text("Tap the floating pill to expand quick Exit controls", fontSize = 11.5.sp, color = TextSecondary)
                        }
                        Switch(checked = dynamicIslandOn, onCheckedChange = onToggleDynamicIsland)
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Realistic Preview Stage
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
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Magenta)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Reels", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = TextSecondary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .width(1.dp)
                                    .height(11.dp)
                                    .background(Color(0xFF2A3448))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (dailyLimit > 0) "$reelsCount • $totalWatched/$dailyLimit" else "$reelsCount watched",
                                style = TextStyle(
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary,
                                    fontFeatureSettings = "tnum"
                                )
                            )
                        }

                        TextButton(onClick = onTestIsland) {
                            Text("Test Live", color = Cyan, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Vertical Notch Alignment Slider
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
                        colors = SliderDefaults.colors(
                            thumbColor = Cyan,
                            activeTrackColor = Cyan,
                            inactiveTrackColor = SurfaceElevated
                        )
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = when {
                                animatedProgress >= 1f -> Rose
                                animatedProgress >= 0.72f -> Amber
                                else -> Emerald
                            },
                            trackColor = SurfaceElevated
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Quick Quota Presets
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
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
                            Text("Zero tolerance mode (turn OFF to count)", fontSize = 11.5.sp, color = TextSecondary)
                        }
                        Switch(checked = blockShortsReels, onCheckedChange = onToggleBlockShorts)
                    }
                }
            }
        }
    }
}

@Composable
fun SetupActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(accent.copy(alpha = 0.13f))
            .border(1.dp, accent.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Spacer(modifier = Modifier.width(10.dp))
        Column {
            Text(title, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 13.sp, maxLines = 1)
            Text(subtitle, color = accent, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

@Composable
fun CompactMetric(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(13.dp))
            .background(Color(0xFF0A0E17))
            .border(1.dp, BorderHairline, RoundedCornerShape(13.dp))
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = value,
            style = TextStyle(
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                color = accent,
                fontFeatureSettings = "tnum"
            )
        )
        Text(text = label, fontSize = 11.sp, color = TextSecondary)
    }
}

@Composable
fun FocusTab(
    selectedPresetMin: Int,
    secondsLeft: Int,
    timerRunning: Boolean,
    autoStudyOnTimer: Boolean,
    focusMinutesToday: Int,
    sessionsToday: Int,
    onSelectPreset: (Int) -> Unit,
    onToggleRun: () -> Unit,
    onReset: () -> Unit,
    onToggleAutoStudy: (Boolean) -> Unit
) {
    val totalSeconds = (selectedPresetMin * 60).coerceAtLeast(1)
    val progress = (secondsLeft.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    val animatedSweep by animateFloatAsState(targetValue = progress * 360f, animationSpec = tween(350), label = "sweep")
    val mins = secondsLeft / 60
    val secs = secondsLeft % 60

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "Deep Focus",
                fontSize = 25.sp,
                fontWeight = FontWeight.ExtraBold,
                color = TextPrimary
            )
            Text(
                text = "$focusMinutesToday min focused  •  $sessionsToday sessions today",
                fontSize = 13.sp,
                color = TextSecondary
            )
        }

        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(260.dp)
        ) {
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
                    style = TextStyle(
                        fontSize = 52.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        fontFeatureSettings = "tnum"
                    )
                )
                Spacer(modifier = Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (timerRunning) Emerald.copy(alpha = 0.16f) else SurfaceElevated)
                        .padding(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = if (timerRunning) "ACTIVE SESSION" else "READY",
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (timerRunning) Emerald else TextSecondary,
                        letterSpacing = 1.4.sp
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                    Text(
                        text = "${preset}m",
                        color = if (isSelected) Emerald else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = onToggleRun,
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (timerRunning) Amber else Emerald),
                modifier = Modifier
                    .height(54.dp)
                    .width(172.dp)
            ) {
                Icon(
                    imageVector = if (timerRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = null,
                    tint = Color.Black
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (timerRunning) "Pause" else "Start Focus",
                    color = Color.Black,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                )
            }

            OutlinedButton(
                onClick = onReset,
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.height(54.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = TextPrimary)
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
            border = BorderStroke(1.dp, BorderHairline),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = Emerald)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text("Auto-Enable Study Lock", fontWeight = FontWeight.SemiBold, color = TextPrimary, fontSize = 14.sp)
                        Text("Locks selected distracting apps on Start", fontSize = 11.5.sp, color = TextSecondary)
                    }
                }
                Switch(checked = autoStudyOnTimer, onCheckedChange = onToggleAutoStudy)
            }
        }
    }
}

@Composable
fun AppsTab(
    installedApps: List<AppItem>,
    blockedApps: Set<String>,
    onToggleApp: (String) -> Unit,
    onToggleSocialPack: () -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showBlockedOnly by remember { mutableStateOf(false) }

    val installedPkgSet = remember(installedApps) { installedApps.map { it.packageName }.toSet() }
    val activeBlockedCount = remember(blockedApps, installedPkgSet) {
        blockedApps.count { installedPkgSet.contains(it) }
    }

    val filtered = remember(installedApps, searchQuery, showBlockedOnly, blockedApps) {
        installedApps.filter { app ->
            val matchesQuery = searchQuery.isBlank() ||
                app.label.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesFilter = !showBlockedOnly || blockedApps.contains(app.packageName)
            matchesQuery && matchesFilter
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("App Blocker", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = TextPrimary)
                Text("$activeBlockedCount apps locked in Strict Mode", fontSize = 12.5.sp, color = TextSecondary)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Indigo.copy(alpha = 0.18f))
                    .border(1.dp, Indigo.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .clickable(onClick = onToggleSocialPack)
                    .padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.Bolt, contentDescription = null, tint = Indigo, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Social Pack", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = TextPrimary)
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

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

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("All (${installedApps.size})", !showBlockedOnly) { showBlockedOnly = false }
            FilterPill("Blocked ($activeBlockedCount)", showBlockedOnly) { showBlockedOnly = true }
        }

        Spacer(modifier = Modifier.height(12.dp))

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            items(filtered, key = { it.packageName }) { app ->
                val isBlocked = blockedApps.contains(app.packageName)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (isBlocked) Color(0xFF1A121D) else SurfaceGlass)
                        .border(1.dp, if (isBlocked) Rose.copy(alpha = 0.45f) else BorderHairline, RoundedCornerShape(16.dp))
                        .clickable { onToggleApp(app.packageName) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (app.icon != null) {
                        Image(
                            bitmap = app.icon,
                            contentDescription = app.label,
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(11.dp))
                                .background(SurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Default.Apps, contentDescription = null, tint = TextSecondary)
                        }
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.label,
                            color = TextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 14.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = app.packageName,
                            color = TextMuted,
                            fontSize = 11.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Switch(
                        checked = isBlocked,
                        onCheckedChange = { onToggleApp(app.packageName) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = Color.White,
                            checkedTrackColor = Rose
                        )
                    )
                }
            }
        }
    }
}

@Composable
fun StatsTab(
    shortsCount: Int,
    reelsCount: Int,
    blockedAttempts: Int,
    focusMinutesToday: Int,
    focusScore: Int,
    weeklyStats: List<DailyStat>,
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
            text = { Text("This will reset today's Shorts, Reels, and Blocked counters to 0.", color = TextSecondary) },
            confirmButton = {
                TextButton(onClick = {
                    showConfirmReset = false
                    onResetToday()
                }) {
                    Text("Reset", color = Rose, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmReset = false }) {
                    Text("Cancel", color = TextSecondary)
                }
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

        // Insight Summary Strip
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CompactMetric("7-Day Avg", "$weeklyAvg/day", Cyan, Modifier.weight(1f))
                CompactMetric("Est. Saved", "${estSavedMinutes}m", Emerald, Modifier.weight(1f))
                CompactMetric("Focus Score", "$focusScore", Indigo, Modifier.weight(1f))
            }
        }

        // Interactive 7-Day Stacked Chart
        item {
            val maxTotal = (weeklyStats.maxOfOrNull { it.shorts + it.reels } ?: 1).coerceAtLeast(5)
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("7-Day Shorts & Reels", fontWeight = FontWeight.Bold, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LegendDot("Shorts", Rose)
                            LegendDot("Reels", Magenta)
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(155.dp),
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
                                    style = TextStyle(
                                        fontSize = 11.sp,
                                        color = if (isSelected || total > 0) TextPrimary else TextMuted,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Column(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .height((100f * barHeightFraction).dp)
                                        .clip(RoundedCornerShape(topStart = 7.dp, topEnd = 7.dp))
                                ) {
                                    if (total == 0) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(SurfaceElevated)
                                        )
                                    } else {
                                        if (day.reels > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight((1f - shortsFraction).coerceAtLeast(0.01f))
                                                    .background(Magenta)
                                            )
                                        }
                                        if (day.shorts > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .weight(shortsFraction.coerceAtLeast(0.01f))
                                                    .background(Rose)
                                            )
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

        // Selected Day Breakdown Card
        item {
            val title = if (inspectedDay == null || inspectedDay.dayLabel == "Today") {
                "Today's Breakdown"
            } else {
                "${inspectedDay.dayLabel} (${inspectedDay.dateKey})"
            }
            val sCount = inspectedDay?.shorts ?: shortsCount
            val rCount = inspectedDay?.reels ?: reelsCount
            val bCount = inspectedDay?.blocked ?: blockedAttempts
            val fMin = inspectedDay?.focusMinutes ?: focusMinutesToday

            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceGlass),
                border = BorderStroke(1.dp, BorderHairline),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(title, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
                    StatRow("YouTube Shorts Watched", "$sCount videos", Rose)
                    StatRow("Instagram Reels Watched", "$rCount videos", Magenta)
                    StatRow("Distractions Blocked", "$bCount times", Indigo)
                    StatRow("Deep Focus Completed", "$fMin mins", Emerald)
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
            .padding(horizontal = 14.dp, vertical = 7.dp)
    ) {
        Text(
            text = text,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Emerald else TextSecondary
        )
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
        Text(label, color = TextSecondary, fontSize = 14.sp)
        Text(
            text = value,
            style = TextStyle(
                color = accent,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                fontFeatureSettings = "tnum"
            )
        )
    }
}
