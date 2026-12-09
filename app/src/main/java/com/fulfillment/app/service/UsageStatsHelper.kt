package com.fulfillment.app.service

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import java.time.LocalDate
import java.time.ZoneId

data class AppUsageSummary(
    val packageName: String,
    val appName: String,
    val totalTimeMs: Long,
    val isShortFormApp: Boolean
) {
    val totalMinutes: Long get() = totalTimeMs / 60_000L
    val totalHours: Double get() = totalTimeMs / 3_600_000.0
}

data class DailyUsageBreakdown(
    val totalScreenTimeMs: Long,
    val perAppUsage: List<AppUsageSummary>
)

object UsageStatsHelper {

    private val SHORT_FORM_PACKAGES = setOf(
        "com.instagram.android",
        "com.google.android.youtube",
        "com.zhiliaoapp.musically",
        "com.ss.android.ugc.trill",
        "com.snapchat.android",
        "com.facebook.katana",
        "com.reddit.frontpage"
    )

    fun getTodayUsage(context: Context): DailyUsageBreakdown {
        val zone = ZoneId.systemDefault()
        val startOfDayMs = LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMs = System.currentTimeMillis()
        return queryUsageBetween(context, startOfDayMs, nowMs)
    }

    fun getUsageForLastDays(context: Context, days: Int): DailyUsageBreakdown {
        val zone = ZoneId.systemDefault()
        val startMs = LocalDate.now(zone).minusDays((days - 1).toLong())
            .atStartOfDay(zone).toInstant().toEpochMilli()
        val nowMs = System.currentTimeMillis()
        return queryUsageBetween(context, startMs, nowMs)
    }

    /**
     * Computes accurate foreground usage duration per app using UsageEvents transitions.
     */
    fun queryUsageBetween(context: Context, startMs: Long, endMs: Long): DailyUsageBreakdown {
        if (!PermissionHelper.hasUsageStatsPermission(context)) {
            return DailyUsageBreakdown(0L, emptyList())
        }

        val usm = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = usm.queryEvents(startMs, endMs) ?: return DailyUsageBreakdown(0L, emptyList())

        val activeClasses = mutableMapOf<String, MutableSet<String>>()
        val pkgStartMs = mutableMapOf<String, Long>()
        val accumulatedMs = mutableMapOf<String, Long>()
        val event = UsageEvents.Event()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val pkg = event.packageName ?: continue
            val cls = event.className ?: "_default_"
            when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED,
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_FOREGROUND -> {
                    val classes = activeClasses.getOrPut(pkg) { mutableSetOf() }
                    classes.add(cls)
                    if (pkg !in pkgStartMs) {
                        pkgStartMs[pkg] = event.timeStamp
                    }
                }
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED,
                @Suppress("DEPRECATION")
                UsageEvents.Event.MOVE_TO_BACKGROUND -> {
                    val classes = activeClasses[pkg]
                    classes?.remove(cls)
                    if (classes == null || classes.isEmpty()) {
                        activeClasses.remove(pkg)
                        val start = pkgStartMs.remove(pkg)
                        if (start != null && event.timeStamp > start) {
                            accumulatedMs[pkg] = (accumulatedMs[pkg] ?: 0L) + (event.timeStamp - start)
                        }
                    }
                }
            }
        }

        // Account for currently active foreground app up to endMs
        pkgStartMs.forEach { (pkg, start) ->
            if (endMs > start) {
                accumulatedMs[pkg] = (accumulatedMs[pkg] ?: 0L) + (endMs - start)
            }
        }

        // Fallback for multi-day windows if raw UsageEvents were purged by the OS
        if (accumulatedMs.isEmpty() && (endMs - startMs) > 24 * 60 * 60 * 1000L) {
            val statsList = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, startMs, endMs)
            statsList?.forEach { stat ->
                if (stat.totalTimeInForeground > 0L) {
                    accumulatedMs[stat.packageName] =
                        (accumulatedMs[stat.packageName] ?: 0L) + stat.totalTimeInForeground
                }
            }
        }

        val pm = context.packageManager
        val summaries = accumulatedMs.entries
            .filter { (pkg, ms) ->
                ms >= 10_000L && pkg != context.packageName && isLaunchableOrUserApp(pm, pkg)
            }
            .map { (pkg, ms) ->
                AppUsageSummary(
                    packageName = pkg,
                    appName = resolveAppName(pm, pkg),
                    totalTimeMs = ms,
                    isShortFormApp = pkg in SHORT_FORM_PACKAGES
                )
            }
            .sortedByDescending { it.totalTimeMs }

        val totalMs = summaries.sumOf { it.totalTimeMs }
        return DailyUsageBreakdown(totalScreenTimeMs = totalMs, perAppUsage = summaries)
    }

    fun resolveAppName(pm: PackageManager, packageName: String): String {
        return runCatching {
            val info = pm.getApplicationInfo(packageName, 0)
            pm.getApplicationLabel(info).toString()
        }.getOrElse { packageName }
    }

    private fun isLaunchableOrUserApp(pm: PackageManager, packageName: String): Boolean {
        if (pm.getLaunchIntentForPackage(packageName) != null) return true
        return runCatching {
            val info = pm.getApplicationInfo(packageName, 0)
            (info.flags and ApplicationInfo.FLAG_SYSTEM) == 0
        }.getOrDefault(false)
    }
}
