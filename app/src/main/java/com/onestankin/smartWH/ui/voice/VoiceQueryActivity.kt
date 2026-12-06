package com.onestankin.smartWH.ui.voice

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognitionService
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.inputmethod.EditorInfo
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import com.onestankin.smartWH.R
import com.onestankin.smartWH.SmartWarehouseApplication
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.remote.dto.CellStockDto
import com.onestankin.smartWH.databinding.ActivityVoiceBinding
import com.onestankin.smartWH.databinding.StockRowBinding
import com.onestankin.smartWH.ui.settings.ThemeSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * Голосовой запрос остатков: распознаёт адрес ячейки, показывает товары
 * и озвучивает ответ.
 */
class VoiceQueryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVoiceBinding

    private val repository by lazy {
        (application as SmartWarehouseApplication).container.taskRepository
    }

    private val speech = SpeechAttempt<SpeechRecognizer>()
    private var settingsPackage: String? = null
    private lateinit var output: RussianSpeechOutput
    private var stockQuery: Job? = null

    private val responseTimeout = Runnable {
        val recognizer = speech.recognizer ?: return@Runnable
        releaseSpeech(recognizer, cancel = true)
        binding.statusText.setText(R.string.voice_connect_timeout)
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListening()
        } else {
            showMicrophonePermissionError()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeSettings.applySaved(this)
        super.onCreate(savedInstanceState)

        binding = ActivityVoiceBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.micButton.clipToOutline = true
        binding.manualAddressField.clipToOutline = true
        binding.resultCard.clipToOutline = true
        binding.backButton.setOnClickListener { finish() }
        binding.statusText.doAfterTextChanged { binding.statusText.isVisible = !it.isNullOrEmpty() }

        binding.micSettingsButton.setOnClickListener {
            val target = settingsPackage ?: return@setOnClickListener
            try {
                startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", target, null)))
            } catch (_: ActivityNotFoundException) {
                binding.statusText.setText(R.string.voice_settings_unavailable)
            }
        }
        binding.micButton.setOnClickListener {
            val recognizer = speech.recognizer
            if (recognizer != null) {
                if (speech.phase == SpeechPhase.LISTENING) {
                    processing(recognizer)
                    recognizer.stopListening()
                }
            } else if (hasMicrophonePermission()) {
                startListening()
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        binding.manualButton.setOnClickListener {
            speech.recognizer?.let { releaseSpeech(it, cancel = true) }
            val address = parseManualCellAddress(binding.manualAddressInput.text?.toString().orEmpty())
            resetQuery()
            if (address == null) {
                binding.manualAddressInput.error =
                    getString(R.string.stock_invalid_address, getString(R.string.stock_address_example))
                return@setOnClickListener
            }
            WindowCompat.getInsetsController(window, binding.manualAddressInput)
                .hide(WindowInsetsCompat.Type.ime())
            showStock(address)
        }
        binding.manualAddressInput.setOnEditorActionListener { _, action, _ ->
            action == EditorInfo.IME_ACTION_SEARCH && binding.manualButton.isEnabled &&
                binding.manualButton.performClick()
        }

        output = RussianSpeechOutput(this) { status ->
            binding.ttsStatusText.isVisible = status != SpeechOutputStatus.READY
            if (status != SpeechOutputStatus.READY) {
                binding.ttsStatusText.setText(if (status == SpeechOutputStatus.NO_VOICE) R.string.stock_no_russian_voice else R.string.stock_synthesis_failed)
            }
        }
        output.start()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) binding.statusText.setText(R.string.voice_no_recognizer)
    }

    private fun startListening() {
        if (speech.recognizer != null) return
        resetQuery()
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            binding.statusText.setText(R.string.voice_no_recognizer)
            return
        }
        val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
        speech.start(recognizer)
        renderMic()
        binding.statusText.setText(R.string.voice_connecting)
        armTimeout()
        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = listening(recognizer, R.string.voice_listening)
            override fun onBeginningOfSpeech() = listening(recognizer, R.string.voice_hearing)
            override fun onEndOfSpeech() = processing(recognizer)
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onPartialResults(partialResults: Bundle?) = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onError(error: Int) {
                if (!releaseSpeech(recognizer)) return
                if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    showMicrophonePermissionError()
                } else {
                    binding.statusText.text = recognitionErrorMessage(error)
                }
            }

            override fun onResults(results: Bundle?) {
                if (!releaseSpeech(recognizer)) return
                val phrases = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val parsed = phrases.firstNotNullOfOrNull { phrase ->
                    parseSpokenCellAddress(phrase)?.let { address -> address to phrase }
                }
                if (parsed == null) {
                    binding.statusText.setText(R.string.voice_not_recognized)
                    return
                }
                binding.manualAddressInput.setText(parsed.second)
                showStock(parsed.first)
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.voice_prompt))
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)

            // Даём кладовщику время на паузу между частями адреса.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
        }

        try {
            recognizer.startListening(intent)
        } catch (_: SecurityException) {
            releaseSpeech(recognizer)
            showMicrophonePermissionError()
        }
    }

    private fun listening(recognizer: SpeechRecognizer, message: Int) {
        if (!speech.heard(recognizer)) return
        binding.root.removeCallbacks(responseTimeout)
        renderMic()
        binding.statusText.setText(message)
    }

    private fun processing(recognizer: SpeechRecognizer) {
        if (!speech.endOfSpeech(recognizer)) return
        renderMic()
        binding.statusText.setText(R.string.voice_processing)
        armTimeout()
    }

    private fun releaseSpeech(recognizer: SpeechRecognizer, cancel: Boolean = false): Boolean {
        if (!speech.finish(recognizer)) return false
        binding.root.removeCallbacks(responseTimeout)
        if (cancel) recognizer.cancel()
        recognizer.destroy()
        renderMic()
        return true
    }

    private fun armTimeout() {
        binding.root.removeCallbacks(responseTimeout)
        binding.root.postDelayed(responseTimeout, 15_000L)
    }

    private fun renderMic() {
        val label = when (speech.phase) {
            SpeechPhase.IDLE -> R.string.stock_say
            SpeechPhase.CONNECTING -> R.string.voice_connecting
            SpeechPhase.LISTENING -> R.string.voice_stop
            SpeechPhase.PROCESSING -> R.string.voice_processing
        }
        val recording = speech.phase == SpeechPhase.LISTENING
        binding.micButton.isEnabled = recording || speech.phase == SpeechPhase.IDLE
        binding.micLabel.setText(label)
        binding.micButton.contentDescription = getString(label)
        binding.micIcon.setImageResource(if (recording) R.drawable.stock_stop else R.drawable.ui_mic)
    }

    private fun hasMicrophonePermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    private fun showMicrophonePermissionError() {
        if (!hasMicrophonePermission()) {
            showSettingsAction(packageName, getString(R.string.voice_app_mic_permission))
            return
        }
        val apps = packageManager.queryIntentServices(Intent(RecognitionService.SERVICE_INTERFACE), 0)
            .map { it.serviceInfo.applicationInfo }
            .distinctBy { it.packageName }
        val provider = apps.singleOrNull()
        if (provider != null &&
            packageManager.checkPermission(Manifest.permission.RECORD_AUDIO, provider.packageName) != PackageManager.PERMISSION_GRANTED
        ) {
            val requestsMic = try {
                packageManager.getPackageInfo(provider.packageName, PackageManager.GET_PERMISSIONS)
                    .requestedPermissions?.contains(Manifest.permission.RECORD_AUDIO) == true
            } catch (_: PackageManager.NameNotFoundException) {
                false
            }
            if (requestsMic) {
                val label = packageManager.getApplicationLabel(provider)
                showSettingsAction(provider.packageName, getString(R.string.voice_provider_mic_permission, label))
                return
            }
        }
        showSettingsAction(null, getString(R.string.voice_service_permission_error))
    }

    private fun showSettingsAction(target: String?, message: String) {
        settingsPackage = target
        binding.micSettingsButton.isVisible = target != null
        binding.statusText.text = message
    }

    private fun recognitionErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            getString(R.string.stock_no_speech)

        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER ->
            getString(R.string.voice_error_network)

        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED -> getString(R.string.voice_language_unsupported)
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> getString(R.string.voice_language_missing)

        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            getString(R.string.voice_error_busy)

        SpeechRecognizer.ERROR_AUDIO ->
            getString(R.string.voice_error_audio)

        else -> getString(R.string.voice_service_error)
    }

    private fun resetQuery() {
        stockQuery?.cancel()
        output.stop()
        binding.manualAddressInput.error = null
        binding.resultCard.isVisible = false
        binding.resultRows.removeAllViews()
        showSettingsAction(null, "")
    }

    private fun showStock(address: String) {
        binding.statusText.text = getString(R.string.stock_loading, address)

        stockQuery = lifecycleScope.launch {
            try {
                val stock = repository.getCellStock(address)
                renderStock(stock)
            } catch (exception: CancellationException) {
                throw exception
            } catch (exception: ApiException) {
                val message = if (exception.code == "cell_not_found") {
                    getString(R.string.voice_address_not_found, address)
                } else {
                    getString(R.string.voice_error, exception.message)
                }
                binding.statusText.text = message
                speak(if (exception.code == "cell_not_found") getString(R.string.voice_address_not_found, spokenAddress(address)) else message)
            } catch (exception: Exception) {
                val message = getString(R.string.voice_error, exception.message.orEmpty())
                binding.statusText.text = message
                speak(message)
            }
        }
    }

    private fun renderStock(stock: CellStockDto) {
        binding.statusText.text = ""
        binding.addressText.text = stock.address
        binding.resultCard.isVisible = true
        binding.resultText.isVisible = stock.rows.size != 1
        if (stock.rows.isEmpty()) {
            binding.resultText.text = getString(R.string.voice_empty_cell, stock.address)
            speak(getString(R.string.voice_speak_empty, spokenAddress(stock.address)))
            return
        }

        val spokenRows = stock.rows.map { row ->
            val item = StockRowBinding.inflate(layoutInflater, binding.resultRows, false)
            val unit = row.unit.ifBlank { getString(R.string.stock_default_unit) }
            val quantity = getString(R.string.stock_quantity, row.qty, unit)
            item.productName.text = row.name
            item.sku.text = row.sku
            item.sku.isVisible = row.sku.isNotBlank()
            item.quantity.text = quantity
            binding.resultRows.addView(item.root)
            "${row.name}, ${spokenStockQuantity(row.qty, unit)}"
        }
        binding.resultText.text = getString(R.string.stock_total, stock.total)
        speak("В ячейке ${spokenAddress(stock.address)}. ${spokenRows.joinToString(". ")}.")
    }

    private fun speak(text: String) {
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) output.speak(text)
    }

    override fun onPause() {
        output.stop()
        super.onPause()
    }

    override fun onResume() {
        super.onResume()
        val target = settingsPackage ?: return
        if (packageManager.checkPermission(Manifest.permission.RECORD_AUDIO, target) == PackageManager.PERMISSION_GRANTED) {
            showSettingsAction(null, "")
        }
    }

    override fun onStop() {
        speech.recognizer?.let {
            releaseSpeech(it, cancel = true)
            binding.statusText.setText(R.string.voice_stopped)
        }
        super.onStop()
    }

    override fun onDestroy() {
        output.close()
        super.onDestroy()
    }
}
