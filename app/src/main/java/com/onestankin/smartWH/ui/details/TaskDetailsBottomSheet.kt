package com.onestankin.smartWH.ui.details

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.model.TaskType
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.databinding.BottomSheetTaskDetailsBinding
import com.onestankin.smartWH.ui.common.StatusStyle
import com.onestankin.smartWH.ui.common.formatTaskDate
import com.onestankin.smartWH.ui.modes.labelRes

class TaskDetailsBottomSheet : BottomSheetDialogFragment() {

    private var _binding: BottomSheetTaskDetailsBinding? = null
    private val binding get() = _binding!!

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = BottomSheetTaskDetailsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val args = requireArguments()
        val type = TaskType.valueOf(args.getString(ARG_TYPE) ?: TaskType.PLACE.name)
        val status = args.getString(ARG_STATUS).orEmpty()

        binding.detailsTitle.text = args.getString(ARG_TITLE).orEmpty()
        binding.detailsNumber.text = getString(
            R.string.task_number_format,
            args.getString(ARG_NUMBER).orEmpty(),
        )
        binding.detailsZone.text = args.getString(ARG_CELL).orEmpty()
        binding.detailsStatus.text = status
        binding.detailsItems.text = getString(
            R.string.items_short,
            args.getInt(ARG_QUANTITY),
            args.getString(ARG_UNIT).orEmpty(),
        )
        binding.detailsMode.text = getString(type.labelRes())
        binding.detailsDescription.text = buildDescription(args)

        StatusStyle.applyStatusChip(binding.detailsStatus, status)

        binding.closeButton.setOnClickListener { dismiss() }
    }

    /**
     * В описании показываем SKU/штрихкод из API и дату создания задания.
     */
    private fun buildDescription(args: Bundle): String {
        val created = formatTaskDate(args.getLong(ARG_TIMESTAMP))

        return listOfNotNull(
            args.getString(ARG_DESCRIPTION).orEmpty().takeIf { it.isNotBlank() },
            created.takeIf { it.isNotBlank() }
                ?.let { getString(R.string.details_created, it) },
        ).joinToString("\n")
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_NUMBER = "number"
        private const val ARG_TITLE = "title"
        private const val ARG_CELL = "cell"
        private const val ARG_STATUS = "status"
        private const val ARG_QUANTITY = "quantity"
        private const val ARG_UNIT = "unit"
        private const val ARG_TYPE = "type"
        private const val ARG_DESCRIPTION = "description"
        private const val ARG_TIMESTAMP = "timestamp"

        fun newInstance(task: WarehouseTask): TaskDetailsBottomSheet =
            TaskDetailsBottomSheet().apply {
                arguments = bundleOf(
                    ARG_NUMBER to task.number,
                    ARG_TITLE to task.title,
                    ARG_CELL to task.cell,
                    ARG_STATUS to task.status,
                    ARG_QUANTITY to task.quantity,
                    ARG_UNIT to task.unit,
                    ARG_TYPE to task.type.name,
                    ARG_DESCRIPTION to task.description,
                    ARG_TIMESTAMP to task.timestamp,
                )
            }
    }
}
