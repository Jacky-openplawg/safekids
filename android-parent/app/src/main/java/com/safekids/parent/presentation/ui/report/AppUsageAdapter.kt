package com.safekids.parent.presentation.ui.report

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.safekids.parent.databinding.ItemAppUsageBinding
import com.safekids.parent.domain.model.AppUsage

class AppUsageAdapter(private val apps: List<AppUsage>) : RecyclerView.Adapter<AppUsageAdapter.ViewHolder>() {

    class ViewHolder(val binding: ItemAppUsageBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAppUsageBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = apps[position]
        holder.binding.tvAppName.text = getAppDisplayName(app.appBundle)
        holder.binding.tvCategory.text = app.category

        val hours = app.durationSeconds / 3600
        val minutes = (app.durationSeconds % 3600) / 60
        holder.binding.tvDuration.text = if (hours > 0) {
            "${hours}小时${minutes}分钟"
        } else {
            "${minutes}分钟"
        }
    }

    override fun getItemCount() = apps.size

    private fun getAppDisplayName(bundle: String): String {
        return when {
            bundle.contains("instagram") -> "Instagram"
            bundle.contains("tencent.mm") -> "微信"
            bundle.contains("wechat") -> "微信"
            bundle.contains("douyin") -> "抖音"
            bundle.contains("tiktok") -> "抖音"
            bundle.contains("bilibili") -> "哔哩哔哩"
            bundle.contains("game") -> "游戏"
            bundle.contains("pubg") -> "和平精英"
            bundle.contains("qq") -> "QQ"
            bundle.contains("zhihu") -> "知乎"
            bundle.contains("weibo") -> "微博"
            bundle.contains("taobao") -> "淘宝"
            bundle.contains("jd") -> "京东"
            bundle.contains("music") || bundle.contains("spotify") -> "音乐"
            bundle.contains("video") || bundle.contains("youtube") -> "视频"
            else -> bundle.substringAfterLast(".", bundle)
        }
    }
}