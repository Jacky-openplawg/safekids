package com.safekids.child

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

/**
 * 开机自启动接收器
 */
class BootReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "BootReceiver"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED || 
            intent.action == "android.intent.action.QUICKBOOT_POWERON") {
            
            Log.i(TAG, "Boot completed received")
            
            // 检查是否已注册
            if (ChildApp.childId != null && ChildApp.deviceToken != null) {
                Log.i(TAG, "Device registered, starting services")
                
                // 启动使用统计上报服务
                UsageReporterService.start(context)
                
                // 启动规则执行服务
                RulesEnforcerService.start(context)
            } else {
                Log.w(TAG, "Device not registered, skipping service start")
            }
        }
    }
}