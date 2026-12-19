package com.kjvbible.reader.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kjvbible.reader.tts.onlineSeekMs
import com.kjvbible.reader.tts.spokenVerseAt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class QuranAudioCatalogTest {
    private val catalog = QuranAudioCatalog(ApplicationProvider.getApplicationContext<Application>())

    @Test
    fun allSurahsUseTheirOwnRecordingAndVerseNumbering() {
        val recordings = catalog.chapters(1001)
        assertEquals(114, recordings.size)
        assertEquals(6236, recordings.sumOf { it.verseStartMs.size })
        recordings.forEachIndexed { index, chapter ->
            assertEquals(1001 + index, chapter.bookId)
            assertEquals(1, chapter.chapter)
            val number = (index + 1).toString().padStart(3, '0')
            assertEquals("https://server7.mp3quran.net/s_gmd/$number.mp3", chapter.url)
            val starts = chapter.verseStartMs.map { requireNotNull(it) }
            assertTrue(starts.first() >= 0 && starts.zipWithNext().all { (a, b) -> a < b })
        }
        assertEquals(1114, catalog.chapters(1114).single().bookId)
        assertTrue(catalog.chapters(1).isEmpty())
    }

    @Test
    fun introductionsAndRepeatsDoNotShiftTheSeekTarget() {
        val opening = catalog.chapters(1001).first().verseStartMs
        assertEquals(7, opening.size)
        assertEquals(3753, onlineSeekMs(opening, 1))
        val second = catalog.chapters(1002).first().verseStartMs
        assertEquals(286, second.size)
        assertNull(spokenVerseAt(second, 5499))
        assertEquals(1, spokenVerseAt(second, 5500))
        assertEquals(13900, onlineSeekMs(second, 2))
        val repeated = catalog.chapters(1016).first().verseStartMs
        assertEquals(128, repeated.size)
        assertEquals(1750950, onlineSeekMs(repeated, 109))
        assertEquals(109, spokenVerseAt(repeated, 1757545))
    }
}
