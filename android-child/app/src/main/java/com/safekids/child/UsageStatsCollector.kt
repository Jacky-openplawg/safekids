package com.safekids.child

import android.app.usage.UsageStats
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.util.Log
import java.util.Calendar
import java.util.concurrent.TimeUnit

/**
 * 使用 UsageStatsManager 采集 App 使用时长
 */
class UsageStatsCollector(private val context: Context) {

    companion object {
        private const val TAG = "UsageStatsCollector"
        
        // App 分类映射
        private val CATEGORY_MAP = mapOf(
            // 社交
            "com.tencent.mm" to "社交",
            "com.tencent.mobileqq" to "社交",
            "com.tencent.tim" to "社交",
            "com.instagram.android" to "社交",
            "com.facebook.katana" to "社交",
            "com.twitter.android" to "社交",
            "com.whatsapp" to "社交",
            "com.telegram.messenger" to "社交",
            "com.discord" to "社交",
            "com.snapchat.android" to "社交",
            "com.sina.weibo" to "社交",
            "com.zhihu.android" to "社交",
            
            // 娱乐
            "com.google.android.youtube" to "娱乐",
            "com.bilibili" to "娱乐",
            "com.netease.cloudmusic" to "娱乐",
            "com.tencent.qqmusic" to "娱乐",
            "com.kugou.android" to "娱乐",
            "com.douyin.app" to "娱乐",
            "com.ss.android.ugc.aweme" to "娱乐",  // 抖音
            "com.smile.gifmaker" to "娱乐",  // 快手
            "com.netflix.mediaclient" to "娱乐",
            "com.spotify.music" to "娱乐",
            "com.tencent.qqlive" to "娱乐",  // 腾讯视频
            "com.youku.phone" to "娱乐",
            "tv.danmaku.bili" to "娱乐",  // B站
            
            // 游戏
            "com.tencent.tmgp.sgame" to "游戏",  // 王者荣耀
            "com.tencent.tmgp.pubgmhd" to "游戏",  // 和平精英
            "com.tencent.game" to "游戏",
            "com.mojang.minecraftpe" to "游戏",
            
            // 教育
            "com.baidu.wenku" to "教育",
            "com.zhihu.android" to "教育",
            "com.xuetangx" to "教育",
            
            // 工具
            "com.android.chrome" to "工具",
            "com.baidu.searchbox" to "工具",
            "com.sogou.search" to "工具",
        )
    }

    private val usageStatsManager: UsageStatsManager = 
        context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
    
    private val packageManager: PackageManager = context.packageManager

    /**
     * 检查是否有使用统计权限
     */
    fun hasUsageStatsPermission(): Boolean {
        val currentTime = System.currentTimeMillis()
        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            currentTime - 1000 * 60,
            currentTime
        )
        return stats != null && stats.isNotEmpty()
    }

    /**
     * 获取今天的 App 使用统计
     */
    fun getTodayUsageStats(): List<AppUsageEntry> {
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startTime = calendar.timeInMillis
        val endTime = System.currentTimeMillis()

        return getUsageStatsForRange(startTime, endTime)
    }

    /**
     * 获取过去 N 小时的 App 使用统计
     */
    fun getUsageStatsForPastHours(hours: Int): List<AppUsageEntry> {
        val endTime = System.currentTimeMillis()
        val startTime = endTime - TimeUnit.HOURS.toMillis(hours.toLong())
        return getUsageStatsForRange(startTime, endTime)
    }

    /**
     * 获取指定时间范围的 App 使用统计
     */
    fun getUsageStatsForRange(startTime: Long, endTime: Long): List<AppUsageEntry> {
        val usageStatsList = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startTime,
            endTime
        )

        if (usageStatsList.isNullOrEmpty()) {
            Log.d(TAG, "No usage stats found for range")
            return emptyList()
        }

        // 聚合每个 App 的使用时间
        val appUsageMap = mutableMapOf<String, Long>()
        
        for (usageStats in usageStatsList) {
            val packageName = usageStats.packageName
            val totalTime = usageStats.totalTimeInForeground
            
            // 过滤掉系统应用和本应用
            if (shouldFilterApp(packageName)) continue
            if (totalTime < TimeUnit.SECONDS.toMillis(5)) continue  // 过滤掉使用时间少于5秒的
            
            appUsageMap[packageName] = (appUsageMap[packageName] ?: 0L) + totalTime
        }

        // 转换为 AppUsageEntry 列表
        return appUsageMap.map { (packageName, duration) ->
            val category = categorizeApp(packageName)
            AppUsageEntry(
                app_bundle = packageName,
                duration_seconds = TimeUnit.MILLISECONDS.toSeconds(duration),
                category = category
            )
        }.sortedByDescending { it.duration_seconds }
    }

    /**
     * 获取 App 名称
     */
    fun getAppName(packageName: String): String {
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        } catch (e: PackageManager.NameNotFoundException) {
            packageName
        }
    }

    /**
     * 判断是否应该过滤该应用
     */
    private fun shouldFilterApp(packageName: String): Boolean {
        // 过滤掉本应用
        if (packageName == context.packageName) return true
        
        // 过滤掉系统应用
        return try {
            val appInfo = packageManager.getApplicationInfo(packageName, 0)
            (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
        } catch (e: PackageManager.NameNotFoundException) {
            true
        }
    }

    /**
     * 应用分类
     */
    private fun categorizeApp(packageName: String): String {
        // 先查映射表
        CATEGORY_MAP[packageName]?.let { return it }
        
        // 根据包名前缀推断
        return when {
            packageName.contains("game", ignoreCase = true) -> "游戏"
            packageName.contains("music", ignoreCase = true) -> "娱乐"
            packageName.contains("video", ignoreCase = true) -> "娱乐"
            packageName.contains("camera", ignoreCase = true) -> "工具"
            packageName.contains("browser", ignoreCase = true) -> "工具"
            packageName.contains("mail", ignoreCase = true) -> "工具"
            packageName.contains("map", ignoreCase = true) -> "工具"
            packageName.contains("weather", ignoreCase = true) -> "工具"
            packageName.contains("calendar", ignoreCase = true) -> "工具"
            packageName.contains("calculator", ignoreCase = true) -> "工具"
            packageName.contains("clock", ignoreCase = true) -> "工具"
            packageName.contains("settings", ignoreCase = true) -> "工具"
            packageName.contains("store", ignoreCase = true) -> "工具"
            else -> "其他"
        }
    }

    /**
     * 获取使用统计摘要（用于日志和调试）
     */
    fun getUsageSummary(): String {
        val stats = getTodayUsageStats()
        if (stats.isEmpty()) return "今日暂无使用数据"
        
        val totalSeconds = stats.sumOf { it.duration_seconds }
        val totalMinutes = TimeUnit.SECONDS.toMinutes(totalSeconds)
        val totalHours = totalMinutes / 60
        val remainingMinutes = totalMinutes % 60
        
        val sb = StringBuilder()
        sb.append("今日总使用时长: ${totalHours}小时${remainingMinutes}分钟\n")
        sb.append("应用数量: ${stats.size}\n")
        sb.append("Top 5:\n")
        stats.take(5).forEach { entry ->
            val minutes = entry.duration_seconds / 60
            sb.append("  ${getAppName(entry.app_bundle)}: ${minutes}分钟 (${entry.category})\n")
        }
        
        return sb.toString()
    }
}