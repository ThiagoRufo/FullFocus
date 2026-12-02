package com.fullfocus.app.data

import android.app.usage.UsageStatsManager
import android.content.Context
import com.fullfocus.app.model.AppUsageItem
import com.fullfocus.app.util.PermissionUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Calendar

data class DailyUsageSummary(
    val hasPermission: Boolean,
    val totalScreenTimeMs: Long = 0L,
    val distractingScreenTimeMs: Long = 0L,
    val usageByPackageMs: Map<String, Long> = emptyMap(),
    val topApps: List<AppUsageItem> = emptyList()
)

class UsageStatsRepository(
    private val context: Context,
    private val appRepository: AppRepository
) {
    fun queryTodayUsageMapSync(): Map<String, Long> {
        if (!PermissionUtils.hasUsageStatsPermission(context)) return emptyMap()
        val usageManager = context.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return emptyMap()

        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val aggregated = usageManager.queryAndAggregateUsageStats(cal.timeInMillis, System.currentTimeMillis())
            ?: return emptyMap()

        return aggregated.mapValues { (_, stats) -> stats.totalTimeInForeground }
    }

    suspend fun loadTodayUsage(
        distractingPackages: Set<String>,
        dailyBudgetsMinutes: Map<String, Int> = emptyMap()
    ): DailyUsageSummary = withContext(Dispatchers.IO) {
        if (!PermissionUtils.hasUsageStatsPermission(context)) {
            return@withContext DailyUsageSummary(hasPermission = false)
        }

        val usageMap = queryTodayUsageMapSync()
        if (usageMap.isEmpty()) {
            return@withContext DailyUsageSummary(hasPermission = true)
        }

        val ownPackage = context.packageName
        val items = usageMap.entries
            .filter { (pkg, ms) -> ms >= 30_000L && pkg != ownPackage }
            .map { (pkg, ms) ->
                AppUsageItem(
                    packageName = pkg,
                    appName = appRepository.getAppLabel(pkg),
                    totalTimeMs = ms,
                    isDistracting = pkg in distractingPackages,
                    dailyBudgetMinutes = dailyBudgetsMinutes[pkg] ?: 0
                )
            }
            .sortedByDescending { it.totalTimeMs }

        val totalMs = items.sumOf { it.totalTimeMs }
        val distractingMs = items.filter { it.isDistracting }.sumOf { it.totalTimeMs }

        DailyUsageSummary(
            hasPermission = true,
            totalScreenTimeMs = totalMs,
            distractingScreenTimeMs = distractingMs,
            usageByPackageMs = usageMap,
            topApps = items.take(12)
        )
    }
}
