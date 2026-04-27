package com.safekids.parent.presentation.ui.request

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.safekids.parent.databinding.ItemUnlockRequestBinding
import com.safekids.parent.data.model.UnlockRequestDto
import java.text.SimpleDateFormat
import java.util.*

class RequestsAdapter(
    private val requests: List<UnlockRequestDto>,
    private val onApprove: (UnlockRequestDto) -> Unit,
    private val onReject: (UnlockRequestDto) -> Unit
) : RecyclerView.Adapter<RequestsAdapter.ViewHolder>() {

    class ViewHolder(val binding: ItemUnlockRequestBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemUnlockRequestBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val request = requests[position]
        holder.binding.tvChildName.text = request.childName
        holder.binding.tvReason.text = request.reason
        holder.binding.tvRequestedTime.text = "申请时长：${request.requestedMinutes}分钟"

        val sdf = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
        holder.binding.tvTime.text = sdf.format(Date(request.createdAt))

        holder.binding.btnApprove.setOnClickListener { onApprove(request) }
        holder.binding.btnReject.setOnClickListener { onReject(request) }
    }

    override fun getItemCount() = requests.size
}