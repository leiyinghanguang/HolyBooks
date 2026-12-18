package com.kjvbible.reader.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kjvbible.reader.tts.spokenVerseAt
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class OnlineAudioCatalogTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    private fun assertTimingsMatchRecording(source: String, chapters: List<OnlineChapter>) {
        if ("$source.json" !in app.assets.list("verse_timings").orEmpty()) {
            assertTrue(chapters.all { it.verseStartMs.isEmpty() })
            return
        }
        val data = app.assets.open("verse_timings/$source.json").bufferedReader().use { JSONObject(it.readText()) }
        assertEquals(data.length(), chapters.count { it.verseStartMs.isNotEmpty() })
        for (chapter in chapters) {
            val key = "${chapter.bookId}:${chapter.chapter}"
            val times = data.optJSONArray(key)
            if (times == null) {
                assertTrue(chapter.verseStartMs.isEmpty())
            } else {
                val expected = List(times.length()) { if (times.isNull(it)) null else times.getInt(it) }
                assertEquals("$source $key", expected, chapter.verseStartMs)
            }
        }
    }

    @Test
    fun malformedTimingsOnlyDisableHighlightingForAffectedChapters() {
        val data = parseVerseTimings(
            """{
                "1:1":[1200,null,3400], "1:2":[10,10], "1:3":[-1], "1:4":[110,90],
                "1:5":[1.5], "1:6":["30"], "1:7":[], "1:8":[null], "1:9":42, "1:10":[0,700]
            }""",
        )
        assertEquals(mapOf("1:1" to listOf(1200, null, 3400), "1:10" to listOf(0, 700)), data)
        assertTrue(parseVerseTimings("invalid").isEmpty())
        assertTrue(VerseTimings(app.assets).starts("missing", 1, 1).isEmpty())
    }

    @Test
    fun everyCuvSourceHasAllChaptersAndUsesPinnedEncodedUrls() {
        val catalog = CuvAudioCatalog(app)
        for (source in listOf("rock", "shepherd", "music")) {
            val chapters = catalog.chapters(source, 1, 1)
            assertEquals(source, 1_189, chapters.size)
            assertEquals(1, chapters.first().bookId)
            assertEquals(1, chapters.first().chapter)
            assertEquals(66, chapters.last().bookId)
            assertEquals(22, chapters.last().chapter)
            assertTrue(chapters.all { it.url.contains("/c943bff3cd0e0b95d127915dc535cc0b7c914c8a/") })
            assertTimingsMatchRecording(source, chapters)
            assertFalse(chapters.first().url.contains("第"))
        }
        assertEquals("rock", catalog.sourceKey("auto"))
        assertEquals("rock", catalog.sourceKey("device"))
    }

    @Test
    fun cuvQueueContinuesDirectlyFromJonahToMicah() {
        val chapters = CuvAudioCatalog(app).chapters("rock", 32, 4)
        assertEquals(32 to 4, chapters.first().bookId to chapters.first().chapter)
        assertEquals(33 to 1, chapters[1].bookId to chapters[1].chapter)
    }

    @Test
    fun kjvHasAllChaptersWithOrderedVerseTimings() {
        val chapters = KjvAudioCatalog(app).chapters(1, 1)
        assertEquals(1_189, chapters.size)
        assertTrue(chapters.first().url.endsWith("/kjv3b/b0_c1.m4a"))
        assertEquals(66 to 22, chapters.last().bookId to chapters.last().chapter)
        assertTrue(chapters.all { it.url.contains("/455fdc26319ef3d6f4e2c83af22b95ed24d11440/") })
        assertTrue(chapters.all { it.verseStartMs.isNotEmpty() })
        assertTrue(chapters.all { chapter -> chapter.verseStartMs.all { it != null && it >= 0 } })
        assertTrue(chapters.all { chapter -> chapter.verseStartMs.filterNotNull().zipWithNext().all { (a, b) -> a <= b } })
    }

    @Test
    fun kjvQueueContinuesDirectlyFromJonahToMicah() {
        val chapters = KjvAudioCatalog(app).chapters(32, 4)
        assertEquals(32 to 4, chapters.first().bookId to chapters.first().chapter)
        assertEquals(33 to 1, chapters[1].bookId to chapters[1].chapter)
        assertTrue(chapters.first().url.endsWith("/kjv3b/b31_c4.m4a"))
        assertTrue(chapters[1].url.endsWith("/kjv3b/b32_c1.m4a"))
    }

    @Test
    fun kjvSoftMusicHasAllChaptersAndItsOwnVerseTimings() {
        val chapters = KjvAudioCatalog(app).chapters("kjv_music", 1, 1)
        assertEquals(1_189, chapters.size)
        assertTrue(chapters.first().url.endsWith("/audio/b01c001.mp3"))
        assertEquals(66 to 22, chapters.last().bookId to chapters.last().chapter)
        assertTrue(chapters.last().url.endsWith("/audio/b66c022.mp3"))
        assertTimingsMatchRecording("kjv_music", chapters)
        assertTrue(chapters.all { it.url.contains("/350546ea9868bbdeed34ea34ede0d8c965aa578e/") })
        assertTrue(chapters.all { "/pending/" !in it.url })
        val queue = KjvAudioCatalog(app).chapters("kjv_music", 32, 4)
        assertEquals(33 to 1, queue[1].bookId to queue[1].chapter)
    }

    @Test
    fun webHasAllChaptersAndUsesTheVerifiedReleaseAssets() {
        val chapters = WebAudioCatalog(app).chapters(1, 1)
        assertEquals(1_189, chapters.size)
        assertEquals(1 to 1, chapters.first().bookId to chapters.first().chapter)
        assertEquals(66 to 22, chapters.last().bookId to chapters.last().chapter)
        assertEquals(
            "https://github.com/leiyinghanguang/bibletext-audio/releases/download/web-williams-ot-v1/WEB_01_001.mp3",
            chapters.first().url,
        )
        assertEquals(
            "https://github.com/leiyinghanguang/bibletext-audio/releases/download/web-williams-nt-v1/WEB_66_022.mp3",
            chapters.last().url,
        )
        assertEquals(929, chapters.count { it.url.contains("/web-williams-ot-v1/") })
        assertEquals(260, chapters.count { it.url.contains("/web-williams-nt-v1/") })
        assertTimingsMatchRecording("web", chapters)
    }

    @Test
    fun webTimingsHandleNarratedIntrosAndMissingVerseNumbers() {
        val chapters = WebAudioCatalog(app).chapters(1, 1)
        assertEquals(1_189, chapters.count { it.verseStartMs.isNotEmpty() })
        val genesis = chapters.first().verseStartMs
        assertNull(spokenVerseAt(genesis, 4_799))
        assertEquals(1, spokenVerseAt(genesis, 4_800))

        val mark = chapters.first { it.bookId == 41 && it.chapter == 9 }.verseStartMs
        assertNull(spokenVerseAt(mark, 1_899))
        assertEquals(2, spokenVerseAt(mark, 1_900))
        val acts = chapters.first { it.bookId == 44 && it.chapter == 8 }.verseStartMs
        assertEquals(36, spokenVerseAt(acts, 226_699))
        assertEquals(38, spokenVerseAt(acts, 226_700))
    }

    @Test
    fun webQueueContinuesDirectlyFromJonahToMicah() {
        val chapters = WebAudioCatalog(app).chapters(32, 4)
        assertEquals(32 to 4, chapters.first().bookId to chapters.first().chapter)
        assertEquals(33 to 1, chapters[1].bookId to chapters[1].chapter)
        assertTrue(chapters.first().url.endsWith("/WEB_32_004.mp3"))
        assertTrue(chapters[1].url.endsWith("/WEB_33_001.mp3"))
    }
}
