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
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Timer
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import kotlinx.coroutines.delay
import java.util.Locale

private val BgObsidian = Color(0xFF06080D)
private val SurfaceCard = Color(0xFF10141F)
private val SurfaceElevated = Color(0xFF171D2C)
private val BorderSubtle = Color(0xFF21293B)
private val TextPrimary = Color(0xFFF8FAFC)
private val TextSecondary = Color(0xFF94A3B8)
private val Emerald = Color(0xFF10B981)
private val CyanGlow = Color(0xFF06B6D4)
private val Indigo = Color(0xFF6366F1)
private val Rose = Color(0xFFF43F5E)
private val Purple = Color(0xFFD946EF)
private val Amber = Color(0xFFF59E0B)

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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = Emerald,
                    secondary = Indigo,
                    background = BgObsidian,
                    surface = SurfaceCard,
                    onPrimary = Color(0xFF052E16),
                    onBackground = TextPrimary,
                    onSurface = TextPrimary
                )
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = BgObsidian
                ) {
                    FocusGuardApp()
                }
            }
        }
    }
}

fun isAccessibilityEnabled(context: Context): Boolean {
    // 1. Direct live check from running service
    if (FocusAccessibilityService.isServiceRunning) return true

    // 2. AccessibilityManager API check (works across Samsung/Vivo/Xiaomi/Pixel)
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

    // 3. Settings.Secure fallback checking BOTH full and short ComponentName formats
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
                pm.getApplicationIcon(app).toBitmap(width = 72, height = 72).asImageBitmap()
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

    var currentTab by remember { mutableStateOf(NavTab.HOME) }

    var serviceEnabled by remember { mutableStateOf(isAccessibilityEnabled(context)) }
    var overlayEnabled by remember { mutableStateOf(Settings.canDrawOverlays(context)) }

    var studyMode by remember { mutableStateOf(prefs.isStudyModeActive) }
    var blockShortsReels by remember { mutableStateOf(prefs.blockShortsReels) }
    var dynamicIslandOn by remember { mutableStateOf(prefs.dynamicIslandEnabled) }
    var dailyLimit by remember { mutableStateOf(prefs.dailyReelLimit) }
    var autoBlockAtLimit by remember { mutableStateOf(prefs.autoBlockAtLimit) }
    var autoStudyOnTimer by remember { mutableStateOf(prefs.autoStudyOnTimer) }
    var blockedApps by remember { mutableStateOf(prefs.blockedApps) }

    var shortsCount by remember { mutableStateOf(prefs.getTodayShortsCount()) }
    var reelsCount by remember { mutableStateOf(prefs.getTodayReelsCount()) }
    var blockedAttempts by remember { mutableStateOf(prefs.getBlockedAttemptsToday()) }
    var focusMinutesToday by remember { mutableStateOf(prefs.getTotalFocusMinutesToday()) }
    var sessionsToday by remember { mutableStateOf(prefs.getCompletedSessionsToday()) }
    var weeklyStats by remember { mutableStateOf(prefs.getLast7DaysStats()) }

    var selectedPresetMin by remember { mutableStateOf(25) }
    var secondsLeft by remember { mutableStateOf(25 * 60) }
    var timerRunning by remember { mutableStateOf(false) }

    val installedApps = remember { getInstalledApps(context) }

    fun refreshAllState() {
        serviceEnabled = isAccessibilityEnabled(context)
        overlayEnabled = Settings.canDrawOverlays(context)
        shortsCount = prefs.getTodayShortsCount()
        reelsCount = prefs.getTodayReelsCount()
        blockedAttempts = prefs.getBlockedAttemptsToday()
        focusMinutesToday = prefs.getTotalFocusMinutesToday()
        sessionsToday = prefs.getCompletedSessionsToday()
        weeklyStats = prefs.getLast7DaysStats()
    }

    // Refresh immediately when returning from Android Settings
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshAllState()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Periodic live refresh
    LaunchedEffect(Unit) {
        while (true) {
            refreshAllState()
            delay(1500L)
        }
    }

    LaunchedEffect(timerRunning) {
        while (timerRunning && secondsLeft > 0) {
            delay(1000L)
            secondsLeft--
            if (secondsLeft == 0) {
                timerRunning = false
                prefs.addFocusMinutes(selectedPresetMin)
                refreshAllState()
                if (overlayEnabled && dynamicIslandOn) {
                    previewIsland.showAlert("Focus Complete! +${selectedPresetMin}m", "#10B981", 3200L)
                }
            }
        }
    }

    Scaffold(
        containerColor = BgObsidian,
        bottomBar = {
            NavigationBar(
                containerColor = Color(0xFF0A0D14),
                tonalElevation = 0.dp
            ) {
                NavTab.entries.forEach { tab ->
                    val selected = currentTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Emerald,
                            selectedTextColor = Emerald,
                            unselectedIconColor = TextSecondary,
                            unselectedTextColor = TextSecondary,
                            indicatorColor = Color(0xFF102820)
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentTab) {
                NavTab.HOME -> HomeTab(
                    serviceEnabled = serviceEnabled,
                    overlayEnabled = overlayEnabled,
                    studyMode = studyMode,
                    blockShortsReels = blockShortsReels,
                    dynamicIslandOn = dynamicIslandOn,
                    dailyLimit = dailyLimit,
                    autoBlockAtLimit = autoBlockAtLimit,
                    shortsCount = shortsCount,
                    reelsCount = reelsCount,
                    blockedAttempts = blockedAttempts,
                    focusMinutesToday = focusMinutesToday,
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
                    onChangeDailyLimit = {
                        dailyLimit = it
                        prefs.dailyReelLimit = it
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
                                accentColorHex = "#D946EF"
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
                        selectedPresetMin = mins
                        secondsLeft = mins * 60
                    },
                    onToggleRun = {
                        val next = !timerRunning
                        timerRunning = next
                        if (next && autoStudyOnTimer) {
                            studyMode = true
                            prefs.isStudyModeActive = true
                        }
                    },
                    onReset = {
                        timerRunning = false
                        secondsLeft = selectedPresetMin * 60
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
                    }
                )

                NavTab.STATS -> StatsTab(
                    shortsCount = shortsCount,
                    reelsCount = reelsCount,
                    blockedAttempts = blockedAttempts,
                    focusMinutesToday = focusMinutesToday,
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
    studyMode: Boolean,
    blockShortsReels: Boolean,
    dynamicIslandOn: Boolean,
    dailyLimit: Int,
    autoBlockAtLimit: Boolean,
    shortsCount: Int,
    reelsCount: Int,
    blockedAttempts: Int,
    focusMinutesToday: Int,
    onRequestAccessibility: () -> Unit,
    onRequestOverlay: () -> Unit,
    onToggleStudyMode: (Boolean) -> Unit,
    onToggleBlockShorts: (Boolean) -> Unit,
    onToggleDynamicIsland: (Boolean) -> Unit,
    onChangeDailyLimit: (Int) -> Unit,
    onToggleAutoBlockLimit: (Boolean) -> Unit,
    onTestIsland: () -> Unit
) {
    val totalWatched = shortsCount + reelsCount
    val limitProgress = if (dailyLimit > 0) (totalWatched.toFloat() / dailyLimit.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(targetValue = limitProgress, animationSpec = tween(500), label = "limit")
    val studyCardBorder by animateColorAsState(
        targetValue = if (studyMode) Emerald else BorderSubtle,
        animationSpec = tween(300),
        label = "studyBorder"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Premium Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "FocusGuard",
                        fontSize = 27.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = TextPrimary,
                        letterSpacing = (-0.5).sp
                    )
                    Text(
                        text = if (studyMode) "Strict Study Shield is Active" else "Beat endless scrolling. Stay sharp.",
                        fontSize = 13.sp,
                        color = if (studyMode) Emerald else TextSecondary
                    )
                }
                val allGood = serviceEnabled && overlayEnabled
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (allGood) Color(0xFF0A2B20) else Color(0xFF2B1217))
                        .border(1.dp, if (allGood) Emerald else Rose, RoundedCornerShape(50))
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (allGood) "● Protected" else "● Setup Needed",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (allGood) Emerald else Rose
                    )
                }
            }
        }

        // Permission Banners (auto-hide immediately once enabled)
        if (!serviceEnabled) {
            item {
                PermissionBanner(
                    title = "Enable Accessibility Blocker",
                    subtitle = "Tap to turn ON FocusGuard Blocker & Island",
                    icon = Icons.Default.Warning,
                    accent = Rose,
                    onClick = onRequestAccessibility
                )
            }
        }
        if (!overlayEnabled) {
            item {
                PermissionBanner(
                    title = "Enable Dynamic Island Overlay",
                    subtitle = "Allow 'Display over other apps' for live counter pill",
                    icon = Icons.Default.Layers,
                    accent = Amber,
                    onClick = onRequestOverlay
                )
            }
        }

        // Hero Strict Study Mode Card with Gradient
        item {
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                border = BorderStroke(1.5.dp, studyCardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = if (studyMode) {
                                    listOf(Color(0xFF0B2E23), Color(0xFF101928))
                                } else {
                                    listOf(Color(0xFF121826), Color(0xFF0D111C))
                                }
                            )
                        )
                        .padding(18.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(15.dp))
                                    .background(
                                        if (studyMode) Emerald.copy(alpha = 0.22f) else SurfaceElevated
                                    )
                                    .border(
                                        1.dp,
                                        if (studyMode) Emerald.copy(alpha = 0.5f) else BorderSubtle,
                                        RoundedCornerShape(15.dp)
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Shield,
                                    contentDescription = null,
                                    tint = if (studyMode) Emerald else TextSecondary,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column {
                                Text(
                                    text = "Strict Study Mode",
                                    fontSize = 17.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = TextPrimary
                                )
                                Text(
                                    text = if (studyMode) "Blocking selected apps & Shorts/Reels" else "Lock all distracting apps with 1 tap",
                                    fontSize = 12.sp,
                                    color = TextSecondary
                                )
                            }
                        }
                        Switch(
                            checked = studyMode,
                            onCheckedChange = onToggleStudyMode,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = Emerald
                            )
                        )
                    }
                }
            }
        }

        // 4-Tile Live Stats Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                MiniStatCard("Shorts", shortsCount.toString(), Rose, Modifier.weight(1f))
                MiniStatCard("Reels", reelsCount.toString(), Purple, Modifier.weight(1f))
                MiniStatCard("Blocked", blockedAttempts.toString(), Indigo, Modifier.weight(1f))
                MiniStatCard("Focus", "${focusMinutesToday}m", Emerald, Modifier.weight(1f))
            }
        }

        // Dynamic Island Control & Live Preview Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Dynamic Island Counter",
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = TextPrimary
                            )
                            Text(
                                text = "Shows live Shorts/Reels watched on top",
                                fontSize = 12.sp,
                                color = TextSecondary
                            )
                        }
                        Switch(
                            checked = dynamicIslandOn,
                            onCheckedChange = onToggleDynamicIsland
                        )
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF070A10))
                            .border(1.dp, Color(0xFF1A2234), RoundedCornerShape(16.dp))
                            .padding(vertical = 12.dp, horizontal = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(Color.Black)
                                .border(1.dp, Color(0xFF2B3548), RoundedCornerShape(50))
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(Purple)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Reels",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(Color(0xFF182235))
                                    .padding(horizontal = 8.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = if (dailyLimit > 0) "$totalWatched/$dailyLimit" else "$totalWatched watched",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Emerald
                                )
                            }
                        }

                        TextButton(onClick = onTestIsland) {
                            Text("Test Pill", color = CyanGlow, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // Shorts & Reels Blocker + Daily Quota Card
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Block, contentDescription = null, tint = Amber)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Always Block Shorts & Reels", fontWeight = FontWeight.SemiBold, color = TextPrimary)
                                Text("Keep OFF to count with Dynamic Island", fontSize = 12.sp, color = TextSecondary)
                            }
                        }
                        Switch(checked = blockShortsReels, onCheckedChange = onToggleBlockShorts)
                    }

                    HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp), color = BorderSubtle)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Daily Shorts/Reels Quota",
                            fontWeight = FontWeight.SemiBold,
                            color = TextPrimary,
                            fontSize = 14.sp
                        )
                        Text(
                            text = if (dailyLimit == 0) "Unlimited" else "$totalWatched / $dailyLimit",
                            fontWeight = FontWeight.Bold,
                            color = if (dailyLimit > 0 && totalWatched >= dailyLimit) Rose else Emerald,
                            fontSize = 14.sp
                        )
                    }

                    if (dailyLimit > 0) {
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { animatedProgress },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(50)),
                            color = when {
                                animatedProgress >= 1f -> Rose
                                animatedProgress >= 0.7f -> Amber
                                else -> Emerald
                            },
                            trackColor = SurfaceElevated
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))
                    Slider(
                        value = dailyLimit.toFloat(),
                        onValueChange = { onChangeDailyLimit((it.toInt() / 5) * 5) },
                        valueRange = 0f..100f,
                        steps = 19,
                        colors = SliderDefaults.colors(
                            thumbColor = Emerald,
                            activeTrackColor = Emerald,
                            inactiveTrackColor = SurfaceElevated
                        )
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Auto-Block at Daily Quota", fontSize = 13.5.sp, fontWeight = FontWeight.Medium, color = TextPrimary)
                            Text("Auto-exits Reels/Shorts once limit is hit", fontSize = 11.5.sp, color = TextSecondary)
                        }
                        Switch(checked = autoBlockAtLimit, onCheckedChange = onToggleAutoBlockLimit)
                    }
                }
            }
        }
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
    val progress = secondsLeft.toFloat() / totalSeconds.toFloat()
    val animatedSweep by animateFloatAsState(targetValue = progress * 360f, animationSpec = tween(400), label = "sweep")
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
                text = "Deep Focus Timer",
                fontSize = 24.sp,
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
            modifier = Modifier.size(255.dp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 15.dp.toPx()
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
                    brush = Brush.sweepGradient(listOf(Emerald, CyanGlow, Indigo, Emerald)),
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
                    fontSize = 50.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = TextPrimary
                )
                Text(
                    text = if (timerRunning) "STAY FOCUSED" else "READY TO STUDY",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (timerRunning) Emerald else TextSecondary,
                    letterSpacing = 1.6.sp
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            listOf(15, 25, 45, 60).forEach { preset ->
                val isSelected = selectedPresetMin == preset
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (isSelected) Emerald.copy(alpha = 0.2f) else SurfaceCard)
                        .border(1.dp, if (isSelected) Emerald else BorderSubtle, RoundedCornerShape(14.dp))
                        .clickable { onSelectPreset(preset) }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = "${preset}m",
                        color = if (isSelected) Emerald else TextSecondary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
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
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = if (timerRunning) Amber else Emerald),
                modifier = Modifier
                    .height(54.dp)
                    .width(166.dp)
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
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
            }

            OutlinedButton(
                onClick = onReset,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.height(54.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "Reset", tint = TextPrimary)
            }
        }

        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            border = BorderStroke(1.dp, BorderSubtle),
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
                        Text("Auto-Enable Study Mode", fontWeight = FontWeight.SemiBold, color = TextPrimary, fontSize = 14.sp)
                        Text("Blocks selected apps when timer starts", fontSize = 12.sp, color = TextSecondary)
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
    onToggleApp: (String) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showBlockedOnly by remember { mutableStateOf(false) }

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
        Text(
            text = "App Blocker",
            fontSize = 24.sp,
            fontWeight = FontWeight.ExtraBold,
            color = TextPrimary
        )
        Text(
            text = "${blockedApps.size} apps selected for Strict Study Mode",
            fontSize = 13.sp,
            color = TextSecondary
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Search installed apps...", color = TextSecondary) },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = TextSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = SurfaceCard,
                unfocusedContainerColor = SurfaceCard,
                focusedBorderColor = Emerald,
                unfocusedBorderColor = BorderSubtle,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterPill("All Apps (${installedApps.size})", !showBlockedOnly) { showBlockedOnly = false }
            FilterPill("Blocked (${blockedApps.size})", showBlockedOnly) { showBlockedOnly = true }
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
                        .clip(RoundedCornerShape(15.dp))
                        .background(if (isBlocked) Color(0xFF1A1422) else SurfaceCard)
                        .border(1.dp, if (isBlocked) Rose.copy(alpha = 0.5f) else BorderSubtle, RoundedCornerShape(15.dp))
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
                            color = TextSecondary,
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
    weeklyStats: List<DailyStat>,
    onResetToday: () -> Unit
) {
    var showConfirmReset by remember { mutableStateOf(false) }

    if (showConfirmReset) {
        AlertDialog(
            onDismissRequest = { showConfirmReset = false },
            containerColor = SurfaceCard,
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
                    Text("Your 7-day Shorts & Reels activity", fontSize = 13.sp, color = TextSecondary)
                }
                IconButton(onClick = { showConfirmReset = true }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Reset today", tint = TextSecondary)
                }
            }
        }

        item {
            val maxTotal = (weeklyStats.maxOfOrNull { it.shorts + it.reels } ?: 1).coerceAtLeast(5)
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Last 7 Days (Shorts + Reels)", fontWeight = FontWeight.Bold, color = TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            LegendDot("Shorts", Rose)
                            LegendDot("Reels", Purple)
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
                        weeklyStats.forEach { day ->
                            val total = day.shorts + day.reels
                            val barHeightFraction = (total.toFloat() / maxTotal.toFloat()).coerceIn(0.05f, 1f)
                            val shortsFraction = if (total > 0) day.shorts.toFloat() / total.toFloat() else 0.5f

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = total.toString(),
                                    fontSize = 11.sp,
                                    color = if (total > 0) TextPrimary else TextSecondary,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Column(
                                    modifier = Modifier
                                        .width(20.dp)
                                        .height((108f * barHeightFraction).dp)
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
                                                    .background(Purple)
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
                                    color = if (day.dayLabel == "Today") Emerald else TextSecondary,
                                    fontWeight = if (day.dayLabel == "Today") FontWeight.Bold else FontWeight.Normal
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                border = BorderStroke(1.dp, BorderSubtle),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Today's Breakdown", fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 16.sp)
                    StatRow("YouTube Shorts Watched", "$shortsCount videos", Rose)
                    StatRow("Instagram Reels Watched", "$reelsCount videos", Purple)
                    StatRow("Distractions Blocked", "$blockedAttempts times", Indigo)
                    StatRow("Deep Focus Completed", "$focusMinutesToday mins", Emerald)
                }
            }
        }
    }
}

@Composable
fun PermissionBanner(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = accent.copy(alpha = 0.14f)),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f)),
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(24.dp))
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.Bold, color = TextPrimary, fontSize = 14.sp)
                Text(subtitle, color = TextSecondary, fontSize = 12.sp)
            }
            Text("Fix", color = accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}

@Composable
fun MiniStatCard(label: String, value: String, accent: Color, modifier: Modifier = Modifier) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        border = BorderStroke(1.dp, BorderSubtle),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(vertical = 13.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold, color = accent)
            Spacer(modifier = Modifier.height(2.dp))
            Text(label, fontSize = 11.sp, color = TextSecondary)
        }
    }
}

@Composable
fun FilterPill(text: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (selected) Emerald.copy(alpha = 0.18f) else SurfaceCard)
            .border(1.dp, if (selected) Emerald else BorderSubtle, RoundedCornerShape(50))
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
        Text(value, color = accent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
    }
}
