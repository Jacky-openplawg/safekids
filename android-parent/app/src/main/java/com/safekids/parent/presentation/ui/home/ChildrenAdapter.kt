package com.safekids.parent.presentation.ui.home

import android.content.Intent
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.safekids.parent.databinding.ItemChildBinding
import com.safekids.parent.domain.model.Child
import com.safekids.parent.presentation.ui.report.DailyReportActivity
import com.safekids.parent.presentation.ui.rules.RulesActivity

class ChildrenAdapter(
    private val children: List<Child>,
    private val familyId: String
) : RecyclerView.Adapter<ChildrenAdapter.ViewHolder>() {

    class ViewHolder(val binding: ItemChildBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemChildBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val child = children[position]
        Log.d("ChildrenAdapter", "Binding child: id=${child.id}, name=${child.name}, deviceType=${child.deviceType}")
        holder.binding.tvChildName.text = child.name
        holder.binding.tvDeviceType.text = when (child.deviceType) {
            "android" -> "Android设备"
            "ios" -> "iOS设备"
            else -> child.deviceType
        }

        // 点击整个卡片跳转到规则设置
        holder.binding.root.setOnClickListener {
            val intent = Intent(holder.binding.root.context, RulesActivity::class.java)
            intent.putExtra("child_id", child.id)
            intent.putExtra("family_id", familyId)
            holder.binding.root.context.startActivity(intent)
        }

        // 点击日报按钮跳转到日报查看
        holder.binding.btnReport.setOnClickListener {
            val intent = Intent(holder.binding.root.context, DailyReportActivity::class.java)
            intent.putExtra("child_id", child.id)
            intent.putExtra("child_name", child.name)
            holder.binding.root.context.startActivity(intent)
        }
    }

    override fun getItemCount() = children.size
}