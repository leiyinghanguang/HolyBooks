package com.kjvbible.reader.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class OnlineAudioCatalogTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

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
            assertTrue(chapters.all { it.verseStartMs.isEmpty() })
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
        assertTrue(chapters.all { chapter -> chapter.verseStartMs.all { it >= 0 } })
        assertTrue(chapters.all { chapter -> chapter.verseStartMs.zipWithNext().all { (a, b) -> a <= b } })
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
    fun kjvSoftMusicHasAllChaptersWithoutInventedVerseTimings() {
        val chapters = KjvAudioCatalog(app).chapters("kjv_music", 1, 1)
        assertEquals(1_189, chapters.size)
        assertTrue(chapters.first().url.endsWith("/audio/b01c001.mp3"))
        assertEquals(66 to 22, chapters.last().bookId to chapters.last().chapter)
        assertTrue(chapters.last().url.endsWith("/audio/b66c022.mp3"))
        assertTrue(chapters.all { it.verseStartMs.isEmpty() })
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
        assertTrue(chapters.all { it.verseStartMs.isEmpty() })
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
