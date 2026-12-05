package com.onestankin.smartWH.ui.modes

import androidx.annotation.StringRes
import com.onestankin.smartWH.R
import com.onestankin.smartWH.data.model.WorkMode

@StringRes
fun WorkMode.labelRes(): Int = when (this) {
    WorkMode.RECEIVING -> R.string.mode_receiving
    WorkMode.PLACEMENT -> R.string.mode_placement
    WorkMode.SHIPPING -> R.string.mode_shipping
}
