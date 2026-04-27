package com.safekids.parent.presentation.ui.rules

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.safekids.parent.SafeKidsApp
import com.safekids.parent.data.repository.Result
import com.safekids.parent.databinding.ActivityRulesBinding
import kotlinx.coroutines.launch

class RulesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityRulesBinding
    private var childId: String? = null
    private var familyId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityRulesBinding.inflate(layoutInflater)
        setContentView(binding.root)

        childId = intent.getStringExtra("child_id")
        familyId = intent.getStringExtra("family_id")

        setupToolbar()
        setupClickListeners()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupClickListeners() {
        binding.btnSaveTimeWindow.setOnClickListener { saveTimeWindow() }
        binding.btnSaveBlacklist.setOnClickListener { saveBlacklist() }
        binding.btnPause.setOnClickListener { setPause(true) }
        binding.btnResume.setOnClickListener { setPause(false) }
    }

    private fun saveTimeWindow() {
        val startHour = binding.etStartTime.text.toString().toIntOrNull() ?: 8
        val endHour = binding.etEndTime.text.toString().toIntOrNull() ?: 21
        val fid = familyId ?: return

        setLoading(true)
        lifecycleScope.launch {
            val config = mapOf("start_hour" to startHour, "end_hour" to endHour, "days" to listOf(0,1,2,3,4,5,6))
            val result = SafeKidsApp.instance.repository.updateRules(fid, childId, "time_window", config, true)
            setLoading(false)

            when (result) {
                is Result.Success -> Toast.makeText(this@RulesActivity, "时间段规则已保存", Toast.LENGTH_SHORT).show()
                is Result.Error -> Toast.makeText(this@RulesActivity, result.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun saveBlacklist() {
        val appsText = binding.etBlacklist.text.toString().trim()
        val apps = if (appsText.isEmpty()) emptyList() else appsText.split(",")
        val fid = familyId ?: return

        setLoading(true)
        lifecycleScope.launch {
            val config = mapOf("apps" to apps)
            val result = SafeKidsApp.instance.repository.updateRules(fid, childId, "app_blacklist", config, true)
            setLoading(false)

            when (result) {
                is Result.Success -> Toast.makeText(this@RulesActivity, "黑名单已保存", Toast.LENGTH_SHORT).show()
                is Result.Error -> Toast.makeText(this@RulesActivity, result.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun setPause(paused: Boolean) {
        val fid = familyId ?: return

        setLoading(true)
        lifecycleScope.launch {
            val config: Map<String, Any> = if (paused) {
            mapOf("paused" to true, "reason" to "家长暂停")
        } else {
            mapOf("paused" to false)
        }
            val result = SafeKidsApp.instance.repository.updateRules(fid, childId, "pause", config, paused)
            setLoading(false)

            when (result) {
                is Result.Success -> Toast.makeText(this@RulesActivity, if (paused) "已暂停" else "已恢复", Toast.LENGTH_SHORT).show()
                is Result.Error -> Toast.makeText(this@RulesActivity, result.message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun setLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
    }
}