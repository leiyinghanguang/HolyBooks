package com.kjvbible.reader.data

import android.app.Application
import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class RepositoryRegressionTest {
    private lateinit var app: Application
    private val repositories = mutableListOf<BibleRepository>()

    @Before
    fun clearUserDatabase() {
        app = ApplicationProvider.getApplicationContext()
        app.getSharedPreferences("reader_prefs", android.content.Context.MODE_PRIVATE).edit().clear().commit()
        app.deleteDatabase("user.db")
    }

    @After
    fun closeRepositories() {
        repositories.forEach { it.close() }
        repositories.clear()
    }

    private fun repository(): BibleRepository = BibleRepository(app).also { repositories += it }

    @Test
    fun migrationAndIndependentBookmarkNoteOperationsPreserveSnapshots() = runBlocking {
        val repo = repository()
        val editions = repo.editions()
        val quranZh = editions.first { it.code == "quran_deepseek_zh" }
        val quranAr = editions.first { it.code == "quran_ar" }
        val flash = repo.chapter(quranZh.primaryVersionId, 1002, 1)
        val flash30 = flash.first { it.verse == 30 }.text
        val legacy5 = "这些人是在他们主那里的正道上，这些人才是成功者"
        createOldUserDatabase(
            listOf(
                OldRow(7, 1002, 1, 30, flash30, "当前译本笔记"),
                OldRow(7, 1002, 1, 5, legacy5, "旧译本笔记"),
                OldRow(7, 1002, 1, 32, "完全无法识别的历史正文", null),
                OldRow(6, 1001, 1, 7, "仅书签", null),
            ),
        )

        val migrated = repo.bookmarks()
        assertEquals(4, migrated.size)
        val current = migrated.first { it.verse == 30 && it.chapter == 1 && it.bookId == 1002 }
        assertEquals("quran_deepseek_zh", current.editionCode)
        assertEquals(quranZh.contentRevision, current.contentRevision)
        assertEquals("当前译本笔记", current.note)
        assertTrue(current.bookmarked)
        assertNotNull(current.contentFingerprint)

        val legacy = migrated.first { it.verse == 5 }
        assertEquals("quran_ds_zh", legacy.editionCode)
        assertEquals("r1", legacy.contentRevision)
        assertNull(legacy.editionId)
        val unknown = migrated.first { it.verse == 32 }
        assertNull(unknown.editionCode)
        assertNull(unknown.editionId)

        repo.deleteBookmark(current.id)
        val noteOnly = repo.bookmarks().first { it.id == current.id }
        assertFalse(noteOnly.bookmarked)
        assertEquals("当前译本笔记", noteOnly.note)
        assertEquals(flash30, noteOnly.text)

        repo.setBookmarked(quranZh, 1002, 1, 30, flash30, null, true)
        val restored = repo.bookmarks().first { it.id == current.id }
        assertTrue(restored.bookmarked)
        assertEquals("当前译本笔记", restored.note)

        repo.deleteNote(current.id)
        val bookmarkOnly = repo.bookmarks().first { it.id == current.id }
        assertTrue(bookmarkOnly.bookmarked)
        assertNull(bookmarkOnly.note)

        val freshVerse = flash.first { it.verse == 40 }
        repo.saveNote(quranZh, 1002, 1, freshVerse.verse, freshVerse.text, null, "只写笔记")
        val written = repo.bookmarks().first { it.verse == freshVerse.verse && it.editionCode == quranZh.code }
        assertFalse(written.bookmarked)
        assertEquals("只写笔记", written.note)
        repo.deleteNote(written.id)
        assertTrue(repo.bookmarks().none { it.id == written.id })

        val arabic = repo.chapter(quranAr.primaryVersionId, 1002, 1).first { it.verse == 30 }
        repo.saveNote(quranZh, 1002, 1, 30, flash30, null, "当前译本笔记")
        repo.saveNote(quranAr, 1002, 1, 30, arabic.text, null, "原文旁注")
        val separate = repo.bookmarks().filter { it.bookId == 1002 && it.chapter == 1 && it.verse == 30 }
        assertEquals(setOf(quranZh.code, quranAr.code), separate.mapNotNull { it.editionCode }.toSet())
        assertEquals(setOf("原文旁注", "当前译本笔记"), separate.mapNotNull { it.note }.toSet())

        // Opening a fresh helper does not run the migration again or duplicate rows.
        val reopened = repository().bookmarks()
        assertEquals(repo.bookmarks().map { it.id }, reopened.map { it.id })
    }

    @Test
    fun legacyEnglishBookmarkRetainsTheOriginalWordingAndRevision() = runBlocking {
        val repo = repository()
        repo.editions()
        val original = "Indeed all but denied the messengers, so My punishment came due"
        createOldUserDatabase(listOf(OldRow(8, 1038, 1, 14, original, "Before revision")))
        val saved = repo.bookmarks().single()
        assertEquals("quran_ds_en", saved.editionCode)
        assertEquals("r1", saved.contentRevision)
        assertEquals(original, saved.text)
        assertEquals("Every one of them denied the messengers, so My punishment came due", saved.currentText)
        assertEquals("Before revision", saved.note)
    }

    @Test
    fun correctedVerseIsClassifiedAsEarlierRevisionOfSameEdition() = runBlocking {
        val repo = repository()
        val priorText = "当时你的主对众天使说：我要在大地上设置一位代治者。他们说：你要在其中设置作恶并流血的人吗？我们以赞美颂扬你，并尊崇你。他说：我知道你们不知道的。"
        createOldUserDatabase(listOf(OldRow(7, 1002, 1, 30, priorText, "修订前笔记")))
        val saved = repo.bookmarks().single()
        assertEquals("quran_deepseek_zh", saved.editionCode)
        assertEquals("r1", saved.contentRevision)
        assertEquals(priorText, saved.text)
        assertTrue(saved.currentText != saved.text)
        assertEquals("修订前笔记", saved.note)
    }

    @Test
    fun readingPositionsAreIndependentPerEditionAndLegacyChapterOnlyIsReadable() = runBlocking {
        val repo = repository()
        val editions = repo.editions()
        val chinese = editions.first { it.code == "quran_deepseek_zh" }
        val arabic = editions.first { it.code == "quran_ar" }
        val bible = editions.first { it.code == "cuv" }
        repo.saveLastRead(chinese.code, 1002, 1, 255)
        repo.saveLastRead(arabic.code, 1002, 1, 255)
        repo.saveLastRead(bible.code, 19, 119, 176)

        assertEquals(LastRead(1002, 1, 255), repo.lastRead(chinese))
        assertEquals(LastRead(1002, 1, 255), repo.lastRead(arabic))
        assertEquals(LastRead(19, 119, 176), repo.lastRead(bible))

        val kjv = editions.first { it.code == "kjv" }
        app.getSharedPreferences("reader_prefs", android.content.Context.MODE_PRIVATE).edit()
            .putInt("last_edition", kjv.id).putInt("last_book", 1).putInt("last_chapter", 1).commit()
        assertEquals(LastRead(1, 1, 1, legacyChapterOnly = true), repo.lastRead(kjv))
    }

    @Test
    fun bookPlaybackQueueContinuesAcrossEveryChapterInReadingOrder() = runBlocking {
        val repo = repository()
        val kjv = repo.editions().first { it.code == "kjv" }
        val genesis = repo.bookVerses(kjv.primaryVersionId, bookId = 1)
        assertTrue(genesis.first().chapter == 1 && genesis.first().verse == 1)
        assertTrue(genesis.last().chapter == 50)
        assertTrue(genesis.zipWithNext().all { (a, b) ->
            a.chapter < b.chapter || (a.chapter == b.chapter && a.verse < b.verse)
        })
        val fromChapter2Verse4 = genesis.dropWhile { it.chapter != 2 || it.verse != 4 }
        assertTrue(fromChapter2Verse4.first().chapter == 2)
        assertTrue(fromChapter2Verse4.any { it.chapter == 50 })
        assertTrue(fromChapter2Verse4.none { it.chapter == 1 })
    }

    @Test
    fun editionPlaybackQueueContinuesDirectlyFromJonahToMicah() = runBlocking {
        val repo = repository()
        val kjv = repo.editions().first { it.code == "kjv" }
        val verses = repo.versionVerses(kjv.primaryVersionId)
        val jonahLastIndex = verses.indexOfLast { it.bookId == 32 }
        assertTrue(jonahLastIndex > 0)
        assertEquals(4, verses[jonahLastIndex].chapter)
        val next = verses[jonahLastIndex + 1]
        assertEquals(33, next.bookId)
        assertEquals(1, next.chapter)
        assertEquals(1, next.verse)
    }

    @Test
    fun cursorPagesMatchTheWholeSearchWithoutSkippingOrRepeatingRows() = runBlocking {
        val repo = repository()
        val version = repo.editions().first { it.code == "kjv" }.primaryVersionId
        val expected = repo.searchCount(version, "love")
        check(expected > 166)
        val ids = mutableListOf<Long>()
        do {
            val batchSize = if (ids.isEmpty()) 16 else 150
            val page = repo.searchHits(version, "love", limit = batchSize, afterId = ids.lastOrNull())
            for (hit in page) {
                check(hit.rowId > (ids.lastOrNull() ?: 0L))
                ids.add(hit.rowId)
            }
            check(ids.size <= expected)
        } while (page.size == batchSize)
        check(ids.size == expected)
        check(repo.searchHits(version, "love", afterId = ids.last()).isEmpty())
    }

    @Test
    fun pagedSearchReturnsRealTotalAndStableNonOverlappingPages() = runBlocking {
        val repo = repository()
        val version = repo.editions().first { it.code == "quran_deepseek_zh" }.primaryVersionId
        val first = repo.searchPage(version, "上帝", offset = 0, limit = 50)
        assertTrue(first.total > 200)
        assertEquals(50, first.hits.size)
        assertEquals(first.total, repo.searchCount(version, "上帝"))

        val all = mutableListOf<SearchHit>()
        var offset = 0
        var total = first.total
        while (offset < total) {
            val hits = repo.searchHits(version, "上帝", offset = offset, limit = 50)
            all += hits
            offset += hits.size
            if (hits.isEmpty()) break
        }
        assertEquals(total, all.size)
        val keys = all.map { Triple(it.bookId, it.chapter, it.verse) }
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(keys.zipWithNext().all { (a, b) ->
            a.first < b.first || (a.first == b.first && (a.second < b.second ||
                (a.second == b.second && a.third < b.third)))
        })
        assertEquals(repo.searchPage(version, "上帝", offset = 200, limit = 1).hits.single(), all[200])
        assertEquals(all.last(), repo.searchPage(version, "上帝", offset = total - 1, limit = 1).hits.single())
        val cursorPage = repo.searchHits(
            version,
            "上帝",
            limit = 50,
            afterId = all[49].rowId,
        )
        assertEquals(all.subList(50, 100), cursorPage)
        assertTrue(cursorPage.all { it.rowId > all[49].rowId })
        assertEquals(0, repo.searchPage(version, "不存在的词组xyz", 0, 50).total)

        val expectedSurah = all.filter { it.bookId == 1002 && it.chapter == 1 }
        val scopedSurah = mutableListOf<SearchHit>()
        var scopedOffset = 0
        var scopedTotal = expectedSurah.size
        while (scopedOffset < scopedTotal) {
            val page = repo.searchPage(version, "上帝", scopedOffset, 50, bookId = 1002, chapter = 1)
            scopedTotal = page.total
            scopedSurah += page.hits
            scopedOffset += page.hits.size
        }
        assertEquals(expectedSurah, scopedSurah)
        assertTrue(scopedSurah.all { it.bookId == 1002 && it.chapter == 1 })

        val bibleVersion = repo.editions().first { it.code == "kjv" }.primaryVersionId
        val scopedChapter = repo.searchPage(bibleVersion, "God", 0, 50, bookId = 1, chapter = 1)
        assertTrue(scopedChapter.total in 1..50)
        assertEquals(scopedChapter.total, scopedChapter.hits.size)
        assertTrue(scopedChapter.hits.all { it.bookId == 1 && it.chapter == 1 })

    }

    private data class OldRow(
        val editionId: Int,
        val bookId: Int,
        val chapter: Int,
        val verse: Int,
        val text: String,
        val note: String?,
    )

    private fun createOldUserDatabase(rows: List<OldRow>) {
        val file = app.getDatabasePath("user.db")
        file.parentFile?.mkdirs()
        val db = SQLiteDatabase.openOrCreateDatabase(file, null)
        db.execSQL(
            """
            CREATE TABLE bookmarks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                edition_id INTEGER NOT NULL DEFAULT 1,
                book_id INTEGER NOT NULL,
                chapter INTEGER NOT NULL,
                verse INTEGER NOT NULL,
                text TEXT NOT NULL,
                secondary_text TEXT,
                note TEXT,
                created_at INTEGER NOT NULL,
                UNIQUE (edition_id, book_id, chapter, verse)
            )
            """.trimIndent(),
        )
        rows.forEachIndexed { index, row ->
            val values = ContentValues().apply {
                put("edition_id", row.editionId)
                put("book_id", row.bookId)
                put("chapter", row.chapter)
                put("verse", row.verse)
                put("text", row.text)
                put("note", row.note)
                put("created_at", 1_700_000_000_000L + index)
            }
            db.insertOrThrow("bookmarks", null, values)
        }
        db.version = 2
        db.close()
    }
}
