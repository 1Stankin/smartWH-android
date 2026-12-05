package com.onestankin.smartWH.ui.scanner

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.graphics.RectF
import android.os.Build
import android.os.SystemClock
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import androidx.camera.core.CameraState
import androidx.camera.view.PreviewView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.onestankin.smartWH.R
import com.onestankin.smartWH.launchWarehouseFromHome
import com.onestankin.smartWH.databinding.ActivityScannerBinding
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScannerBehaviorTest {

    @Test
    fun rearCameraStreamsIntoTheScannerPreview() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        assumeTrue(context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA))
        val alreadyGranted = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        assumeTrue(alreadyGranted || Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
        launchWarehouseFromHome()
        val streaming = CountDownLatch(1)
        ActivityScenario.launch(ScannerActivity::class.java).use { scenario ->
            if (!alreadyGranted) {
                val automation = instrumentation.uiAutomation
                val deadline = SystemClock.elapsedRealtime() + 5_000
                var accepted = false
                while (!accepted && SystemClock.elapsedRealtime() < deadline) {
                    val root = automation.rootInActiveWindow
                    val once = root?.findAccessibilityNodeInfosByViewId(
                        "${root.packageName}:id/permission_allow_one_time_button"
                    )?.firstOrNull()
                    accepted = once?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
                    if (!accepted) SystemClock.sleep(100)
                }
                assertTrue("One-time camera permission dialog unavailable", accepted)
            }
            scenario.onActivity { activity ->
                val preview = activity.findViewById<PreviewView>(R.id.previewView)
                preview.previewStreamState.observe(activity) { state ->
                    if (state == PreviewView.StreamState.STREAMING) streaming.countDown()
                }
            }
            assertTrue("Camera preview did not start", streaming.await(15, TimeUnit.SECONDS))
        }
    }

    @Test
    fun onlyACompleteLabelWithinTheDisplayedTargetIsSelected() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.runOnMainSync {
            val context = ContextThemeWrapper(instrumentation.targetContext, R.style.Theme_SmartWH)
            val layout = ActivityScannerBinding.inflate(LayoutInflater.from(context))
            for (width in listOf(720, 1280)) {
                layout.root.measure(
                    View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(1600, View.MeasureSpec.EXACTLY),
                )
                layout.root.layout(0, 0, width, 1600)
                val frame = layout.scanTarget.targetBoundsIn(layout.previewView)
                assertEquals(layout.previewView.width / 2f, frame.centerX(), 1f)
                assertEquals(layout.previewView.height / 2f, frame.centerY(), 1f)
                assertEquals(2f, frame.width() / frame.height(), 0.02f)

                // Map a rotated/scaled image buffer to the center of the actual drawn frame.
                val imageToPreview = Matrix().apply {
                    setRotate(90f)
                    postScale(2f, 2f)
                    postTranslate(frame.centerX(), frame.centerY())
                }
                val inside = RectF(-5f, -10f, 5f, 10f)
                val clipped = RectF(0f, 0f, frame.height(), 10f)
                val outside = RectF(frame.height(), 0f, frame.height() + 10f, 10f)
                val labels = listOf("next shelf" to outside, "partial" to clipped, "correct" to inside)
                assertEquals(setOf("correct"), codesInsideFrame(labels, imageToPreview, frame))
                val ambiguous = labels + ("second" to RectF(-20f, -10f, -10f, 10f))
                assertEquals(setOf("correct", "second"), codesInsideFrame(ambiguous, imageToPreview, frame))
            }
        }
    }

    @Test
    fun aCameraErrorTakesPrecedenceOverItsOpenStateAndCanRecover() {
        val recoverable = CameraState.StateError.create(CameraState.ERROR_CAMERA_IN_USE)
        val fatal = CameraState.StateError.create(CameraState.ERROR_CAMERA_FATAL_ERROR)
        assertEquals(ScannerCameraStatus.RECOVERING, CameraState.create(CameraState.Type.OPEN, recoverable).scannerStatus())
        assertEquals(ScannerCameraStatus.RECOVERING, CameraState.create(CameraState.Type.PENDING_OPEN).scannerStatus())
        assertEquals(ScannerCameraStatus.READY, CameraState.create(CameraState.Type.OPEN).scannerStatus())
        assertEquals(ScannerCameraStatus.FAILED, CameraState.create(CameraState.Type.CLOSED, fatal).scannerStatus())
    }
}
