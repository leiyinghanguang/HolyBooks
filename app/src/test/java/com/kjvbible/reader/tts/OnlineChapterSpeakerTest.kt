package com.kjvbible.reader.tts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OnlineChapterSpeakerTest {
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
