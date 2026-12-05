package com.onestankin.smartWH

import android.graphics.Rect
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TaskNavigationTest {
    @Test
    fun backButtonMovesBelowTheStatusBar() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = ContextThemeWrapper(instrumentation.targetContext, R.style.Theme_SmartWH)
            val root = LayoutInflater.from(context).inflate(R.layout.activity_task, null) as ViewGroup
            val button = root.findViewById<View>(R.id.backButton)
            val metrics = context.resources.displayMetrics

            fun buttonTop(statusBarHeight: Int): Int {
                val insets = WindowInsetsCompat.Builder()
                    .setInsets(WindowInsetsCompat.Type.statusBars(), Insets.of(0, statusBarHeight, 0, 0))
                    .build()
                ViewCompat.dispatchApplyWindowInsets(root, insets)
                root.measure(
                    View.MeasureSpec.makeMeasureSpec(metrics.widthPixels, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(metrics.heightPixels, View.MeasureSpec.EXACTLY),
                )
                root.layout(0, 0, root.measuredWidth, root.measuredHeight)
                val bounds = Rect()
                button.getDrawingRect(bounds)
                root.offsetDescendantRectToMyCoords(button, bounds)
                return bounds.top
            }

            val topWithoutStatusBar = buttonTop(0)
            val tallStatusBar = 133
            assertEquals(topWithoutStatusBar + tallStatusBar, buttonTop(tallStatusBar))
        }
    }
}
