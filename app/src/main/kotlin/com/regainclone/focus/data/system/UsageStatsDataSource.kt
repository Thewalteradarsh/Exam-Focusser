package com.regainclone.focus.data.system

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.PackageManager
import com.regainclone.focus.domain.model.AppUsageSummary
import com.regainclone.focus.domain.model.DailyScreenTimePoint
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

class UsageStatsDataSource(
    private val context: Context,
    private val installedAppsDataSource: InstalledAppsDataSource
) {
    private val usageStatsManager =
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager

    fun getTodayUsageByPackage(targetPackages: Set<String>? = null): Map<String, Int> {
        if (targetPackages != null && targetPackages.isEmpty()) return emptyMap()
        val zone = ZoneId.systemDefault()
        val startOfDay = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        return computePackageForegroundDurationsMs(startOfDay, now, targetPackages)
            .mapValues { (_, ms) -> (ms / 60_000L).toInt() }
    }

    fun getTodayPackageUsageMinutes(packageName: String): Int {
        val zone = ZoneId.systemDefault()
        val startOfDay = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        val ms = computePackageForegroundDurationsMs(startOfDay, now)[packageName] ?: 0L
        return (ms / 60_000L).toInt()
    }

    fun getSevenDayScreenTime(): List<DailyScreenTimePoint> {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val result = ArrayList<DailyScreenTimePoint>(7)

        for (offset in 6 downTo 0) {
            val day = today.minusDays(offset.toLong())
            val startMs = day.atStartOfDay(zone).toInstant().toEpochMilli()
            val endMs = if (offset == 0) {
                System.currentTimeMillis()
            } else {
                day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1L
            }

            val perPkgMs = computePackageForegroundDurationsMs(startMs, endMs)
            var totalMs = 0L
            var productiveMs = 0L
            var distractedMs = 0L

            for ((pkg, ms) in perPkgMs) {
                if (pkg == context.packageName || pkg == "com.android.systemui") continue
                totalMs += ms
                if (installedAppsDataSource.isPackageProductive(pkg)) {
                    productiveMs += ms
                } else {
                    distractedMs += ms
                }
            }

            result.add(
                DailyScreenTimePoint(
                    dayLabel = day.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()),
                    totalMinutes = (totalMs / 60_000L).toInt(),
                    productiveMinutes = (productiveMs / 60_000L).toInt(),
                    distractedMinutes = (distractedMs / 60_000L).toInt(),
                    dateEpochMs = startMs
                )
            )
        }
        return result
    }

    fun getTopUsedAppsToday(limit: Int = 8): List<AppUsageSummary> {
        val pm = context.packageManager
        val todayMap = getTodayUsageByPackage()
        return todayMap.entries
            .filter { (pkg, mins) -> mins > 0 && pkg != context.packageName && pkg != "com.android.systemui" }
            .sortedByDescending { it.value }
            .take(limit)
            .map { (pkg, mins) ->
                val label = resolveAppLabel(pm, pkg)
                AppUsageSummary(
                    packageName = pkg,
                    appName = label,
                    minutesUsed = mins,
                    isProductive = installedAppsDataSource.isPackageProductive(pkg, label)
                )
            }
    }

    private fun resolveAppLabel(pm: PackageManager, pkg: String): String {
        return runCatching {
            val info = pm.getApplicationInfo(pkg, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrDefault(pkg.substringAfterLast('.'))
    }

    private fun computePackageForegroundDurationsMs(
        startMs: Long,
        endMs: Long,
        targetPackages: Set<String>? = null
    ): Map<String, Long> {
        if (endMs <= startMs) return emptyMap()
        val totals = HashMap<String, Long>()
        val activeStarts = HashMap<String, Long>()

        val events = runCatching { usageStatsManager.queryEvents(startMs, endMs) }.getOrNull()
        val event = UsageEvents.Event()

        if (events != null) {
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val pkg = event.packageName ?: continue
                if (targetPackages != null && !targetPackages.contains(pkg)) continue
                when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> {
                        activeStarts[pkg] = event.timeStamp
                    }
                    UsageEvents.Event.ACTIVITY_PAUSED,
                    UsageEvents.Event.ACTIVITY_STOPPED -> {
                        val started = activeStarts.remove(pkg)
                        if (started != null && event.timeStamp > started) {
                            totals[pkg] = (totals[pkg] ?: 0L) + (event.timeStamp - started)
                        }
                    }
                }
            }
            for ((pkg, started) in activeStarts) {
                if (endMs > started) {
                    totals[pkg] = (totals[pkg] ?: 0L) + (endMs - started)
                }
            }
        }

        if (totals.isEmpty()) {
            val stats = runCatching {
                usageStatsManager.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs)
            }.getOrNull().orEmpty()
            for (stat in stats) {
                if (targetPackages != null && !targetPackages.contains(stat.packageName)) continue
                val fg = stat.totalTimeInForeground
                if (fg > 0L && stat.lastTimeUsed >= startMs) {
                    totals[stat.packageName] = maxOf(totals[stat.packageName] ?: 0L, fg)
                }
            }
        }

        return totals
    }
}

