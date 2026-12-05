package com.onestankin.smartWH.ui.tasks

import android.content.Context
import com.onestankin.smartWH.R

internal fun Context.formatTaskQuantity(unit: String, plannedQty: Int?, actualQty: Int?): String {
    val text = when {
        plannedQty != null && actualQty != null ->
            getString(R.string.task_quantity_done_of_plan, actualQty, plannedQty)
        actualQty != null -> getString(R.string.task_quantity_done, actualQty)
        plannedQty != null -> getString(R.string.pick_plan, plannedQty.toString())
        else -> return ""
    }
    return if (unit.isBlank()) text else "$text $unit"
}
