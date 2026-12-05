package com.onestankin.smartWH.ui.settings

import android.app.Activity
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.view.ViewGroup
import androidx.core.view.drawToBitmap

/**
 * Хранит снимок экрана между пересозданиями Activity при смене темы,
 * чтобы показать плавный кроссфейд вместо резкой смены.
 */
object ThemeTransition {

    private val handler = Handler(Looper.getMainLooper())
    private var snapshot: Bitmap? = null

    private val discardRunnable = Runnable {
        snapshot?.recycle()
        snapshot = null
    }

    fun capture(activity: Activity) {
        val decor = activity.window.decorView
        val bitmap = runCatching { decor.drawToBitmap() }.getOrNull()
            ?: runCatching {
                activity.findViewById<ViewGroup>(android.R.id.content)
                    ?.drawToBitmap()
            }.getOrNull()
            ?: return

        snapshot?.recycle()
        snapshot = bitmap

        handler.removeCallbacks(discardRunnable)
        handler.postDelayed(discardRunnable, DISCARD_DELAY_MS)
    }

    fun consume(): Bitmap? {
        val bitmap = snapshot ?: return null
        snapshot = null
        handler.removeCallbacks(discardRunnable)
        return bitmap
    }

    private const val DISCARD_DELAY_MS = 1_200L
}
