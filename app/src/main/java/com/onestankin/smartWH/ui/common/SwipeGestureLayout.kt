package com.onestankin.smartWH.ui.common

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.LinearLayout
import kotlin.math.abs

class SwipeGestureLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : LinearLayout(context, attrs, defStyleAttr) {

    var onSwipeLeft: (() -> Unit)? = null
    var onSwipeRight: (() -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat()
    private val minSwipeDistance = 64f * resources.displayMetrics.density

    private var downX = 0f
    private var downY = 0f
    private var isTracking = false

    init {
        orientation = VERTICAL
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> startTracking(ev)

            MotionEvent.ACTION_MOVE -> {
                if (isTracking) {
                    val distanceX = ev.x - downX
                    val distanceY = ev.y - downY

                    if (abs(distanceX) > touchSlop &&
                        abs(distanceX) > abs(distanceY) * 1.5f
                    ) {
                        return true
                    }
                }
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> resetTracking()
        }

        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                startTracking(event)
                return true
            }

            MotionEvent.ACTION_MOVE -> return true

            MotionEvent.ACTION_UP -> {
                finishTracking(event)
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                resetTracking()
                return true
            }
        }

        return super.onTouchEvent(event)
    }

    private fun startTracking(event: MotionEvent) {
        downX = event.x
        downY = event.y
        isTracking = true
    }

    private fun finishTracking(event: MotionEvent) {
        if (!isTracking) return

        val distanceX = event.x - downX
        val distanceY = event.y - downY

        if (abs(distanceX) >= minSwipeDistance &&
            abs(distanceX) > abs(distanceY) * 1.5f
        ) {
            if (distanceX < 0) {
                onSwipeLeft?.invoke()
            } else {
                onSwipeRight?.invoke()
            }
        }

        resetTracking()
    }

    private fun resetTracking() {
        isTracking = false
        downX = 0f
        downY = 0f
    }
}
