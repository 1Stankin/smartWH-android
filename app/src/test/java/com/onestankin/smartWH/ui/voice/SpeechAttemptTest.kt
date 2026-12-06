package com.onestankin.smartWH.ui.voice

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechAttemptTest {
    @Test
    fun permissionFailureDuringConnectionNeverEntersRecording() {
        val attempt = SpeechAttempt<Any>()
        val first = Any()
        attempt.start(first)
        assertEquals(SpeechPhase.CONNECTING, attempt.phase)
        assertTrue(attempt.finish(first))
        assertEquals(SpeechPhase.IDLE, attempt.phase)
    }

    @Test
    fun staleCallbacksCannotStopANewAttemptOrReopenAFinishedMicrophone() {
        val attempt = SpeechAttempt<Any>()
        val old = Any()
        val current = Any()
        attempt.start(old)
        assertTrue(attempt.finish(old))
        attempt.start(current)
        assertFalse(attempt.finish(old))
        assertFalse(attempt.heard(old))
        assertEquals(SpeechPhase.CONNECTING, attempt.phase)
        assertTrue(attempt.heard(current))
        assertEquals(SpeechPhase.LISTENING, attempt.phase)
        assertTrue(attempt.endOfSpeech(current))
        assertFalse(attempt.heard(current))
        assertEquals(SpeechPhase.PROCESSING, attempt.phase)
        assertTrue(attempt.finish(current))
        assertEquals(SpeechPhase.IDLE, attempt.phase)
    }
}
