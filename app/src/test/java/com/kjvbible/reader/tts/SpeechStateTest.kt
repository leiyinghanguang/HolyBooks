package com.kjvbible.reader.tts

import com.kjvbible.reader.data.Verse
import com.kjvbible.reader.ui.isSpeechVerse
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

    @Test
    fun `chapter playback queue starts at requested chapter not book beginning`() {
        val verses = listOf(
            Verse(1, 1, 1, "chapter one", false),
            Verse(1, 5, 1, "chapter five first", false),
            Verse(1, 5, 2, "chapter five second", false),
            Verse(1, 6, 1, "chapter six", false),
        )
        val queued = speechItemsFrom(verses, startChapter = 5, startVerse = 1)
        assertEquals(5, queued.first().chapter)
        assertEquals(1, queued.first().verse)
        assertEquals(listOf(5, 5, 6), queued.map { it.chapter })
    }

    @Test
    fun `current speech verse is highlighted only on its matching location`() {
        val state = SpeechState(playing = true, bookId = 1, chapter = 5, verse = 3)
        assertTrue(isSpeechVerse(state, bookId = 1, chapter = 5, verse = 3))
        assertFalse(isSpeechVerse(state, bookId = 1, chapter = 5, verse = 4))
        assertFalse(isSpeechVerse(state, bookId = 1, chapter = 4, verse = 3))
        assertTrue(isSpeechVerse(state.copy(playing = false, paused = true), 1, 5, 3))
        assertFalse(isSpeechVerse(SpeechState(), 1, 5, 3))
    }

    @Test
    fun `chapter boundary advances to the first item of the next chapter`() {
        val verses = listOf(
            Verse(1, 5, 1, "five one", false),
            Verse(1, 5, 2, "five two", false),
            Verse(1, 6, 1, "six one", false),
        )
        val nextIndex = nextSpeechItemIndex(currentIndex = 1, itemCount = verses.size)
        assertEquals(2, nextIndex)
        assertEquals(6, verses[nextIndex!!].chapter)
        assertEquals(1, verses[nextIndex].verse)
        assertNull(nextSpeechItemIndex(currentIndex = 2, itemCount = verses.size))
    }

    @Test
    fun `continuous queue crosses from jonah into micah`() {
        val verses = listOf(
            Verse(31, 1, 1, "obadiah", false),
            Verse(32, 4, 1, "jonah four one", false),
            Verse(32, 4, 2, "jonah four two", false),
            Verse(33, 1, 1, "micah one one", false),
        )
        val queued = speechItemsFrom(verses, startBookId = 32, startChapter = 4, startVerse = 1)
        assertEquals(listOf(32, 32, 33), queued.map { it.bookId })
        assertEquals(33, queued.last().bookId)
        assertEquals(1, queued.last().chapter)
        assertEquals(1, queued.last().verse)
    }
}
