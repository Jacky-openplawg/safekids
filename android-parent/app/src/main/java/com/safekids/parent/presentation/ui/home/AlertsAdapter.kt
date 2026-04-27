package com.safekids.parent.presentation.ui.home

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.safekids.parent.R
import com.safekids.parent.databinding.ItemAlertBinding
import com.safekids.parent.domain.model.Alert
import com.safekids.parent.domain.model.AlertType

class AlertsAdapter(
    private val alerts: List<Alert>
) : RecyclerView.Adapter<AlertsAdapter.ViewHolder>() {

    class ViewHolder(val binding: ItemAlertBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val binding = ItemAlertBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(binding)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val alert = alerts[position]
        holder.binding.tvAlertMessage.text = alert.message

        val (iconRes, iconColor) = when (alert.type) {
            is AlertType.LateNight -> R.drawable.ic_warning to R.color.warning
            is AlertType.ExcessiveUsage -> R.drawable.ic_warning to R.color.error
            is AlertType.FrequentInstall -> R.drawable.ic_info to R.color.info
            is AlertType.UnusualCategory -> R.drawable.ic_info to R.color.info
            is AlertType.Unknown -> R.drawable.ic_info to R.color.text_secondary
        }

        holder.binding.ivAlertIcon.setImageResource(iconRes)
        holder.binding.ivAlertIcon.setColorFilter(holder.itemView.context.getColor(iconColor))
    }

    override fun getItemCount() = alerts.size
}