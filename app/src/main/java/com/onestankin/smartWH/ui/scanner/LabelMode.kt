package com.onestankin.smartWH.ui.scanner

import com.onestankin.smartWH.data.remote.InviteCode

private val cellLabel = Regex("[A-Z]-[0-9]+-[0-9]+")

internal enum class LabelMode {
    PRODUCT, CELL, INVITATION;

    fun decode(raw: String): String? = when (this) {
        CELL -> raw.takeIf(cellLabel::matches)
        INVITATION -> InviteCode.fromQr(raw)
        PRODUCT -> raw.takeUnless { cellLabel.matches(it) || InviteCode.fromQr(it) != null }
    }
}
