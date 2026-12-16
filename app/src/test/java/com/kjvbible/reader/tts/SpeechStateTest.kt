package com.kjvbible.reader.tts

import com.kjvbible.reader.data.Verse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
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

    @Test
    fun `finished verse advances and selected verse keeps the rest of the book queued`() {
        val verses = listOf(
            Verse(1, 1, 1, "one", false),
            Verse(1, 1, 2, "two", false),
            Verse(1, 2, 1, "new chapter", false),
        )
        assertEquals(1, nextSpeechItemIndex(0, verses.size))
        assertEquals(2, nextSpeechItemIndex(1, verses.size))
        assertNull(nextSpeechItemIndex(2, verses.size))
        assertEquals(listOf(verses[1], verses[2]), speechItemsFrom(verses, 1, 2))
        assertEquals(emptyList<Verse>(), speechItemsFrom(verses, 9, 9))
    }
}
