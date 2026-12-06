package com.onestankin.smartWH.ui.tasks

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.databinding.ItemTaskBinding
import com.onestankin.smartWH.ui.common.StatusStyle

class TaskAdapter(
    private val onTaskClick: (WarehouseTask) -> Unit,
) : ListAdapter<WarehouseTask, TaskAdapter.TaskViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val binding = ItemTaskBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TaskViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        holder.bind(getItem(position), onTaskClick)
    }

    class TaskViewHolder(
        private val binding: ItemTaskBinding,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(task: WarehouseTask, onTaskClick: (WarehouseTask) -> Unit) {
            val context = binding.root.context
            binding.taskNumber.text = context.getString(R.string.task_number_format, task.number)
            binding.taskTitle.text = task.title
            val quantity = context.getString(R.string.items_short, task.quantity, task.unit).trim()
            binding.taskZone.text = if (task.cell.isBlank()) quantity else
                context.getString(R.string.queue_cell_quantity, task.cell, quantity)

            binding.taskStatus.text = task.status
            binding.taskStatus.isVisible = task.status.isNotBlank()
            val statusColor = StatusStyle.colorRes(task.status)
            val done = statusColor == R.color.accent_green
            val textColor = when (statusColor) {
                R.color.accent_green -> R.color.ui_success
                R.color.accent_red -> R.color.ui_error
                else -> R.color.text_secondary
            }
            binding.taskStatus.setTextColor(ContextCompat.getColor(context, textColor))
            binding.taskStatus.setBackgroundResource(
                if (done) R.drawable.queue_status_done else R.drawable.queue_status
            )
            binding.taskStatus.setCompoundDrawablesRelativeWithIntrinsicBounds(
                if (done) R.drawable.queue_done else 0, 0, 0, 0
            )
            binding.root.setOnClickListener { onTaskClick(task) }
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<WarehouseTask>() {
            override fun areItemsTheSame(oldItem: WarehouseTask, newItem: WarehouseTask): Boolean =
                oldItem.id == newItem.id && oldItem.taskUid == newItem.taskUid

            override fun areContentsTheSame(oldItem: WarehouseTask, newItem: WarehouseTask): Boolean =
                oldItem == newItem
        }
    }
}
