package com.epsystem.app.ui.logs

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.epsystem.app.R
import com.epsystem.app.data.model.LogEntry
import com.epsystem.app.databinding.ItemLogBinding
import java.text.SimpleDateFormat
import java.util.*

/**
 * RecyclerView adapter for log entries
 */
class LogsAdapter : ListAdapter<LogEntry, LogsAdapter.LogViewHolder>(LogDiffCallback()) {
    
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LogViewHolder {
        val binding = ItemLogBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return LogViewHolder(binding)
    }
    
    override fun onBindViewHolder(holder: LogViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
    
    class LogViewHolder(
        private val binding: ItemLogBinding
    ) : RecyclerView.ViewHolder(binding.root) {
        
        private val dateFormat = SimpleDateFormat("dd MMM yyyy", Locale("id", "ID"))
        private val timeFormat = SimpleDateFormat("HH:mm:ss", Locale("id", "ID"))
        
        fun bind(log: LogEntry) {
            binding.apply {
                tvMessage.text = log.message
                // Use tvDate for description now
                tvDate.text = log.getDescription()
                tvTime.text = timeFormat.format(Date(log.timestamp))
                
                // Set icon and color based on log type
                val (iconRes, colorRes) = when (log.type) {
                    LogEntry.LogType.DOOR_OPENED -> 
                        Pair(R.drawable.ic_lock_open, R.color.warning)
                    LogEntry.LogType.DOOR_LOCKED -> 
                        Pair(R.drawable.ic_lock_closed, R.color.success)
                    LogEntry.LogType.ACCESS_GRANTED -> 
                        Pair(R.drawable.ic_shield_check, R.color.success)
                    LogEntry.LogType.ACCESS_DENIED -> 
                        Pair(R.drawable.ic_warning_filled, R.color.error)
                    LogEntry.LogType.MOTION_DETECTED -> 
                        Pair(R.drawable.ic_notification, R.color.info)
                    LogEntry.LogType.UNKNOWN -> 
                        Pair(R.drawable.ic_info, R.color.text_secondary)
                }
                
                ivLogIcon.setImageResource(iconRes)
                ivLogIcon.setColorFilter(root.context.getColor(colorRes))
                // cardIndicator is now hidden in the layout
            }
        }
    }
    
    class LogDiffCallback : DiffUtil.ItemCallback<LogEntry>() {
        override fun areItemsTheSame(oldItem: LogEntry, newItem: LogEntry): Boolean {
            return oldItem.id == newItem.id
        }
        
        override fun areContentsTheSame(oldItem: LogEntry, newItem: LogEntry): Boolean {
            return oldItem == newItem
        }
    }
}
