package com.onestankin.smartWH.ui.common

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.view.View
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import androidx.core.view.doOnLayout
import androidx.interpolator.view.animation.FastOutSlowInInterpolator
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.onestankin.smartWH.R

/**
 * Плавно переводит жёлтый индикатор под выбранную кнопку
 * и одновременно перекрашивает подписи/иконки.
 */
class SegmentSwitchAnimator(
    private val indicator: View,
    private val group: MaterialButtonToggleGroup,
) {

    private val context = group.context
    private val selectedTextColor = ContextCompat.getColor(context, R.color.on_brand_yellow)
    private val unselectedTextColor = ContextCompat.getColor(context, R.color.text_secondary)
    private val inset = 2f * context.resources.displayMetrics.density

    private var lastCheckedId = View.NO_ID
    private var animator: ValueAnimator? = null

    init {
        group.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            if (checkedId == lastCheckedId) return@addOnButtonCheckedListener

            if (group.width == 0) {
                lastCheckedId = checkedId
                group.doOnLayout {
                    placeIndicator(checkedId)
                    applyColors(checkedId)
                }
                return@addOnButtonCheckedListener
            }

            animateTo(checkedId)
        }

        group.doOnLayout {
            val checkedId = group.checkedButtonId
            if (checkedId != View.NO_ID) {
                lastCheckedId = checkedId
                placeIndicator(checkedId)
                applyColors(checkedId)
            }
        }

        group.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            if (animator?.isRunning != true && lastCheckedId != View.NO_ID) {
                placeIndicator(lastCheckedId)
            }
        }
    }

    private fun animateTo(checkedId: Int) {
        val previousId = lastCheckedId
        lastCheckedId = checkedId

        val checkedButton = group.findViewById<MaterialButton>(checkedId)
        val previousButton = group.findViewById<MaterialButton>(previousId)

        if (checkedButton == null ||
            previousButton == null ||
            checkedButton == previousButton
        ) {
            placeIndicator(checkedId)
            applyColors(checkedId)
            return
        }

        animator?.cancel()

        applyColors(previousId)

        val startX = indicator.translationX
        val endX = targetX(checkedButton)

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ANIMATION_DURATION
            interpolator = FastOutSlowInInterpolator()

            addUpdateListener { animation ->
                val fraction = animation.animatedFraction
                indicator.translationX = startX + (endX - startX) * fraction

                setButtonColor(
                    previousButton,
                    ColorUtils.blendARGB(selectedTextColor, unselectedTextColor, fraction)
                )
                setButtonColor(
                    checkedButton,
                    ColorUtils.blendARGB(unselectedTextColor, selectedTextColor, fraction)
                )
            }

            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    placeIndicator(checkedId)
                    applyColors(checkedId)
                }
            })

            start()
        }
    }

    private fun placeIndicator(checkedId: Int) {
        val button = group.findViewById<View>(checkedId) ?: return
        if (button.width == 0 || group.height == 0) return

        val width = (button.width - inset * 2).toInt().coerceAtLeast(0)
        val height = (group.height - inset * 2).toInt().coerceAtLeast(0)

        val layoutParams = indicator.layoutParams
        if (layoutParams.width != width || layoutParams.height != height) {
            layoutParams.width = width
            layoutParams.height = height
            indicator.layoutParams = layoutParams
        }

        indicator.translationX = targetX(button)
        indicator.translationY = group.top + inset
    }

    private fun targetX(button: View): Float =
        group.left + button.left + inset

    private fun applyColors(checkedId: Int) {
        for (index in 0 until group.childCount) {
            val button = group.getChildAt(index) as? MaterialButton ?: continue
            setButtonColor(
                button,
                if (button.id == checkedId) selectedTextColor else unselectedTextColor
            )
        }
    }

    private fun setButtonColor(button: MaterialButton, color: Int) {
        button.setTextColor(color)
        button.iconTint = ColorStateList.valueOf(color)
    }

    private companion object {
        const val ANIMATION_DURATION = 220L
    }
}
