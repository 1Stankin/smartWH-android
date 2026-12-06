package com.onestankin.smartWH.ui.scanner

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Matrix
import android.graphics.RectF
import android.os.Bundle
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.CameraState
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.UseCaseGroup
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.TransformExperimental
import androidx.camera.view.transform.CoordinateTransform
import androidx.camera.view.transform.ImageProxyTransformFactory
import androidx.camera.view.transform.OutputTransform
import androidx.core.content.ContextCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LiveData
import com.google.android.gms.tasks.Tasks
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.onestankin.smartWH.R
import com.onestankin.smartWH.databinding.ActivityScannerBinding
import java.util.concurrent.Executors

@androidx.annotation.OptIn(TransformExperimental::class)
class ScannerActivity : AppCompatActivity() {

    private lateinit var binding: ActivityScannerBinding
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val mode by lazy {
        when {
            intent.getBooleanExtra(EXTRA_INVITATION, false) -> LabelMode.INVITATION
            intent.getBooleanExtra(EXTRA_CELL, false) -> LabelMode.CELL
            else -> LabelMode.PRODUCT
        }
    }
    private val scanHint get() = when (mode) {
        LabelMode.INVITATION -> R.string.account_scan_hint
        LabelMode.CELL -> R.string.cell_scan_hint
        LabelMode.PRODUCT -> R.string.task_scan_hint
    }
    private val scanner = lazy {
        if (mode != LabelMode.PRODUCT) {
            createQrScanner()
        } else {
            createProductBarcodeScanner()
        }
    }
    // ML Kit reports coordinates in the full media image after rotation.
    private val imageTransform = ImageProxyTransformFactory().apply {
        isUsingRotationDegrees = true
        isUsingCropRect = false
    }
    private var provider: ProcessCameraProvider? = null
    private var useCases: UseCaseGroup? = null
    private var cameraState: LiveData<CameraState>? = null
    private var session = 0
    private var ready = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCamera() else showStatus(R.string.task_camera_permission, true)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityScannerBinding.inflate(layoutInflater)
        setContentView(binding.root)
        if (mode != LabelMode.PRODUCT) {
            binding.scannerHeading.setText(if (mode == LabelMode.CELL) R.string.cell_scanner_title else R.string.account_scan_heading)
            binding.hintText.setText(scanHint)
            binding.scanTarget.setImageResource(R.drawable.invite_scan_target)
            binding.scanTarget.layoutParams = binding.scanTarget.layoutParams.apply {
                height = resources.getDimensionPixelSize(R.dimen.invite_scan_frame)
            }
        }
        binding.closeButton.setOnClickListener { finish() }
        binding.retryCamera.setOnClickListener { openScanner() }
        binding.manualEntry.setOnClickListener {
            setResult(RESULT_MANUAL_ENTRY)
            finish()
        }
        openScanner()
    }

    private fun openScanner() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startCamera()
        } else {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun startCamera() {
        stopCamera()
        val current = session
        showStatus(R.string.scanner_connecting, false)
        binding.previewView.doOnLayout {
            val future = ProcessCameraProvider.getInstance(this)
            future.addListener({
                if (!active(current)) return@addListener
                try {
                    bindCamera(current, future.get())
                } catch (error: Exception) {
                    Log.w(TAG, "Camera setup failed", error)
                    fail(R.string.scanner_camera_failed)
                }
            }, ContextCompat.getMainExecutor(this))
        }
    }

    private fun bindCamera(current: Int, cameraProvider: ProcessCameraProvider) {
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(binding.previewView.surfaceProvider)
        }
        val analysis = ImageAnalysis.Builder()
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .build()
        analysis.setAnalyzer(cameraExecutor) { analyze(current, it) }
        val group = UseCaseGroup.Builder()
            .setViewPort(requireNotNull(binding.previewView.viewPort))
            .addUseCase(preview)
            .addUseCase(analysis)
            .build()
        provider = cameraProvider
        useCases = group
        val camera = cameraProvider.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, group)
        cameraState = camera.cameraInfo.cameraState
        cameraState?.observe(this) { state ->
            if (!active(current)) return@observe
            val status = state.scannerStatus()
            ready = status == ScannerCameraStatus.READY
            when (status) {
                ScannerCameraStatus.FAILED -> {
                    Log.w(TAG, "Camera state error ${state.error?.code}")
                    fail(R.string.scanner_camera_failed)
                }
                ScannerCameraStatus.RECOVERING -> showStatus(R.string.scanner_recovering, true)
                ScannerCameraStatus.READY -> showStatus(scanHint, false)
                ScannerCameraStatus.CONNECTING -> showStatus(R.string.scanner_connecting, false)
            }
        }
    }

    @androidx.annotation.OptIn(ExperimentalGetImage::class)
    private fun analyze(current: Int, proxy: ImageProxy) {
        try {
            val media = proxy.image ?: return
            val source = imageTransform.getOutputTransform(proxy)
            val image = InputImage.fromMediaImage(media, proxy.imageInfo.rotationDegrees)
            val detected = Tasks.await(scanner.value.process(image)).mapNotNull { barcode ->
                val code = barcode.rawValue?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val bounds = barcode.boundingBox ?: return@mapNotNull null
                code to RectF(bounds)
            }
            runOnUiThread {
                if (active(current) && ready && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
                    selectResult(source, detected)
                }
            }
        } catch (error: Exception) {
            runOnUiThread {
                if (active(current)) {
                    Log.w(TAG, "Barcode analysis failed", error)
                    fail(R.string.scanner_analysis_failed)
                }
            }
        } finally {
            proxy.close()
        }
    }

    private fun selectResult(source: OutputTransform, detected: List<Pair<String, RectF>>) {
        if (detected.isEmpty()) {
            showStatus(scanHint, false)
            return
        }
        val preview = binding.previewView
        val target = preview.outputTransform ?: return
        val coordinates = Matrix()
        CoordinateTransform(source, target).transform(coordinates)
        val frame = binding.scanTarget.targetBoundsIn(preview)
        val inFrame = codesInsideFrame(detected, coordinates, frame)
        if (inFrame.size != 1) {
            showStatus(if (inFrame.isEmpty()) scanHint else R.string.scanner_ambiguous, false)
            return
        }
        val value = mode.decode(inFrame.single())
        if (value != null) {
            setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_CODE, value))
            finish()
        } else if (mode == LabelMode.PRODUCT) {
            setResult(RESULT_WRONG_LABEL)
            finish()
        } else {
            showStatus(if (mode == LabelMode.CELL) R.string.cell_wrong_label else R.string.account_wrong_qr, false)
        }
    }

    private fun active(current: Int) = current == session && !isFinishing && !isDestroyed

    private fun showStatus(message: Int, showActions: Boolean) {
        val text = getText(message)
        if (binding.hintText.text != text) binding.hintText.text = text
        binding.scannerActions.isVisible = showActions
    }

    private fun fail(message: Int) {
        stopCamera()
        showStatus(message, true)
    }

    private fun stopCamera() {
        session++
        ready = false
        cameraState?.removeObservers(this)
        cameraState = null
        useCases?.let { provider?.unbind(*it.useCases.toTypedArray()) }
        useCases = null
        provider = null
    }

    override fun onDestroy() {
        stopCamera()
        // Close only after the analyzer has released any in-flight image.
        cameraExecutor.execute { if (scanner.isInitialized()) scanner.value.close() }
        cameraExecutor.shutdown()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_INVITATION = "scan_employee_invitation"
        const val EXTRA_CELL = "scan_cell_address"
        const val EXTRA_CODE = "scanned_code"
        const val RESULT_MANUAL_ENTRY = Activity.RESULT_FIRST_USER
        const val RESULT_WRONG_LABEL = Activity.RESULT_FIRST_USER + 1
        private const val TAG = "SmartWH.Scanner"
    }
}

internal enum class ScannerCameraStatus { CONNECTING, READY, RECOVERING, FAILED }

internal fun CameraState.scannerStatus(): ScannerCameraStatus = when {
    error?.type == CameraState.ErrorType.CRITICAL -> ScannerCameraStatus.FAILED
    error != null || type == CameraState.Type.PENDING_OPEN -> ScannerCameraStatus.RECOVERING
    type == CameraState.Type.OPEN -> ScannerCameraStatus.READY
    else -> ScannerCameraStatus.CONNECTING
}

internal fun createQrScanner(): BarcodeScanner = BarcodeScanning.getClient(
    BarcodeScannerOptions.Builder().setBarcodeFormats(Barcode.FORMAT_QR_CODE).build()
)

internal fun createProductBarcodeScanner(): BarcodeScanner {
    val options = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(
            Barcode.FORMAT_EAN_13,
            Barcode.FORMAT_EAN_8,
            Barcode.FORMAT_UPC_A,
            Barcode.FORMAT_CODE_128,
            Barcode.FORMAT_QR_CODE,
        )
        .build()
    return BarcodeScanning.getClient(options)
}
