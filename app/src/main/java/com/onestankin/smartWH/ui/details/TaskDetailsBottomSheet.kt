package com.onestankin.smartWH.ui.details

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.os.bundleOf
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.model.WarehouseTask
import com.onestankin.smartWH.data.model.WorkMode
import com.onestankin.smartWH.databinding.BottomSheetTaskDetailsBinding
import com.onestankin.smartWH.ui.common.StatusStyle
import com.onestankin.smartWH.ui.modes.labelRes
import java.text.NumberFormat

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
        val mode = WorkMode.valueOf(args.getString(ARG_MODE) ?: WorkMode.RECEIVING.name)
        val status = args.getString(ARG_STATUS).orEmpty()
        val priority = args.getString(ARG_PRIORITY).orEmpty()

        binding.detailsTitle.text = args.getString(ARG_TITLE).orEmpty()
        binding.detailsNumber.text = getString(
            R.string.task_number_format,
            args.getString(ARG_NUMBER).orEmpty(),
        )
        binding.detailsZone.text = args.getString(ARG_ZONE).orEmpty()
        binding.detailsStatus.text = status
        binding.detailsPriority.text = priority
        binding.detailsItems.text = NumberFormat.getIntegerInstance().format(args.getInt(ARG_ITEMS))
        binding.detailsMode.text = getString(mode.labelRes())
        binding.detailsDescription.text = args.getString(ARG_DESCRIPTION).orEmpty()

        StatusStyle.applyStatusChip(binding.detailsStatus, status)
        StatusStyle.applyPriority(binding.detailsPriority, priority)

        binding.closeButton.setOnClickListener { dismiss() }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_NUMBER = "number"
        private const val ARG_TITLE = "title"
        private const val ARG_ZONE = "zone"
        private const val ARG_STATUS = "status"
        private const val ARG_PRIORITY = "priority"
        private const val ARG_ITEMS = "items"
        private const val ARG_MODE = "mode"
        private const val ARG_DESCRIPTION = "description"

        fun newInstance(task: WarehouseTask): TaskDetailsBottomSheet =
            TaskDetailsBottomSheet().apply {
                arguments = bundleOf(
                    ARG_NUMBER to task.number,
                    ARG_TITLE to task.title,
                    ARG_ZONE to task.zone,
                    ARG_STATUS to task.status,
                    ARG_PRIORITY to task.priority,
                    ARG_ITEMS to task.itemsCount,
                    ARG_MODE to task.mode.name,
                    ARG_DESCRIPTION to task.description,
                )
            }
    }
}
