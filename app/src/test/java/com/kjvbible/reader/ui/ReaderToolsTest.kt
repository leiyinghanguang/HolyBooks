package com.kjvbible.reader.ui

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kjvbible.reader.R
import com.kjvbible.reader.data.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "en")
class ReaderToolsTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var repo: BibleRepository
    private lateinit var tools: ReaderTools
    private lateinit var editions: List<Edition>
    private val primary
        get() = editions.single { it.code == "kjv" }

    private val companion
        get() = editions.single { it.code == "cuv" }

    @Before
    fun setup() {
        app.getSharedPreferences("reading_tools", 0).edit().clear().commit()
        app.deleteDatabase("user.db")
        repo = BibleRepository(app)
        tools = ReaderTools(app)
        editions = runBlocking { repo.editions() }
    }

    @After fun tearDown() = repo.close()

    @Test
    fun singleEditionIsDefaultAndDisablePersistsWithoutTouchingListening() {
        val saved = Listening(Passage(43, 3, 16), "kjv", 25043, "test", primary.contentRevision)
        assertNull(tools.companion(primary, editions))
        tools.save(primary, saved)
        tools.compare(primary, companion)
        assertEquals(companion, ReaderTools(app).companion(primary, editions))
        assertNull(tools.companion(companion, editions))
        assertEquals(0, tools.order(primary))
        tools.sequence(primary, order = 2)
        tools.compare(primary, null)
        val next = ReaderTools(app)
        assertNull(next.companion(primary, editions))
        assertEquals(0, next.order(primary))
        assertEquals(saved, next.listening(primary))
        assertNull(next.listening(companion))
        assertNull(next.listening(primary.copy(contentRevision = "changed")))
        tools.compare(primary, editions.first { it.isQuran })
        assertNull(tools.companion(primary, editions))
    }

    @Test
    fun searchAcceptsChineseEnglishAndArabicDigits() = runBlocking {
        val books = repo.booksForEdition(primary)
        for (s in listOf("John 3:16", "约翰福音 3:16", "約翰福音第３章１６節", "Jn. 3：16", "约3:16")) {
            assertEquals(s, Passage(43, 3, 16), parsePassage(s, books))
        }
        assertNull(parsePassage("John 22:1", books))
        assertNull(parsePassage("John 3:0", books))
        assertNull(parsePassage("peace", books))
        val surahs = repo.booksForEdition(editions.first { it.isQuran })
        assertEquals(Passage(1002, 1, 255), parsePassage("٢:٢٥٥", surahs))
        assertNull(parsePassage("115:1", surahs))
    }

    @Test
    fun yearlyPlanCoversEveryChapterOnce() = runBlocking {
        val books = repo.booksForEdition(primary)
        val plan = Plan(101L, 365)
        val all = plan.list(books)
        assertEquals(1189, all.size)
        val days = (101L..465L).map { plan.targets(all, it) }
        assertEquals(all, days.flatten())
        assertTrue(days.all { it.size in 3..4 })
        assertEquals(days.last(), plan.targets(all, 500L))
        assertEquals(21, Plan(100L, 7, 43).list(books).size)
        tools.plan(primary.code, plan)
        tools.check(primary.code, all.first())
        assertTrue(all.first().id in ReaderTools(app).read(primary.code))
        tools.plan(primary.code, null)
        assertTrue(tools.read(primary.code).isEmpty())
    }

    @Test
    fun alternatingSkipsMissingOrMismatchedVerses() {
        val a = Verse(43, 3, 16, "English", false)
        val b = a.copy(text = "中文")
        fun steps(order: Int, count: Int, alt: Verse?) =
            practiceSteps(primary, a, companion, alt, order, count).map { it.first.code }
        assertEquals(listOf("kjv"), steps(0, 1, b))
        assertEquals(listOf("kjv", "cuv", "kjv", "cuv"), steps(1, 2, b))
        assertEquals(listOf("cuv", "kjv"), steps(2, 1, b))
        for (bad in listOf(null, b.copy(text = ""), b.copy(verse = 17), b.copy(chapter = 4))) {
            assertEquals(listOf("kjv"), steps(2, 1, bad))
        }
    }

    @Test
    fun verseClipRespectsOriginalRecordingBoundaries() {
        val audio = OnlineChapter(2, 1, "test", listOf(100, 1200, 2300), endMs = 3900)
        assertEquals(1200, audio.clip(1)?.endMs)
        assertEquals(3900, audio.clip(3)?.endMs)
        assertNull(audio.clip(4))
        assertNull(audio.copy(deviceVerses = 1..3).clip(2))
        assertNull(audio.copy(endMs = 1100).clip(2))
    }

    @Test
    fun backupMergeKeepsLocalNotesAndColorsAndIsIdempotent() = runBlocking {
        val v = repo.chapter(primary.primaryVersionId, 43, 3).single { it.verse == 16 }
        val verses = listOf(v, v.copy(verse = 17))
        repo.saveNote(primary, 43, 3, 16, v.text, null, "First")
        repo.setBookmarked(primary, 43, 3, 16, v.text, null, true)
        tools.highlight(primary, verses, 3)
        val data = repo.exportStudy(tools.preferences)
        repo.deleteBookmark(repo.bookmarks().single().id)
        repo.deleteNote(repo.bookmarks().single().id)
        assertTrue(repo.bookmarks().isEmpty())
        tools.highlight(primary, verses, 0)
        repo.importStudy(data, tools.preferences)
        assertTrue(repo.bookmarks().single().bookmarked)
        assertEquals(3, tools.color("kjv", verses.last()))
        tools.highlight(primary, listOf(v), 2)
        repo.saveNote(primary, 43, 3, 16, v.text, null, "Local")
        repeat(2) { repo.importStudy(data, tools.preferences) }
        val note = repo.bookmarks().single().note.orEmpty()
        assertEquals(1, Regex("First").findAll(note).count())
        assertTrue(note.contains("Local"))
        assertEquals(2, tools.color("kjv", v))
    }

    @Test
    fun invalidBackupRollsBackAllChanges() = runBlocking {
        repo.saveNote(primary, 1, 1, 1, "Text", null, "Keep")
        val data = JSONObject(repo.exportStudy(tools.preferences).decodeToString())
        repo.deleteNote(repo.bookmarks().single().id)
        data.getJSONArray("entries").put(JSONObject().put("book", -10))
        data.getJSONObject("marks").put("mark.kjv.1.1.1", 1)
        val result = runCatching {
            repo.importStudy(data.toString().encodeToByteArray(), tools.preferences)
        }
        assertTrue(result.isFailure)
        assertTrue(repo.bookmarks().isEmpty())
        assertFalse(tools.preferences.contains("mark.kjv.1.1.1"))
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun cardStylesHandleBundledArtAndRejectOverflow() = runBlocking {
        val art = storiesAt(1, 1).first().assetPath
        val verse = repo.chapter(companion.primaryVersionId, 43, 3).single { it.verse == 16 }.text
        val path = java.io.File("build/outputs/reading-previews").apply { mkdirs() }
        val styles =
            mapOf(
                "lamp" to R.string.lamp,
                "paper" to R.string.paper,
                "veil" to R.string.veil,
                "painting" to R.string.painting,
                "pattern" to R.string.pattern,
            )
        for ((name, id) in styles) {
            val (text, caption) =
                when (id) {
                    R.string.painting ->
                        repo.chapter(companion.primaryVersionId, 1, 1)[2].text to "创世记 1:3 · CUV"
                    R.string.pattern -> repo.chapter(6, 1001, 1).first().text to "الفاتحة 1:1"
                    else -> verse to "约翰福音 3:16 · CUV"
                }
            val picture = requireNotNull(verseBitmap(app, text, caption, id, art))
            assertEquals(1080, picture.width)
            assertTrue(picture.height in 1350..1920)
            java.io.File(path, name + ".png").outputStream().use {
                picture.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            picture.recycle()
        }
        assertNull(verseBitmap(app, "test".repeat(600), "ref", R.string.paper, null))
    }

    @Test
    fun stoppedAtChapterBoundaryAndRestoresAudioTimeFromLocalFile() {
        val url = "https://example.invalid/test.mp3"
        val file = "/local-audio/test.mp3"
        val audio = OnlineChapter(1, 1, url, listOf(0, 3000, 7000))
        org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
            org.robolectric.shadows.util.DataSource.toDataSource(file),
            org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(9000, 0),
        )
        val speaker = com.kjvbible.reader.tts.OnlineChapterSpeaker { fail("Unexpected fallback") }
        speaker.localFile = { file }
        var boundary = 0
        speaker.onBoundary = { _, c ->
            boundary = c
            c != 1
        }
        speaker.resumeAt(4500)
        speaker.play(listOf(audio, audio.copy(chapter = 2)), "kjv", 2)
        val looper = org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper())
        looper.idleFor(300, java.util.concurrent.TimeUnit.MILLISECONDS)
        assertEquals(2, speaker.state.value.verse)
        assertTrue(requireNotNull(speaker.offset()).second in 4500..4900)
        speaker.pause()
        assertTrue(speaker.state.value.paused)
        speaker.resume()
        looper.idleFor(6, java.util.concurrent.TimeUnit.SECONDS)
        assertEquals(2, boundary)
        assertFalse(speaker.state.value.playing)
        speaker.close()
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun newJerusalemIsTheIllustrationForTheClosingChapters() = runBlocking {
        val story = bibleStoriesForBook(66).last()
        assertEquals("New Jerusalem", story.title("en"))
        assertEquals("bible_stories/0236.webp", story.assetPath)
        assertEquals(listOf(21, 22), (1..22).filter { story in storiesAt(66, it) })
        for (chapter in 21..22) {
            assertEquals(listOf(story), storiesAt(66, chapter))
        }
        assertEquals("Final judgment", storiesAt(66, 20).single().title("en"))

        val text = repo.chapter(companion.primaryVersionId, 66, 21).single { it.verse == 10 }.text
        val card = requireNotNull(verseBitmap(app, text, "启示录 21:10 · CUV", R.string.painting, story.assetPath))
        java.io.File("build/outputs/reading-previews").apply { mkdirs() }
            .resolve("new-jerusalem-card.png").outputStream().use {
                card.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        assertEquals(1080, card.width)
    }

    @Test
    fun guideLinksOpenAvailablePassages() = runBlocking {
        for (type in listOf("history", "route", "tent", "family", "quran")) {
            val rows = guideEntries("zh-CN", type)
            assertTrue(rows.isNotEmpty())
            assertEquals(rows.map { it.ref }, guideEntries("en", type).map { it.ref })
            for ((_, p) in rows) {
                val edition = if (p.book > 1000) editions.first { it.isQuran } else companion
                assertTrue(
                    p.toString(),
                    repo.chapter(edition.primaryVersionId, p.book, p.chapter).any {
                        it.verse == p.verse && it.text.isNotBlank()
                    },
                )
            }
        }
    }
}
