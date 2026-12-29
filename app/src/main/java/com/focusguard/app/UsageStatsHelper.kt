package com.focusguard.app

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.util.Calendar

data class AppUsageRecord(
    val packageName: String,
    val minutesToday: Int
)

object UsageStatsHelper {

    fun hasUsageStatsPermission(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun getTodayUsageMinutesMap(context: Context): Map<String, Int> {
        if (!hasUsageStatsPermission(context)) return emptyMap()
        return try {
            val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            val cal = Calendar.getInstance().apply {
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val start = cal.timeInMillis
            val end = System.currentTimeMillis()
            val stats = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, start, end)
            val result = mutableMapOf<String, Long>()
            if (stats != null) {
                for (s in stats) {
                    if (s.totalTimeInForeground > 0L) {
                        result[s.packageName] = (result[s.packageName] ?: 0L) + s.totalTimeInForeground
                    }
                }
            }
            result.mapValues { (it.value / 60000L).toInt() }
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun getTopUsedAppsToday(context: Context, maxCount: Int = 5): List<AppUsageRecord> {
        val map = getTodayUsageMinutesMap(context)
        return map.entries
            .filter { it.key != context.packageName && it.value > 0 }
            .sortedByDescending { it.value }
            .take(maxCount)
            .map { AppUsageRecord(it.key, it.value) }
    }
}
