package com.onestankin.smartWH.ui.tasks

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.databinding.ItemTaskBinding
import com.onestankin.smartWH.ui.common.StatusStyle

/**
 * Карточка задания в новом списке: номер, товар, ячейка, количество и статус.
 */
class TaskAdapter(
    private val onTaskClick: (WarehouseTask) -> Unit,
) : ListAdapter<WarehouseTask, TaskAdapter.TaskViewHolder>(DiffCallback) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TaskViewHolder {
        val binding = ItemTaskBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TaskViewHolder(binding, onTaskClick)
    }

    override fun onBindViewHolder(holder: TaskViewHolder, position: Int) {
        holder.bind(getItem(position))
    }

    class TaskViewHolder(
        private val binding: ItemTaskBinding,
        private val onTaskClick: (WarehouseTask) -> Unit,
    ) : RecyclerView.ViewHolder(binding.root) {

        fun bind(task: WarehouseTask) {
            val context = binding.root.context

            binding.taskNumber.text = context.getString(R.string.task_number_format, task.number)
            binding.taskTitle.text = task.title
            binding.taskZone.text = task.cell
            binding.taskStatus.text = task.status
            binding.taskItems.text = context.getString(
                R.string.items_short,
                task.quantity,
                task.unit,
            )

            binding.statusStripe.setBackgroundColor(
                ContextCompat.getColor(context, StatusStyle.colorRes(task.status))
            )

            StatusStyle.applyStatusChip(binding.taskStatus, task.status)

            binding.root.setOnClickListener { onTaskClick(task) }
        }
    }

    private companion object {
        val DiffCallback = object : DiffUtil.ItemCallback<WarehouseTask>() {
            override fun areItemsTheSame(oldItem: WarehouseTask, newItem: WarehouseTask): Boolean =
                oldItem.id == newItem.id

            override fun areContentsTheSame(oldItem: WarehouseTask, newItem: WarehouseTask): Boolean =
                oldItem == newItem
        }
    }
}
