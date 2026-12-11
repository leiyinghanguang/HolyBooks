package com.kjvbible.reader.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechStateTest {
    @Test
    fun `default state is silent`() {
        val state = SpeechState()
        assertFalse(state.playing)
        assertFalse(state.paused)
        assertNull(state.verse)
        assertNull(state.error)
    }

    @Test
    fun `pause and resume retain verse and chapter mode`() {
        val state = SpeechState(playing = true, chapterMode = true, verse = 25)
        val paused = state.copy(playing = false, paused = true)
        val resumed = paused.copy(playing = true, paused = false)
        assertEquals(25, paused.verse)
        assertTrue(paused.chapterMode)
        assertEquals(25, resumed.verse)
        assertTrue(resumed.chapterMode)
    }
}
