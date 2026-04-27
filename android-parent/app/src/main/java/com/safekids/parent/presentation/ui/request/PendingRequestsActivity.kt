package com.safekids.parent.presentation.ui.request

import android.os.Bundle
import android.view.View
import android.widget.NumberPicker
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.safekids.parent.SafeKidsApp
import com.safekids.parent.data.model.UnlockRequestDto
import com.safekids.parent.data.repository.Result
import com.safekids.parent.databinding.ActivityPendingRequestsBinding
import kotlinx.coroutines.launch

class PendingRequestsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPendingRequestsBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPendingRequestsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupToolbar()
        loadRequests()
    }

    private fun setupToolbar() {
        binding.toolbar.setNavigationOnClickListener { finish() }
    }

    private fun loadRequests() {
        showLoading(true)

        lifecycleScope.launch {
            when (val result = SafeKidsApp.instance.repository.listRequests(null)) {
                is Result.Success -> {
                    val requests = result.data.filter { it.status == "pending" }
                    updateUI(requests)
                }
                is Result.Error -> {
                    Toast.makeText(this@PendingRequestsActivity, result.message, Toast.LENGTH_LONG).show()
                    showEmpty()
                }
            }
            showLoading(false)
        }
    }

    private fun updateUI(requests: List<UnlockRequestDto>) {
        if (requests.isEmpty()) {
            showEmpty()
            return
        }

        binding.layoutEmpty.visibility = View.GONE
        binding.rvRequests.visibility = View.VISIBLE
        binding.rvRequests.layoutManager = LinearLayoutManager(this)
        binding.rvRequests.adapter = RequestsAdapter(requests, ::onApprove, ::onReject)
    }

    private fun showEmpty() {
        binding.layoutEmpty.visibility = View.VISIBLE
        binding.rvRequests.visibility = View.GONE
    }

    private fun onApprove(request: UnlockRequestDto) {
        // 显示时长选择对话框
        val picker = NumberPicker(this)
        picker.minValue = 5
        picker.maxValue = 120
        picker.value = request.requestedMinutes.coerceIn(5, 120)
        picker.stepSize = 5
        picker.wrapSelectorWheel = false

        AlertDialog.Builder(this)
            .setTitle("批准申请")
            .setMessage("设置解锁时长（分钟）")
            .setView(picker)
            .setPositiveButton("批准") { _, _ ->
                val minutes = picker.value
                approveRequest(request.id, minutes)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun approveRequest(requestId: String, minutes: Int) {
        showLoading(true)

        lifecycleScope.launch {
            when (val result = SafeKidsApp.instance.repository.approveRequest(requestId, minutes)) {
                is Result.Success -> {
                    Toast.makeText(this@PendingRequestsActivity, "已批准，解锁${minutes}分钟", Toast.LENGTH_SHORT).show()
                    loadRequests()
                }
                is Result.Error -> {
                    Toast.makeText(this@PendingRequestsActivity, result.message, Toast.LENGTH_LONG).show()
                }
            }
            showLoading(false)
        }
    }

    private fun onReject(request: UnlockRequestDto) {
        AlertDialog.Builder(this)
            .setTitle("拒绝申请")
            .setMessage("确定拒绝${request.childName}的申请？")
            .setPositiveButton("拒绝") { _, _ ->
                rejectRequest(request.id)
            }
            .setNegativeButton("取消", null)
            .show()
    }

    private fun rejectRequest(requestId: String) {
        showLoading(true)

        lifecycleScope.launch {
            when (val result = SafeKidsApp.instance.repository.rejectRequest(requestId)) {
                is Result.Success -> {
                    Toast.makeText(this@PendingRequestsActivity, "已拒绝", Toast.LENGTH_SHORT).show()
                    loadRequests()
                }
                is Result.Error -> {
                    Toast.makeText(this@PendingRequestsActivity, result.message, Toast.LENGTH_LONG).show()
                }
            }
            showLoading(false)
        }
    }

    private fun showLoading(loading: Boolean) {
        binding.progressBar.visibility = if (loading) View.VISIBLE else View.GONE
    }
}