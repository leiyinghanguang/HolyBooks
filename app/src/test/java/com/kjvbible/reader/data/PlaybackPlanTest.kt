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
class PlaybackPlanTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val plan = PlaybackPlan(CuvAudioCatalog(app), KjvAudioCatalog(app), WebAudioCatalog(app), EnglishBibleAudio(app))

    @Test
    fun completeQueuesCoverAllTextVersesInOrderWithoutDuplicates() {
        val expected = mapOf(
            "rock" to 31_021, "shepherd" to 31_021, "music" to 31_021,
            "kjv" to 31_102, "kjv_music" to 31_102, "web" to 31_098,
            "asv" to 31_086, "ylt" to 31_102,
        )
        for ((source, count) in expected) {
            val items = plan.chapters(source, 1, 1)
            assertEquals(1189, items.distinctBy { it.bookId to it.chapter }.size)
            var total = 0
            var previous = 0
            for (item in items) {
                val verses = item.deviceVerses ?: item.verseStartMs.mapIndexedNotNull { i, ms ->
                    if (ms != null) i + 1 else null
                }
                for (verse in verses) {
                    val number = item.bookId * 1_000_000 + item.chapter * 1_000 + verse
                    assertTrue(source, number > previous)
                    previous = number
                    total++
                }
                item.endMs?.let { end -> assertTrue(item.verseStartMs.filterNotNull().all { it < end }) }
            }
            assertEquals(source, count, total)
        }
        assertTrue(plan.chapters("rock", 1, 24, 30).isEmpty())
        assertTrue(plan.chapters("web", 44, 8, 37).isEmpty())
        assertTrue(plan.chapters("web", 45, 16, 25).isEmpty())
        assertTrue(plan.chapters("kjv", 66, 22, 22).isEmpty())
    }

    @Test
    fun englishRecordingsIsolateChapterBytesAndKeepBlankVersePositions() {
        for (source in listOf("asv", "ylt")) {
            val all = plan.chapters(source, 1, 1)
            assertEquals(1189, all.map { it.url }.distinct().size)
            assertEquals(1189, all.map { it.byteRange!!.sha256 }.distinct().size)
            assertEquals(31102, all.sumOf { it.verseStartMs.size })
            for ((url, group) in all.groupBy { it.url.substringBefore('#') }) {
                assertTrue(url.startsWith("https://github.com/leiyinghanguang/bibletext-audio/releases/download/"))
                assertTrue(url.endsWith(".zip"))
                val expected = if (source == "asv") "asv-aiden" else "ylt-ryan"
                assertTrue(url.substringAfterLast('/').startsWith(expected))
                var end = 0L
                for (item in group) {
                    val slice = requireNotNull(item.byteRange)
                    assertTrue(slice.offset > end)
                    end = slice.offset + slice.size - 1
                    assertEquals(0, item.verseStartMs.first())
                    assertEquals(slice, item.clip(1)?.byteRange)
                }
            }
        }
        assertTrue(plan.chapters("asv", 44, 8, 37).isEmpty())
        val verses = plan.chapters("asv", 44, 8, 38).first().verseStartMs
        assertNull(verses[36])
        assertEquals(38, spokenVerseAt(verses, onlineSeekMs(verses, 38)))
        assertEquals(37, plan.chapters("ylt", 44, 8, 37).first().clip(37)?.firstVerse)
    }

    @Test
    fun aWholeContainerAndWrongRangesAreRejected() {
        val r = ChapterRange(500, 2000, "0".repeat(64))
        assertEquals("bytes=500-2499", r.header)
        assertTrue(r.accepts(206, "bytes 500-2499/2500", 2000))
        assertTrue(r.accepts(206, "bytes 500-2499/3000", -1))
        assertTrue(!r.accepts(200, null, 3000))
        assertTrue(!r.accepts(206, "bytes 0-1999/3000", 2000))
        assertTrue(!r.accepts(206, "bytes 500-2499/2499", 2000))
        assertTrue(!r.accepts(206, "bytes 500-2499/3000", 1999))
        assertTrue(!r.matches(ByteArray(32) { 1 }))
    }

    @Test
    fun completeAlternateTracksUseTheirOwnTimingsOnlyWhereNeeded() {
        for ((book, chapter, verse) in listOf(
            Triple(12, 12, 14), Triple(20, 23, 9), Triple(23, 49, 22), Triple(26, 27, 36), Triple(26, 28, 14),
        )) {
            val direct = plan.chapters("kjv_music", book, chapter, verse).first()
            assertEquals(plan.chapters("kjv", book, chapter).first().copy(sourceOverride = "kjv"), direct)
        }
        val ezekiel = plan.chapters("kjv_music", 26, 26)
        assertEquals(listOf(null, "kjv", "kjv", null), ezekiel.take(4).map { it.sourceOverride })
        for (source in listOf("rock", "shepherd")) {
            val exodus = plan.chapters(source, 2, 16, 36)
            assertEquals(plan.chapters("music", 2, 16).first().copy(sourceOverride = "music"), exodus.first())
            assertNull(exodus[1].sourceOverride)
        }
        assertEquals(
            plan.chapters("rock", 6, 7).first().copy(sourceOverride = "rock"),
            plan.chapters("shepherd", 6, 7, 1).first(),
        )
    }

    @Test
    fun firstVerseRecordedAtEndOfPreviousChapterIsSeekableAndNotRepeated() {
        fun check(source: String, book: Int, chapter: Int, ms: Int) {
            val (previous, first, rest) = plan.chapters(source, book, chapter - 1)
            assertEquals(ms, previous.endMs)
            assertEquals(previous.url, first.url)
            assertEquals(chapter, first.chapter)
            assertEquals(1, first.firstVerse)
            assertEquals(ms, onlineSeekMs(first.verseStartMs, first.firstVerse))
            assertEquals(first, plan.chapters(source, book, chapter).first())
            assertEquals(first, plan.chapters(source, book, chapter, 1).first())
            assertEquals(rest, plan.chapters(source, book, chapter, 2).first())
            assertTrue(rest.url != first.url)
            assertNull(rest.firstVerse)
            assertNull(rest.verseStartMs.first())
        }
        check("rock", 13, 22, 349_780)
        check("music", 13, 22, 341_200)
        check("shepherd", 13, 22, 386_320)
        check("web", 41, 9, 241_760)
        check("web", 43, 8, 320_900)
    }

    @Test
    fun webEndingVersesBorrowAnotherFileAndKeepTheirOwnVerseNumbers() {
        val (romans, ending, fifteen, sixteen) = plan.chapters("web", 45, 14)
        assertEquals(23, romans.verseStartMs.size)
        assertEquals(24, ending.firstVerse)
        assertEquals(ending, plan.chapters("web", 45, 14, 25).first())
        assertEquals(170_260, onlineSeekMs(ending.verseStartMs, 25))
        assertEquals(26, spokenVerseAt(ending.verseStartMs, 180_060))
        assertEquals(15, fifteen.chapter)
        assertEquals(sixteen.url, ending.url)
        assertEquals(160_100, sixteen.endMs)

        val (corinthians, continuation, second) = plan.chapters("web", 47, 1)
        assertEquals(20, corinthians.verseStartMs.size)
        assertEquals(continuation, plan.chapters("web", 47, 1, 24).first())
        assertEquals(21, continuation.firstVerse)
        assertEquals(24, spokenVerseAt(continuation.verseStartMs, 15_600))
        assertEquals(second.url, continuation.url)
        assertEquals(23_300, continuation.endMs)
        assertEquals(1, second.firstVerse)
        assertEquals(23_300, onlineSeekMs(second.verseStartMs, second.firstVerse))
        assertEquals(second, plan.chapters("web", 47, 2).first())
    }

    @Test
    fun webUsesOfflineSpeechOnlyForIncompleteOrOmittedVerses() {
        val (exodus, gap, next) = plan.chapters("web", 2, 18)
        assertEquals(242_500, exodus.endMs)
        assertEquals(26..27, gap.deviceVerses)
        assertEquals(gap, plan.chapters("web", 2, 18, 26).first())
        assertEquals(gap, plan.chapters("web", 2, 18, 27).first())
        assertEquals(exodus.url, gap.url)
        assertEquals(26, gap.firstVerse)
        assertEquals(listOf(242_500), gap.verseStartMs.filterNotNull())
        assertEquals(19, next.chapter)
        fun check(book: Int, chapter: Int, verse: Int, ms: Int) {
            val (leading, device, resumed) = plan.chapters("web", book, chapter)
            assertEquals(ms, leading.endMs)
            assertEquals(verse..verse, device.deviceVerses)
            assertTrue(device.verseStartMs.all { it == null })
            assertEquals(device, plan.chapters("web", book, chapter, verse).first())
            assertEquals(resumed, plan.chapters("web", book, chapter, verse + 1).first())
            assertEquals(verse + 1, resumed.firstVerse)
            assertEquals(ms, onlineSeekMs(resumed.verseStartMs, resumed.firstVerse))
            assertNull(spokenVerseAt(resumed.verseStartMs, ms - 1))
        }
        check(26, 22, 22, 186_800)
        check(44, 3, 9, 49_900)
    }
}
