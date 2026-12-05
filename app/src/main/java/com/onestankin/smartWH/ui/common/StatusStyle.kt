package com.onestankin.smartWH.ui.common

import android.content.res.ColorStateList
import android.widget.TextView
import androidx.annotation.ColorRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import com.onestankin.smartWH.R

object StatusStyle {

    private const val CHIP_ALPHA = 0x33

    @ColorRes
    fun colorRes(status: String): Int {
        val value = status.lowercase()
        return when {
            containsAny(value, "срочн", "просроч", "отмен", "ошиб", "критич") ->
                R.color.accent_red

            containsAny(value, "выполн", "готов", "заверш", "принят", "отгруж") ->
                R.color.accent_green

            containsAny(value, "работ", "сбор", "пути", "погруз") ->
                R.color.accent_orange

            containsAny(value, "нов", "создан") ->
                R.color.accent_blue

            else -> R.color.accent_gray
        }
    }

    @ColorRes
    fun priorityColorRes(priority: String): Int {
        val value = priority.lowercase()
        return when {
            containsAny(value, "высок", "критич") -> R.color.accent_red
            containsAny(value, "средн") -> R.color.accent_orange
            containsAny(value, "низк") -> R.color.accent_gray
            else -> R.color.text_secondary
        }
    }

    fun applyStatusChip(textView: TextView, status: String) {
        val color = ContextCompat.getColor(textView.context, colorRes(status))
        textView.setTextColor(color)
        textView.backgroundTintList = ColorStateList.valueOf(
            ColorUtils.setAlphaComponent(color, CHIP_ALPHA)
        )
    }

    fun applyPriority(textView: TextView, priority: String) {
        textView.setTextColor(
            ContextCompat.getColor(textView.context, priorityColorRes(priority))
        )
    }

    private fun containsAny(value: String, vararg parts: String): Boolean =
        parts.any(value::contains)
}
