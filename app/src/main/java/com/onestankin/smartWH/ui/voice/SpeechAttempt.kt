package com.onestankin.smartWH.ui.voice

internal enum class SpeechPhase { IDLE, CONNECTING, LISTENING, PROCESSING }

/** Callbacks from a released recognizer may still be queued on the main thread. */
internal class SpeechAttempt<T : Any> {
    var recognizer: T? = null
        private set
    var phase = SpeechPhase.IDLE
        private set

    fun start(source: T) {
        check(recognizer == null)
        recognizer = source
        phase = SpeechPhase.CONNECTING
    }

    fun heard(source: T): Boolean {
        if (recognizer !== source || phase == SpeechPhase.PROCESSING) return false
        phase = SpeechPhase.LISTENING
        return true
    }

    fun endOfSpeech(source: T): Boolean {
        if (recognizer !== source || phase == SpeechPhase.PROCESSING) return false
        phase = SpeechPhase.PROCESSING
        return true
    }

    fun finish(source: T): Boolean {
        if (recognizer !== source) return false
        recognizer = null
        phase = SpeechPhase.IDLE
        return true
    }
}
