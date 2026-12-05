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
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.onestankin.smartWH.R
import com.onestankin.smartWH.SmartWarehouseApplication
import com.onestankin.smartWH.data.remote.ApiException
import com.onestankin.smartWH.data.remote.dto.CellStockDto
import com.onestankin.smartWH.databinding.ActivityVoiceBinding
import com.onestankin.smartWH.ui.settings.ThemeSettings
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
    private var ttsLanguageAvailable = false

    /** Фразы, которые нужно озвучить сразу после готовности TTS. */
    private val pendingSpeech = ArrayDeque<String>()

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

        binding.backButton.setOnClickListener { finish() }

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
            val typed = binding.manualAddressInput.text?.toString().orEmpty().trim()
            if (typed.isEmpty()) {
                binding.manualAddressLayout.error = getString(R.string.voice_not_recognized)
                return@setOnClickListener
            }
            binding.manualAddressLayout.error = null
            handlePhrase(typed)
        }

        initTextToSpeech()
        initSpeechRecognizer()
    }

    private fun initTextToSpeech() {
        textToSpeech = TextToSpeech(this) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (!ttsReady) return@TextToSpeech

            val locale = Locale("ru", "RU")
            ttsLanguageAvailable = textToSpeech?.isLanguageAvailable(locale) !=
                TextToSpeech.LANG_MISSING_DATA &&
                textToSpeech?.isLanguageAvailable(locale) != TextToSpeech.LANG_NOT_SUPPORTED

            textToSpeech?.language = locale
            textToSpeech?.setOnUtteranceProgressListener(utteranceListener)

            while (pendingSpeech.isNotEmpty()) {
                speakNow(pendingSpeech.removeFirst())
            }
        }
    }

    private val utteranceListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = Unit

        override fun onDone(utteranceId: String?) = Unit

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = Unit

        override fun onError(utteranceId: String?, errorCode: Int) = Unit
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
                    setListening(false)
                    binding.statusText.text = recognitionErrorMessage(error)
                }

                override fun onResults(results: Bundle?) {
                    setListening(false)

                    val phrases = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        .orEmpty()

                    val parsed = phrases.firstNotNullOfOrNull { phrase ->
                        parseAddress(phrase)?.let { it to phrase }
                    }

                    if (parsed == null) {
                        binding.statusText.setText(R.string.voice_not_recognized)
                        return
                    }

                    // Сохраняем исходную фразу рядом с адресом: видно,
                    // что именно услышал распознаватель.
                    binding.manualAddressInput.setText(parsed.second)
                    handlePhrase(parsed.second)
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

        binding.statusText.setText(R.string.voice_listening)
        binding.addressText.visibility = View.GONE
        binding.resultText.text = ""

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ru-RU")
            putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.voice_prompt))
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 5)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)

            // Не обрываем фразу через 4 секунды тишины: оператору нужно
            // время идти по складу и произнести адрес целиком.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
        }

        setListening(true)
        recognizer.startListening(intent)
    }

    private fun stopListening() {
        speechRecognizer?.stopListening()
        setListening(false)
        binding.statusText.setText(R.string.voice_stopped)
    }

    private fun setListening(value: Boolean) {
        listening = value
        binding.micButton.setText(
            if (value) R.string.voice_stop else R.string.voice_say
        )
    }

    private fun recognitionErrorMessage(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NO_MATCH,
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            getString(R.string.voice_error_no_speech)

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

    private fun handlePhrase(phrase: String) {
        val address = parseAddress(phrase)

        if (address == null) {
            binding.statusText.setText(R.string.voice_not_recognized)
            speak(getString(R.string.voice_not_recognized))
            return
        }

        binding.addressText.text = getString(R.string.voice_recognized_address, address)
        binding.addressText.visibility = View.VISIBLE
        binding.statusText.text = ""

        lifecycleScope.launch {
            try {
                val stock = repository.getCellStock(address)
                renderStock(stock)
            } catch (exception: ApiException) {
                val message = if (exception.code == "cell_not_found") {
                    getString(R.string.voice_address_not_found, address)
                } else {
                    getString(R.string.voice_error, exception.message)
                }
                binding.statusText.text = message
                speak(message)
            } catch (exception: Exception) {
                binding.statusText.text = getString(
                    R.string.voice_error,
                    exception.message.orEmpty()
                )
            }
        }
    }

    private fun renderStock(stock: CellStockDto) {
        if (stock.rows.isEmpty()) {
            val message = getString(R.string.voice_empty_cell, stock.address)
            binding.statusText.text = message
            binding.resultText.text = message
            speak(getString(R.string.voice_speak_empty, stock.address))
            return
        }

        val lines = stock.rows.map { row ->
            val unit = row.unit.ifBlank { "шт." }
            "${row.name} — ${row.qty} $unit"
        }

        binding.resultText.text = buildString {
            append("Всего: ")
            append(stock.total)
            append("\n\n")
            append(lines.joinToString("\n"))
        }
        binding.statusText.text = ""

        val spoken = buildString {
            append("В ячейке ")
            append(stock.address)
            append(": ")
            append(
                stock.rows.joinToString(", ") { row ->
                    val unit = row.unit.ifBlank { "шт." }
                    "${row.name} ${row.qty} $unit"
                }
            )
        }
        speak(spoken)
    }

    /**
     * Озвучивает ответ. Если движок ещё инициализируется, фраза ждёт
     * его готовности, а не теряется.
     */
    private fun speak(text: String) {
        if (text.isBlank()) return
        if (!ttsReady) {
            pendingSpeech.addLast(text)
            return
        }
        speakNow(text)
    }

    private fun speakNow(text: String) {
        if (!ttsLanguageAvailable) return
        textToSpeech?.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            UUID.randomUUID().toString()
        )
    }

    override fun onPause() {
        if (listening) {
            speechRecognizer?.cancel()
            setListening(false)
        }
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

    /**
     * Достаёт адрес из фразы «остатки в ячейке А-1-1».
     * Понимает кириллицу, латиницу, дефисы и пробелы вместо дефисов.
     */
    private fun parseAddress(phrase: String): String? {
        val normalized = phrase.replace('ё', 'е').replace('Ё', 'Е')
        val patterns = listOf(
            Regex("([A-Za-zА-Яа-я])\\s*[-–—]?\\s*(\\d{1,2})\\s*[-–—]\\s*(\\d{1,2})"),
            Regex("([A-Za-zА-Яа-я])\\s+(\\d{1,2})\\s+(\\d{1,2})"),
        )

        for (pattern in patterns) {
            val match = pattern.find(normalized) ?: continue
            val letter = match.groupValues[1].uppercase()
            val zone = match.groupValues[2]
            val aisle = match.groupValues[3]
            return "${latinZone(letter)}-$zone-$aisle"
        }

        return null
    }

    private fun latinZone(zone: String): String = when (zone) {
        "А" -> "A"
        "В" -> "B"
        "С" -> "C"
        "Е" -> "E"
        "К" -> "K"
        "М" -> "M"
        "Н" -> "H"
        "О" -> "O"
        "Р" -> "P"
        "Т" -> "T"
        "У" -> "Y"
        "Х" -> "X"
        else -> zone
    }
}
