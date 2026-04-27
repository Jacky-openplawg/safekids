package com.safekids.child

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar

/**
 * 规则执行服务：定期拉取规则并执行限制
 * 
 * 支持的规则类型：
 * - app_blacklist: 应用黑名单（禁用指定App）
 * - time_window: 使用时间窗口（限制可用时段）
 * - pause: 设备暂停（完全禁用设备）
 */
class RulesEnforcerService : Service() {

    companion object {
        private const val TAG = "RulesEnforcerService"
        private const val CHANNEL_ID = "safekids_rules_enforcer"
        private const val NOTIFICATION_ID = 1002
        
        // 规则检查间隔（分钟）
        private const val CHECK_INTERVAL_MINUTES = 5
        
        const val ACTION_START = "com.safekids.child.START_RULES_ENFORCER"
        const val ACTION_STOP = "com.safekids.child.STOP_RULES_ENFORCER"
        
        fun start(context: Context) {
            val intent = Intent(context, RulesEnforcerService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
        
        fun stop(context: Context) {
            val intent = Intent(context, RulesEnforcerService::class.java).apply {
                action = ACTION_STOP
            }
            context.stopService(intent)
        }
        
        fun isRunning(context: Context): Boolean {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            @Suppress("DEPRECATION")
            return manager.getRunningServices(Int.MAX_VALUE)
                .any { it.service.className == RulesEnforcerService::class.java.name }
        }
    }

    private var serviceJob: Job? = null
    private var checkCount: Int = 0
    private var lastCheckTime: Long = 0
    
    // 当前规则状态
    private var currentRules: List<RuleInfo> = emptyList()
    private var isPaused: Boolean = false
    private var blockedApps: Set<String> = emptySet()
    private var allowedTimeStart: Int = 0  // 小时 (0-23)
    private var allowedTimeEnd: Int = 24    // 小时 (0-23)

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        Log.i(TAG, "RulesEnforcerService created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        
        startForeground()
        startRulesCheckLoop()
        
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceJob?.cancel()
        Log.i(TAG, "RulesEnforcerService destroyed - Total checks: $checkCount")
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SafeKids 规则执行服务",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "检查并执行使用规则"
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun startForeground() {
        val notification = createNotification("规则检查服务", "正在检查使用规则...")
        
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun createNotification(title: String, content: String): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(title)
            .setContentText(content)
            .setSmallIcon(android.R.drawable.ic_menu_compass)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .setShowWhen(false)
            .build()
    }

    private fun updateNotification(title: String, content: String) {
        val notification = createNotification(title, content)
        val manager = getSystemService(NotificationManager::class.java)
        manager.notify(NOTIFICATION_ID, notification)
    }

    private fun startRulesCheckLoop() {
        serviceJob?.cancel()
        serviceJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                try {
                    // 检查是否已注册
                    if (ChildApp.childId == null) {
                        updateNotification("未注册", "请先注册设备")
                        delay(60_000) // 1分钟后重试
                        continue
                    }
                    
                    // 拉取规则
                    Log.d(TAG, "Fetching rules...")
                    updateNotification("正在检查规则", "获取规则配置...")
                    
                    val success = fetchAndEnforceRules()
                    checkCount++
                    lastCheckTime = System.currentTimeMillis()
                    
                    if (success) {
                        val ruleSummary = buildRuleSummary()
                        updateNotification("规则检查完成", ruleSummary)
                        Log.d(TAG, "Rules check #$checkCount completed: $ruleSummary")
                    } else {
                        updateNotification("规则检查失败", "将重试...")
                    }
                    
                    delay(CHECK_INTERVAL_MINUTES * 60_000L)
                    
                } catch (e: Exception) {
                    Log.e(TAG, "Error in rules check loop", e)
                    updateNotification("规则检查错误", e.message ?: "未知错误")
                    delay(60_000) // 出错时1分钟后重试
                }
            }
        }
    }

    /**
     * 从服务器拉取规则并执行
     */
    private suspend fun fetchAndEnforceRules(): Boolean {
        val childId = ChildApp.childId ?: return false
        
        return try {
            val response = ChildApp.api.getRules(childId)
            
            if (response.isSuccessful) {
                val rules = response.body()?.rules ?: emptyList()
                currentRules = rules.filter { it.enabled }
                
                // 执行各项规则
                enforceRules()
                
                true
            } else {
                Log.e(TAG, "Failed to fetch rules: ${response.code()}")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Network error fetching rules", e)
            false
        }
    }

    /**
     * 执行规则
     */
    private fun enforceRules() {
        val enabledRules = currentRules
        
        // 重置状态
        isPaused = false
        blockedApps = emptySet()
        allowedTimeStart = 0
        allowedTimeEnd = 24
        
        for (rule in enabledRules) {
            when (rule.type) {
                "app_blacklist" -> {
                    enforceAppBlacklist(rule)
                }
                "time_window" -> {
                    enforceTimeWindow(rule)
                }
                "pause" -> {
                    enforcePause(rule)
                }
            }
        }
        
        // 应用执行结果
        applyEnforcement()
    }

    /**
     * 执行应用黑名单规则
     */
    private fun enforceAppBlacklist(rule: RuleInfo) {
        val apps = rule.config["apps"] as? List<*>
        if (apps != null) {
            blockedApps = apps.mapNotNull { it.toString() }.toSet()
            Log.d(TAG, "App blacklist set: $blockedApps")
        }
    }

    /**
     * 执行时间窗口规则
     */
    private fun enforceTimeWindow(rule: RuleInfo) {
        val startHour = (rule.config["start_hour"] as? Number)?.toInt() ?: 0
        val endHour = (rule.config["end_hour"] as? Number)?.toInt() ?: 24
        
        allowedTimeStart = startHour
        allowedTimeEnd = endHour
        
        Log.d(TAG, "Time window set: $startHour:00 - $endHour:00")
    }

    /**
     * 执行暂停规则
     */
    private fun enforcePause(rule: RuleInfo) {
        val paused = rule.config["paused"] as? Boolean ?: false
        isPaused = paused
        
        if (paused) {
            Log.w(TAG, "Device is PAUSED by parent")
        }
    }

    /**
     * 应用执行结果
     */
    private fun applyEnforcement() {
        // 检查当前是否在允许的时间段内
        val calendar = Calendar.getInstance()
        val currentHour = calendar.get(Calendar.HOUR_OF_DAY)
        
        val isWithinTimeWindow = currentHour in allowedTimeStart until allowedTimeEnd
        
        // 判断设备是否应该被锁定
        val shouldBlock = isPaused || !isWithinTimeWindow || blockedApps.isNotEmpty()
        
        if (shouldBlock) {
            val reason = when {
                isPaused -> "设备已暂停"
                !isWithinTimeWindow -> "当前时间段($currentHour:00)不允许使用"
                blockedApps.isNotEmpty() -> "有${blockedApps.size}个应用被禁用"
                else -> "规则限制"
            }
            
            Log.w(TAG, "Device should be BLOCKED: $reason")
            
            // 通知 MainActivity 规则状态变化
            broadcastRuleStatus(shouldBlock, reason)
        } else {
            broadcastRuleStatus(false, "规则检查正常")
        }
    }

    /**
     * 广播规则状态到 UI
     */
    private fun broadcastRuleStatus(blocked: Boolean, reason: String) {
        val intent = Intent().apply {
            action = "com.safekids.child.RULES_STATUS_CHANGED"
            putExtra("blocked", blocked)
            putExtra("reason", reason)
            putStringArrayListExtra("blocked_apps", ArrayList(blockedApps))
            putExtra("allowed_start", allowedTimeStart)
            putExtra("allowed_end", allowedTimeEnd)
        }
        sendBroadcast(intent)
    }

    /**
     * 构建规则摘要
     */
    private fun buildRuleSummary(): String {
        val parts = mutableListOf<String>()
        
        if (isPaused) {
            parts.add("设备已暂停")
        }
        
        if (blockedApps.isNotEmpty()) {
            parts.add("${blockedApps.size}个应用被禁用")
        }
        
        if (allowedTimeStart != 0 || allowedTimeEnd != 24) {
            parts.add("可用时段: ${allowedTimeStart}:00-${allowedTimeEnd}:00")
        }
        
        return if (parts.isEmpty()) {
            "无限制"
        } else {
            parts.joinToString(" | ")
        }
    }

    /**
     * 获取当前规则状态（供 UI 查询）
     */
    fun getRuleStatus(): RuleStatus {
        return RuleStatus(
            isPaused = isPaused,
            blockedApps = blockedApps,
            allowedTimeStart = allowedTimeStart,
            allowedTimeEnd = allowedTimeEnd,
            currentRuleCount = currentRules.size
        )
    }
    
    data class RuleStatus(
        val isPaused: Boolean,
        val blockedApps: Set<String>,
        val allowedTimeStart: Int,
        val allowedTimeEnd: Int,
        val currentRuleCount: Int
    )
}