package com.safekids.child

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * 后台服务：采集 App 使用时长并定时上报
 */
class UsageReporterService : Service() {

    companion object {
        private const val TAG = "UsageReporterService"
        private const val CHANNEL_ID = "safekids_usage_reporter"
        private const val NOTIFICATION_ID = 1001
        
        // 上报间隔（分钟）
        private const val REPORT_INTERVAL_MINUTES = 15
        
        // 上报的 API 路径
        private const val REPORT_PATH = "api/child/report"
        
        // 启动服务的 Action
        const val ACTION_START = "com.safekids.child.START_REPORTER"
        const val ACTION_STOP = "com.safekids.child.STOP_REPORTER"
        
        // 广播 Action（用于通知 UI 更新）
        const val ACTION_REPORT_SUCCESS = "com.safekids.child.REPORT_SUCCESS"
        const val ACTION_REPORT_FAILED = "com.safekids.child.REPORT_FAILED"
        
        fun start(context: Context) {
            val intent = Intent(context, UsageReporterService::class.java)
            intent.action = ACTION_START
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }
        
        fun stop(context: Context) {
            val intent = Intent(context, UsageReporterService::class.java)
            intent.action = ACTION_STOP
            context.stopService(intent)
        }
        
        fun isRunning(context: Context): Boolean {
            val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
            @Suppress("DEPRECATION")
            return manager.getRunningServices(Int.MAX_VALUE).any { it.service.className == UsageReporterService::class.java.name }
        }
    }

    private lateinit var usageCollector: UsageStatsCollector
    private var serviceJob: Job? = null
    private var lastReportTime: Long = 0
    private var reportCount: Int = 0
    private var successCount: Int = 0
    private var failureCount: Int = 0

    override fun onCreate() {
        super.onCreate()
        usageCollector = UsageStatsCollector(this)
        createNotificationChannel()
        Log.i(TAG, "Service created")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }

        // 启动前台服务
        startForeground()

        // 开始上报循环
        startReportingLoop()

        Log.i(TAG, "Service started")
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        serviceJob?.cancel()
        Log.i(TAG, "Service destroyed - Reports: $reportCount, Success: $successCount, Failed: $failureCount")
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "SafeKids 使用统计服务",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "后台采集和上报 App 使用时长"
                setShowBadge(false)
            }
            
            val manager = getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(channel)
        }
    }

    private fun startForeground() {
        val notification = createNotification("服务运行中", "等待采集数据...")
        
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
            .setSmallIcon(android.R.drawable.ic_menu_report_image)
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

    private fun startReportingLoop() {
        serviceJob?.cancel()
        serviceJob = CoroutineScope(Dispatchers.IO).launch {
            while (isActive) {
                try {
                    // 检查是否有使用统计权限
                    if (!usageCollector.hasUsageStatsPermission()) {
                        Log.w(TAG, "Usage stats permission not granted")
                        updateNotification("权限未授予", "请授予使用统计权限")
                        delay(TimeUnit.MINUTES.toMillis(1))
                        continue
                    }

                    // 检查是否已注册
                    if (ChildApp.childId == null) {
                        Log.w(TAG, "Device not registered")
                        updateNotification("未注册", "请在应用中注册设备")
                        delay(TimeUnit.MINUTES.toMillis(1))
                        continue
                    }

                    // 采集数据
                    Log.i(TAG, "Collecting usage stats...")
                    updateNotification("正在采集", "获取 App 使用时长...")
                    
                    val usageStats = usageCollector.getTodayUsageStats()
                    Log.d(TAG, "Collected ${usageStats.size} apps, total time: ${usageStats.fold(0L) { acc, e -> acc + e.duration_seconds }}s")

                    if (usageStats.isEmpty()) {
                        updateNotification("无使用数据", "等待下次采集...")
                        delay(TimeUnit.MINUTES.toMillis(REPORT_INTERVAL_MINUTES.toLong()))
                        continue
                    }

                    // 上报数据
                    Log.i(TAG, "Reporting to server...")
                    updateNotification("正在上报", "发送 ${usageStats.size} 个应用数据...")
                    
                    val success = reportUsage(usageStats)
                    
                    reportCount++
                    lastReportTime = System.currentTimeMillis()
                    
                    if (success) {
                        successCount++
                        Log.i(TAG, "Report success! Total: $successCount")
                        updateNotification(
                            "上报成功",
                            "已上报 $successCount 次 | 下次上报: ${REPORT_INTERVAL_MINUTES}分钟后"
                        )
                        
                        // 发送成功广播
                        sendBroadcast(Intent(ACTION_REPORT_SUCCESS))
                    } else {
                        failureCount++
                        Log.w(TAG, "Report failed! Total failures: $failureCount")
                        updateNotification(
                            "上报失败",
                            "失败 $failureCount 次 | 将重试..."
                        )
                        
                        // 发送失败广播
                        sendBroadcast(Intent(ACTION_REPORT_FAILED))
                    }

                    // 等待下次上报
                    delay(TimeUnit.MINUTES.toMillis(REPORT_INTERVAL_MINUTES.toLong()))
                    
                } catch (e: Exception) {
                    Log.e(TAG, "Error in reporting loop", e)
                    updateNotification("服务错误", e.message ?: "未知错误")
                    delay(TimeUnit.MINUTES.toMillis(1))
                }
            }
        }
    }

    /**
     * 上报使用数据到服务器
     */
    private suspend fun reportUsage(usageStats: List<AppUsageEntry>): Boolean {
        val childId = ChildApp.childId ?: return false
        
        val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        
        val request = SyncUsageRequest(
            child_id = childId,
            date = date,
            usage = usageStats
        )
        
        return try {
            val response = ChildApp.api.reportUsage(request)
            
            if (response.isSuccessful) {
                val body = response.body()
                Log.d(TAG, "Server response: $body")
                body?.ok == true
            } else {
                Log.e(TAG, "Server error: ${response.code()} - ${response.errorBody()?.string()}")
                false
            }
        } catch (e: Exception) {
            Log.e(TAG, "Network error", e)
            false
        }
    }
}
