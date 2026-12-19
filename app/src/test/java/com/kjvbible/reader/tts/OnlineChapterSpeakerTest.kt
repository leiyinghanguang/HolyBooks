package com.kjvbible.reader.tts

import com.kjvbible.reader.data.OnlineChapter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class OnlineChapterSpeakerTest {
    @Test
    fun segmentSeeksRespectTheFirstSelectedVerseAndSubsequentOffsets() {
        val intro = OnlineChapter(47, 1, "chapter2", List(20) { null } + listOf(500, 5300, 10100, 15600),
            firstVerse = 21, endMs = 23300)
        val second = OnlineChapter(47, 2, "chapter2", listOf(23300, 28000), firstVerse = 1)
        assertEquals(10_100, intro.seekPosition(0, 23))
        assertEquals(500, intro.seekPosition(0, null))
        assertEquals(500, intro.seekPosition(1, 23))
        assertEquals(23_300, second.seekPosition(2, 23))
        assertTrue(sharesRecordingBoundary(intro, second))
        assertFalse(sharesRecordingBoundary(intro, second.copy(url = "different")))
        assertFalse(sharesRecordingBoundary(intro, second.copy(firstVerse = 2)))
    }

    @Test
    fun fallbackFollowsPlaybackAcrossChaptersAndRespectsInitialSeek() {
        val loading = SpeechState(initialized = true, loading = true)
        assertEquals(31, onlineFallbackVerse(0, loading, 31))
        assertNull(onlineFallbackVerse(1, loading, 31))
        val active = SpeechState(initialized = true, playing = true, verse = 5)
        assertEquals(5, onlineFallbackVerse(0, active, 2))
        assertEquals(5, onlineFallbackVerse(1, active, 31))
        assertEquals(5, onlineFallbackVerse(1, active, null))
        assertNull(onlineFallbackVerse(1, active.copy(verse = null), 31))
    }

    @Test
    fun introAndOmittedVersesDoNotShiftHighlighting() {
        val starts = listOf(1_600, null, 5_300)
        assertNull(spokenVerseAt(starts, 0))
        assertNull(spokenVerseAt(starts, 1_599))
        assertEquals(1, spokenVerseAt(starts, 1_600))
        assertEquals(1, spokenVerseAt(starts, 5_299))
        assertEquals(3, spokenVerseAt(starts, 5_300))
        val sparse = listOf(null, 900, null)
        assertNull(spokenVerseAt(sparse, 899))
        assertEquals(2, spokenVerseAt(sparse, 900))
        assertEquals(2, spokenVerseAt(sparse, 10_000))
    }

    @Test
    fun selectedVerseUsesItsTimingForOnlineSeek() {
        val starts = listOf(null, 1_600, null, 5_600)
        assertEquals(0, onlineSeekMs(starts, null))
        assertEquals(0, onlineSeekMs(starts, 1))
        assertEquals(1_600, onlineSeekMs(starts, 2))
        assertEquals(0, onlineSeekMs(starts, 3))
        assertEquals(5_600, onlineSeekMs(starts, 4))
        assertEquals(0, onlineSeekMs(starts, 5))
        assertEquals(0, onlineSeekMs(emptyList(), 2))
    }

    @Test
    fun verseProgressUsesExactTimestampBoundaries() {
        val starts = listOf(0, 2_500, 7_000)
        assertEquals(1, spokenVerseAt(starts, 0))
        assertEquals(1, spokenVerseAt(starts, 2_499))
        assertEquals(2, spokenVerseAt(starts, 2_500))
        assertEquals(2, spokenVerseAt(starts, 6_999))
        assertEquals(3, spokenVerseAt(starts, 7_000))
        assertEquals(3, spokenVerseAt(starts, 20_000))
        assertNull(spokenVerseAt(emptyList(), 20_000))
    }
}
