package com.safekids.parent.presentation.ui.report

import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.safekids.parent.SafeKidsApp
import com.safekids.parent.data.repository.Result
import com.safekids.parent.databinding.ActivityDailyReportBinding
import com.safekids.parent.domain.model.AppUsage
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

class DailyReportActivity : AppCompatActivity() {

    private lateinit var binding: ActivityDailyReportBinding
    private var childId: String? = null
    private var childName: String? = null
    private var currentDate: String = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityDailyReportBinding.inflate(layoutInflater)
        setContentView(binding.root)

        childId = intent.getStringExtra("child_id")
        childName = intent.getStringExtra("child_name")

        setupToolbar()
        setupDateNavigation()
        loadReport()
    }

    private fun setupToolbar() {
        binding.toolbar.title = "${childName ?: "孩子"}的使用报告"
        binding.toolbar.setNavigationOnClickListener { finish() }
    }

    private fun setupDateNavigation() {
        binding.tvDate.text = formatDate(currentDate)
        binding.btnPrevDay.setOnClickListener {
            currentDate = prevDay(currentDate)
            binding.tvDate.text = formatDate(currentDate)
            loadReport()
        }
        binding.btnNextDay.setOnClickListener {
            currentDate = nextDay(currentDate)
            binding.tvDate.text = formatDate(currentDate)
            loadReport()
        }
        binding.btnToday.setOnClickListener {
            currentDate = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
            binding.tvDate.text = formatDate(currentDate)
            loadReport()
        }
    }

    private fun loadReport() {
        val id = childId ?: return
        showLoading(true)

        lifecycleScope.launch {
            when (val result = SafeKidsApp.instance.repository.getDailyReport(id, currentDate)) {
                is Result.Success -> {
                    val report = result.data
                    updateUI(report.totalDurationSeconds, report.appBreakdown)
                }
                is Result.Error -> {
                    Toast.makeText(this@DailyReportActivity, result.message, Toast.LENGTH_LONG).show()
                    showEmpty()
                }
            }
            showLoading(false)
        }
    }

    private fun updateUI(totalSeconds: Long, appBreakdown: List<AppUsage>) {
        if (appBreakdown.isEmpty()) {
            showEmpty()
            return
        }

        binding.layoutEmpty.visibility = View.GONE
        binding.rvApps.visibility = View.VISIBLE

        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        binding.tvTotalTime.text = "${hours}小时${minutes}分钟"

        binding.rvApps.layoutManager = LinearLayoutManager(this)
        binding.rvApps.adapter = AppUsageAdapter(appBreakdown)
    }

    private fun showEmpty() {
        binding.layoutEmpty.visibility = View.VISIBLE
        binding.rvApps.visibility = View.GONE
        binding.tvTotalTime.text = "0分钟"
    }

    private fun showLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
    }

    private fun formatDate(date: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val d = sdf.parse(date) ?: return date
        return SimpleDateFormat("MM月dd日", Locale.getDefault()).format(d)
    }

    private fun prevDay(date: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val d = sdf.parse(date) ?: return date
        val cal = Calendar.getInstance()
        cal.time = d
        cal.add(Calendar.DAY_OF_MONTH, -1)
        return sdf.format(cal.time)
    }

    private fun nextDay(date: String): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val d = sdf.parse(date) ?: return date
        val cal = Calendar.getInstance()
        cal.time = d
        cal.add(Calendar.DAY_OF_MONTH, 1)
        return sdf.format(cal.time)
    }
}