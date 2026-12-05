package com.onestankin.smartWH.ui.voice

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.View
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
import java.util.Locale
import java.util.UUID

/**
 * Голосовой запрос остатков: распознаёт адрес ячейки, показывает товары
 * и озвучивает ответ.
 */
class VoiceQueryActivity : AppCompatActivity() {

    private lateinit var binding: ActivityVoiceBinding

    private val repository by lazy {
        (application as SmartWarehouseApplication).container.taskRepository
    }

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var ttsUnavailable = false
    private var pendingSpeech: String? = null
    private var stockQuery: Job? = null

    private var listening = false

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListening()
        } else {
            binding.statusText.setText(R.string.voice_permission)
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

        binding.micButton.setOnClickListener {
            if (listening) {
                stopListening()
                return@setOnClickListener
            }
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED
            ) {
                startListening()
            } else {
                permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }

        binding.manualButton.setOnClickListener {
            val address = parseSpokenCellAddress(binding.manualAddressInput.text?.toString().orEmpty())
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

        initTextToSpeech()
        initSpeechRecognizer()
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(this) { status ->
            // Колбэк движка может прийти до возврата из конструктора.
            binding.root.post {
                if (isDestroyed) return@post
                val engine = textToSpeech ?: return@post
                if (status != TextToSpeech.SUCCESS ||
                    engine.setLanguage(Locale.forLanguageTag("ru-RU")) < TextToSpeech.LANG_AVAILABLE
                ) {
                    ttsUnavailable = true
                    pendingSpeech = null
                    showSpeechUnavailable()
                    return@post
                }
                ttsReady = true
                engine.setOnUtteranceProgressListener(utteranceListener)
                pendingSpeech?.let(::speak)
                pendingSpeech = null
            }
        }
    }

    private fun showSpeechUnavailable() {
        binding.ttsStatusText.visibility = View.VISIBLE
    }

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) {
            runOnUiThread { if (!isDestroyed) binding.ttsStatusText.visibility = View.GONE }
        }
        override fun onDone(utteranceId: String?) = Unit

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) {
            runOnUiThread { if (!isDestroyed) showSpeechUnavailable() }
        }
    }

    private fun initSpeechRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            binding.statusText.text = getString(R.string.voice_no_recognizer)
            return
        }

        speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
            setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    binding.statusText.setText(R.string.voice_listening)
                }

                override fun onBeginningOfSpeech() {
                    binding.statusText.setText(R.string.voice_hearing)
                }

                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    binding.statusText.setText(R.string.voice_processing)
                }

                override fun onError(error: Int) {
                    if (!listening) return
                    setListening(false)
                    binding.statusText.text = recognitionErrorMessage(error)
                }

                override fun onResults(results: Bundle?) {
                    if (!listening) return
                    setListening(false)

                    val phrases = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        .orEmpty()

                    val parsed = phrases.firstNotNullOfOrNull { phrase ->
                        parseSpokenCellAddress(phrase)?.let { address -> address to phrase }
                    }

                    if (parsed == null) {
                        binding.statusText.setText(R.string.voice_not_recognized)
                        return
                    }

                    // Сохраняем исходную фразу рядом с адресом: видно,
                    // что именно услышал распознаватель.
                    binding.manualAddressInput.setText(parsed.second)
                    showStock(parsed.first)
                }

                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })
        }
    }

    private fun startListening() {
        val recognizer = speechRecognizer ?: run {
            binding.statusText.setText(R.string.voice_no_recognizer)
            return
        }

        resetQuery()
        binding.statusText.setText(R.string.voice_listening)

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

        setListening(true)
        recognizer.startListening(intent)
    }

    private fun stopListening() {
        speechRecognizer?.stopListening()
        // Следующий запрос можно начать после окончательного результата распознавания.
        binding.micButton.isEnabled = false
        binding.statusText.setText(R.string.voice_processing)
    }

    private fun setListening(value: Boolean) {
        listening = value
        binding.micButton.isEnabled = true
        binding.manualButton.isEnabled = !value
        val label = getString(if (value) R.string.voice_stop else R.string.stock_say)
        binding.micLabel.text = label
        binding.micButton.contentDescription = label
        binding.micIcon.setImageResource(if (value) R.drawable.stock_stop else R.drawable.ui_mic)
    }

    private fun recognitionErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            getString(R.string.stock_no_speech)

        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
        SpeechRecognizer.ERROR_SERVER ->
            getString(R.string.voice_error_network)

        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            getString(R.string.voice_permission)

        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            getString(R.string.voice_error_busy)

        SpeechRecognizer.ERROR_AUDIO ->
            getString(R.string.voice_error_audio)

        else -> getString(R.string.voice_not_recognized)
    }

    private fun resetQuery() {
        stockQuery?.cancel()
        pendingSpeech = null
        textToSpeech?.stop()
        binding.manualAddressInput.error = null
        binding.resultCard.isVisible = false
        binding.resultRows.removeAllViews()
        binding.statusText.text = ""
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
                speak(message)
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
            speak(getString(R.string.voice_speak_empty, stock.address))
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
            "${row.name} $quantity"
        }
        binding.resultText.text = getString(R.string.stock_total, stock.total)
        speak("В ячейке ${stock.address}: ${spokenRows.joinToString(", ")}")
    }

    private fun speak(text: String) {
        if (ttsUnavailable || !lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        if (!ttsReady) {
            pendingSpeech = text
            return
        }
        if (textToSpeech?.speak(text, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString()) ==
            TextToSpeech.ERROR
        ) {
            showSpeechUnavailable()
        }
    }

    override fun onPause() {
        if (listening) {
            setListening(false)
            speechRecognizer?.cancel()
        }
        pendingSpeech = null
        textToSpeech?.stop()
        super.onPause()
    }

    override fun onDestroy() {
        speechRecognizer?.destroy()
        speechRecognizer = null
        textToSpeech?.stop()
        textToSpeech?.shutdown()
        textToSpeech = null
        super.onDestroy()
    }
}
