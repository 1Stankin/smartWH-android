package com.onestankin.smartWH.ui.voice

import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import java.util.UUID

/** Select an installed offline Russian voice without changing Android's TTS settings. */
internal class RussianSpeechOutput(context: Context, private val onStatus: (SpeechOutputStatus) -> Unit) {
    private val app = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private val probes = russianVoiceProbes(installedEngines()).iterator()
    private var activeProbe: RussianVoiceProbe? = null
    private var failedDuringSpeech = false
    private var engine: TextToSpeech? = null
    private var selectedVoice: Voice? = null
    private var text: String? = null
    private var utterance: String? = null
    private var generation = 0
    private val timeout = Runnable { nextEngine() }

    private fun installedEngines(): List<String> {
        val installed = app.packageManager
            .queryIntentServices(Intent(TextToSpeech.Engine.INTENT_ACTION_TTS_SERVICE), 0)
            .map { it.serviceInfo.packageName }
            .distinct()
        val preferred = Settings.Secure.getString(app.contentResolver, Settings.Secure.TTS_DEFAULT_SYNTH)
        return installed.sortedBy { it != preferred }
    }

    fun start() = nextEngine()

    private fun nextEngine() {
        releaseEngine()
        if (!probes.hasNext()) {
            text = null
            onStatus(if (failedDuringSpeech) SpeechOutputStatus.ENGINE_ERROR else SpeechOutputStatus.NO_VOICE)
            return
        }
        val probe = probes.next()
        activeProbe = probe
        val current = generation
        main.postDelayed(timeout, 5000L)
        engine = TextToSpeech(app, { status ->
            main.post {
                if (current != generation) return@post
                main.removeCallbacks(timeout)
                val tts = engine ?: return@post
                if (status == TextToSpeech.SUCCESS) selectedVoice = selectRussianVoice(tts, probe)
                if (selectedVoice == null) {
                    nextEngine()
                } else {
                    Log.i("SmartWH.TTS", "Selected engine=${probe.engine} voice=${selectedVoice?.name} locale=${selectedVoice?.locale}")
                    tts.setOnUtteranceProgressListener(listener)
                    onStatus(SpeechOutputStatus.READY)
                    text?.let(::speak)
                }
            }
        }, probe.engine)
    }

    private fun RussianVoiceProbe.accepts(voice: Voice): Boolean =
        accepts(voice.name, voice.locale, voice.isNetworkConnectionRequired, voice.features.orEmpty())

    private fun selectRussianVoice(tts: TextToSpeech, probe: RussianVoiceProbe): Voice? {
        val available = tts.voices.orEmpty().filter { probe.accepts(it) }.sortedWith(
            compareByDescending<Voice> { probe.engine == "com.google.android.tts" && it.name == "ru-ru-x-rud-local" }
                .thenByDescending { it.quality }
                .thenBy { it.latency }
                .thenBy { it.name }
        )
        for (voice in available) {
            if (tts.setVoice(voice) != TextToSpeech.SUCCESS) continue
            val selected = tts.voice
            if (selected != null && probe.accepts(selected) && selected.name == voice.name) return selected
        }
        return null
    }

    fun speak(message: String) {
        text = message
        val tts = engine ?: return
        val voice = selectedVoice ?: return
        // Android may reconnect after its engine process restarts. Confirm which voice will receive the text.
        val current = tts.voice
        if (current == null || activeProbe?.accepts(current) != true || current.name != voice.name) {
            nextEngine()
            return
        }
        val id = UUID.randomUUID().toString()
        utterance = id
        if (tts.speak(message, TextToSpeech.QUEUE_FLUSH, null, id) == TextToSpeech.ERROR) speechFailed()
    }

    private val listener = object : UtteranceProgressListener() {
        override fun onStart(id: String?) = Unit

        override fun onDone(id: String?) {
            main.post {
                if (id != null && id == utterance) {
                    utterance = null
                    text = null
                }
            }
        }

        @Deprecated("Deprecated in Java")
        override fun onError(id: String?) {
            main.post { if (id != null && id == utterance) speechFailed() }
        }
    }

    private fun speechFailed() {
        failedDuringSpeech = true
        nextEngine()
    }

    fun stop() {
        text = null
        utterance = null
        engine?.stop()
    }

    fun close() {
        text = null
        releaseEngine()
    }

    private fun releaseEngine() {
        generation++
        main.removeCallbacks(timeout)
        selectedVoice = null
        utterance = null
        engine?.stop()
        engine?.shutdown()
        engine = null
    }
}

internal enum class SpeechOutputStatus { READY, NO_VOICE, ENGINE_ERROR }
