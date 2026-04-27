package com.safekids.child

import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var layoutRegister: LinearLayout
    private lateinit var layoutMain: ScrollView
    private lateinit var tvStatus: TextView
    private lateinit var tvRules: TextView
    private lateinit var tvServiceStatus: TextView
    private lateinit var tvUsagePreview: TextView
    private lateinit var tvRulesStatus: TextView
    private lateinit var btnRegister: Button
    private lateinit var btnRequestUnlock: Button
    private lateinit var btnSyncUsage: Button
    private lateinit var btnStartService: Button
    private lateinit var btnStopService: Button
    private lateinit var btnCheckPermission: Button
    private lateinit var btnPreviewUsage: Button
    private lateinit var btnStartRulesService: Button
    private lateinit var btnStopRulesService: Button
    
    private var isRegistered = false
    private lateinit var usageCollector: UsageStatsCollector
    
    // 当前规则状态
    private var isDeviceBlocked = false
    private var blockedReason = ""

    // 服务状态广播接收器
    private val serviceStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                UsageReporterService.ACTION_REPORT_SUCCESS -> {
                    Toast.makeText(this@MainActivity, "使用数据上报成功", Toast.LENGTH_SHORT).show()
                    updateServiceStatus()
                }
                UsageReporterService.ACTION_REPORT_FAILED -> {
                    Toast.makeText(this@MainActivity, "上报失败，将自动重试", Toast.LENGTH_SHORT).show()
                    updateServiceStatus()
                }
            }
        }
    }
    
    // 规则状态变化接收器
    private val rulesStatusReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "com.safekids.child.RULES_STATUS_CHANGED") {
                isDeviceBlocked = intent.getBooleanExtra("blocked", false)
                blockedReason = intent.getStringExtra("reason") ?: ""
                updateRulesStatus()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        usageCollector = UsageStatsCollector(this)

        initViews()
        checkRegistration()
        setupClickListeners()
        registerReceivers()
    }

    override fun onResume() {
        super.onResume()
        checkPermissionAndServiceStatus()
        updateRulesStatus()
    }

    override fun onDestroy() {
        unregisterReceiver(serviceStatusReceiver)
        unregisterReceiver(rulesStatusReceiver)
        super.onDestroy()
    }

    private fun initViews() {
        layoutRegister = findViewById(R.id.layoutRegister)
        layoutMain = findViewById(R.id.layoutMain)
        tvStatus = findViewById(R.id.tvStatus)
        tvRules = findViewById(R.id.tvRules)
        
        // 服务状态
        tvServiceStatus = findViewById(R.id.tvServiceStatus)
        tvRulesStatus = findViewById(R.id.tvRulesStatus)
        tvUsagePreview = findViewById(R.id.tvUsagePreview)
        
        // 按钮
        btnRegister = findViewById(R.id.btnRegister)
        btnRequestUnlock = findViewById(R.id.btnRequestUnlock)
        btnSyncUsage = findViewById(R.id.btnSyncUsage)
        
        // 使用统计服务按钮
        btnStartService = findViewById(R.id.btnStartService)
        btnStopService = findViewById(R.id.btnStopService)
        btnCheckPermission = findViewById(R.id.btnCheckPermission)
        btnPreviewUsage = findViewById(R.id.btnPreviewUsage)
        
        // 规则执行服务按钮
        btnStartRulesService = findViewById(R.id.btnStartRulesService)
        btnStopRulesService = findViewById(R.id.btnStopRulesService)
    }

    private fun checkRegistration() {
        isRegistered = ChildApp.childId != null && ChildApp.deviceToken != null
        updateUI()
    }

    private fun updateUI() {
        if (isRegistered) {
            layoutRegister.visibility = View.GONE
            layoutMain.visibility = View.VISIBLE
            tvStatus.text = "设备已注册: ${ChildApp.childId}"
            loadRules()
            updateServiceStatus()
            updateRulesStatus()
        } else {
            layoutRegister.visibility = View.VISIBLE
            layoutMain.visibility = View.GONE
        }
    }

    private fun setupClickListeners() {
        btnRegister.setOnClickListener { showRegisterDialog() }
        btnRequestUnlock.setOnClickListener { showUnlockRequestDialog() }
        btnSyncUsage.setOnClickListener { syncUsage() }
        
        // 使用统计服务
        btnStartService.setOnClickListener { startReporterService() }
        btnStopService.setOnClickListener { stopReporterService() }
        btnCheckPermission.setOnClickListener { checkUsageStatsPermission() }
        btnPreviewUsage.setOnClickListener { previewUsageData() }
        
        // 规则执行服务
        btnStartRulesService.setOnClickListener { startRulesEnforcerService() }
        btnStopRulesService.setOnClickListener { stopRulesEnforcerService() }
    }

    private fun registerReceivers() {
        val serviceFilter = IntentFilter()
        serviceFilter.addAction(UsageReporterService.ACTION_REPORT_SUCCESS)
        serviceFilter.addAction(UsageReporterService.ACTION_REPORT_FAILED)
        registerReceiver(serviceStatusReceiver, serviceFilter)
        
        val rulesFilter = IntentFilter()
        rulesFilter.addAction("com.safekids.child.RULES_STATUS_CHANGED")
        registerReceiver(rulesStatusReceiver, rulesFilter)
    }

    private fun checkPermissionAndServiceStatus() {
        val hasPermission = usageCollector.hasUsageStatsPermission()
        btnCheckPermission.text = if (hasPermission) "权限已授予 ✓" else "授予使用统计权限"
        btnCheckPermission.isEnabled = !hasPermission
        
        updateServiceStatus()
        updateRulesStatus()
    }

    private fun updateServiceStatus() {
        val isRunning = UsageReporterService.isRunning(this)
        val hasPermission = usageCollector.hasUsageStatsPermission()
        
        if (!isRegistered) {
            tvServiceStatus.text = "请先注册设备"
            btnStartService.isEnabled = false
            btnStopService.isEnabled = false
            return
        }
        
        if (!hasPermission) {
            tvServiceStatus.text = "⚠️ 请授予使用统计权限后启动服务"
            btnStartService.isEnabled = false
            btnStopService.isEnabled = false
            return
        }
        
        if (isRunning) {
            tvServiceStatus.text = "🟢 上报服务运行中 - 每15分钟自动上报"
            btnStartService.visibility = View.GONE
            btnStopService.visibility = View.VISIBLE
        } else {
            tvServiceStatus.text = "⚪ 上报服务未启动"
            btnStartService.visibility = View.VISIBLE
            btnStopService.visibility = View.GONE
        }
    }
    
    private fun updateRulesStatus() {
        val isRunning = RulesEnforcerService.isRunning(this)
        
        if (!isRegistered) {
            tvRulesStatus.text = "请先注册设备"
            btnStartRulesService.isEnabled = false
            btnStopRulesService.isEnabled = false
            return
        }
        
        if (isRunning) {
            if (isDeviceBlocked) {
                tvRulesStatus.text = "🔴 设备已限制: $blockedReason"
            } else {
                tvRulesStatus.text = "🟢 规则服务运行中 - $blockedReason"
            }
            btnStartRulesService.visibility = View.GONE
            btnStopRulesService.visibility = View.VISIBLE
        } else {
            tvRulesStatus.text = "⚪ 规则服务未启动"
            btnStartRulesService.visibility = View.VISIBLE
            btnStopRulesService.visibility = View.GONE
        }
    }

    // ==================== 权限和服务操作 ====================

    private fun checkUsageStatsPermission() {
        if (usageCollector.hasUsageStatsPermission()) {
            Toast.makeText(this, "权限已授予", Toast.LENGTH_SHORT).show()
            return
        }
        
        AlertDialog.Builder(this)
            .setTitle("需要使用统计权限")
            .setMessage("SafeKids 需要访问应用使用统计来采集使用时长。\n\n请在设置中授予「使用统计」权限。")
            .setPositiveButton("去设置") { _, _ ->
                openUsageStatsSettings()
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun openUsageStatsSettings() {
        val intent = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
        startActivity(intent)
    }

    private fun startReporterService() {
        if (!usageCollector.hasUsageStatsPermission()) {
            Toast.makeText(this, "请先授予使用统计权限", Toast.LENGTH_LONG).show()
            checkUsageStatsPermission()
            return
        }
        
        UsageReporterService.start(this)
        Toast.makeText(this, "上报服务已启动", Toast.LENGTH_SHORT).show()
        
        lifecycleScope.launch {
            Thread.sleep(500)
            updateServiceStatus()
        }
    }

    private fun stopReporterService() {
        UsageReporterService.stop(this)
        Toast.makeText(this, "上报服务已停止", Toast.LENGTH_SHORT).show()
        updateServiceStatus()
    }
    
    private fun startRulesEnforcerService() {
        RulesEnforcerService.start(this)
        Toast.makeText(this, "规则服务已启动", Toast.LENGTH_SHORT).show()
        
        lifecycleScope.launch {
            Thread.sleep(500)
            updateRulesStatus()
        }
    }
    
    private fun stopRulesEnforcerService() {
        RulesEnforcerService.stop(this)
        Toast.makeText(this, "规则服务已停止", Toast.LENGTH_SHORT).show()
        updateRulesStatus()
    }

    private fun previewUsageData() {
        if (!usageCollector.hasUsageStatsPermission()) {
            Toast.makeText(this, "请先授予使用统计权限", Toast.LENGTH_LONG).show()
            checkUsageStatsPermission()
            return
        }
        
        lifecycleScope.launch {
            try {
                val summary = usageCollector.getUsageSummary()
                tvUsagePreview.text = summary
            } catch (e: Exception) {
                tvUsagePreview.text = "获取数据失败: ${e.message}"
            }
        }
    }

    // ==================== 注册和规则 ====================

    private fun showRegisterDialog() {
        val input = TextInputEditText(this)
        input.hint = "输入孩子ID (从家长端获取)"

        AlertDialog.Builder(this)
            .setTitle("注册设备")
            .setView(input)
            .setPositiveButton("注册") { _, _ ->
                val childId = input.text.toString().trim()
                if (childId.isNotEmpty()) registerDevice(childId)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun registerDevice(childId: String) {
        lifecycleScope.launch {
            val deviceToken = android.provider.Settings.Secure.getString(
                contentResolver, android.provider.Settings.Secure.ANDROID_ID
            )

            try {
                val res = ChildApp.api.registerDevice(RegisterDeviceRequest(childId, deviceToken))
                if (res.isSuccessful && res.body()?.ok == true) {
                    ChildApp.instance.saveDeviceInfo(deviceToken, childId)
                    isRegistered = true
                    updateUI()
                    Toast.makeText(this@MainActivity, "注册成功", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@MainActivity, "注册失败", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "网络错误: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun loadRules() {
        val childId = ChildApp.childId ?: return
        lifecycleScope.launch {
            try {
                val res = ChildApp.api.getRules(childId)
                if (res.isSuccessful) displayRules(res.body()?.rules ?: emptyList())
            } catch (_: Exception) {}
        }
    }

    private fun displayRules(rules: List<RuleInfo>) {
        val enabledRules = rules.filter { it.enabled }
        if (enabledRules.isEmpty()) {
            tvRules.text = "暂无规则限制"
        } else {
            val sb = StringBuilder()
            enabledRules.forEach { rule ->
                when (rule.type) {
                    "app_blacklist" -> {
                        val apps = (rule.config["apps"] as? List<*>)?.map { it.toString() } ?: emptyList()
                        sb.append("🚫 黑名单: ${apps.joinToString(", ")}\n")
                    }
                    "time_window" -> {
                        val start = (rule.config["start_hour"] as? Number)?.toInt() ?: 0
                        val end = (rule.config["end_hour"] as? Number)?.toInt() ?: 24
                        sb.append("⏰ 可用时段: ${start}:00 - ${end}:00\n")
                    }
                    "pause" -> {
                        if (rule.config["paused"] == true) sb.append("⛔ 设备已暂停\n")
                    }
                }
            }
            tvRules.text = sb.toString()
        }
    }

    private fun showUnlockRequestDialog() {
        val view = layoutInflater.inflate(R.layout.dialog_unlock_request, null)
        val reasonInput = view.findViewById<TextInputEditText>(R.id.etReason)
        val minutesInput = view.findViewById<TextInputEditText>(R.id.etMinutes)

        AlertDialog.Builder(this)
            .setTitle("申请解锁时间")
            .setView(view)
            .setPositiveButton("发送申请") { _, _ ->
                val reason = reasonInput.text.toString().trim()
                val minutes = minutesInput.text.toString().toIntOrNull() ?: 30
                if (reason.isNotEmpty()) sendUnlockRequest(reason, minutes)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun sendUnlockRequest(reason: String, minutes: Int) {
        val childId = ChildApp.childId ?: return
        lifecycleScope.launch {
            try {
                val res = ChildApp.api.requestUnlock(UnlockRequestRequest(childId, reason, minutes))
                if (res.isSuccessful) {
                    Toast.makeText(this@MainActivity, "申请已发送", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this@MainActivity, "发送失败", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "网络错误", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun syncUsage() {
        val childId = ChildApp.childId ?: return
        
        if (!usageCollector.hasUsageStatsPermission()) {
            Toast.makeText(this, "请先授予使用统计权限", Toast.LENGTH_LONG).show()
            checkUsageStatsPermission()
            return
        }
        
        lifecycleScope.launch {
            try {
                val usage = usageCollector.getTodayUsageStats()
                val date = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
                val res = ChildApp.api.syncUsage(SyncUsageRequest(childId, date, usage))
                if (res.isSuccessful) {
                    Toast.makeText(this@MainActivity, "用量已同步 (${usage.size} 个应用)", Toast.LENGTH_SHORT).show()
                    previewUsageData()
                }
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "同步失败: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }
}