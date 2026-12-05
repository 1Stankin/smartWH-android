package com.onestankin.smartWH.ui.modes

import androidx.annotation.StringRes
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.model.TaskType

/**
 * Человекочитаемые названия типов заданий для панели и карточек.
 */
@StringRes
fun TaskType.labelRes(): Int = when (this) {
    TaskType.PLACE -> R.string.type_place
    TaskType.MOVE -> R.string.type_move
    TaskType.PICK -> R.string.type_pick
}
