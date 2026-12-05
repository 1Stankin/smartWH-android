package com.onestankin.smartWH.ui.tasks

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.databinding.ItemTaskBinding
import com.onestankin.smartWH.ui.common.StatusStyle

/**
 * Карточка задания: иконка операции, товар, ячейка, количество и статус.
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
            binding.taskItems.text = context.getString(
                R.string.items_short,
                task.quantity,
                task.unit,
            )

            binding.operationIcon.setImageResource(
                operationIcon(task.type)
            )

            // Статусная полоса и бейдж — как раньше, но бейдж получает
            // лёгкую подложку нужного цвета статуса.
            binding.taskStatus.text = task.status
            StatusStyle.applyStatusChip(binding.taskStatus, task.status)

            binding.root.setOnClickListener { onTaskClick(task) }
        }

        private fun operationIcon(type: TaskType): Int = when (type) {
            TaskType.PLACE -> R.drawable.ic_mode_placement
            TaskType.MOVE -> R.drawable.ic_mode_receiving
            TaskType.PICK -> R.drawable.ic_mode_shipping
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