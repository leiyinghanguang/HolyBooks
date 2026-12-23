package com.kjvbible.reader.data

import android.app.Application
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import java.io.IOException
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class LibraryInstallerTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()
    private val prefs = app.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE)
    private val library = app.getDatabasePath("library.db")
    private val staging = app.getDatabasePath("library.db.tmp")

    @Before
    fun reset() {
        app.deleteDatabase("library.db")
        app.deleteDatabase("user.db")
        prefs.edit().clear().commit()
        library.parentFile!!.mkdirs()
    }

    @Test
    fun firstInstallReportsRealProgressAndRestoresMultilingualSearch() = runBlocking {
        val steps = mutableListOf<LibrarySetup>()
        val repo = BibleRepository(app) { steps.add(it) }
        try {
            val editions = repo.editions().associateBy { it.code }
            assertEquals(8, editions.size)
            assertEquals((0..100).map { LibrarySetup.Unpacking(it) } + LibrarySetup.Indexing, steps)
            assertFalse(staging.exists())
            assertEquals(13, prefs.getInt("content_version", 0))
            // Exact counts from the previous full version 9 library.
            for ((code, word, expected) in listOf(
                Triple("kjv", "love", 281),
                Triple("cuv", "神", 3994),
                Triple("cuv", "起初", 38),
                Triple("quran_ar", "الله", 1566),
            )) {
                assertEquals(code, expected, repo.searchCount(editions.getValue(code).primaryVersionId, word))
            }
        } finally {
            repo.close()
        }
        LibraryInstaller.open(app, prefs) { error("Unexpected second installation") }.close()
    }

    @Test
    fun upgradeFromNineInstallsRevisedTextAndPreservesNotesAndPosition() = runBlocking {
        // Seed the previous version flag and a stale 3:3 to exercise the upgrade path.
        GZIPInputStream(File("src/main/assets/library.db.bin").inputStream().buffered()).use { input ->
            library.outputStream().use { output -> input.copyTo(output) }
        }
        android.database.sqlite.SQLiteDatabase.openDatabase(library.path, null, 0).use { db ->
            db.version = 9
            db.execSQL("UPDATE verses SET text='他以真理把经典降示给你，证实它之前的；并降示了讨拉特和引支勒' WHERE version_id=9 AND book_id=1003 AND verse=3")
        }
        prefs.edit().putInt("content_version", 13).commit()
        val repo = BibleRepository(app) { error("Unexpected unpack before upgrade") }
        try {
            val edition = repo.editions().first { it.code == "kjv" }
            repo.saveLastRead(edition.code, 1, 1, 1)
            val verse = repo.chapter(edition.primaryVersionId, 1, 1).first()
            repo.setBookmarked(edition, 1, 1, 1, verse.text, null, true)
            repo.saveNote(edition, 1, 1, 1, verse.text, null, "Genesis")
        } finally {
            repo.close()
        }
        prefs.edit().putInt("content_version", 9).commit()
        val steps = mutableListOf<LibrarySetup>()
        val next = BibleRepository(app) { steps.add(it) }
        try {
            val edition = next.editions().first { it.code == "kjv" }
            assertTrue(steps.contains(LibrarySetup.Indexing))
            val zh = next.editions().first { it.code == "quran_deepseek_zh" }
            val revised = next.chapter(zh.primaryVersionId, 1003, 1).first { it.verse == 3 }
            assertEquals("他以真理把经典降示给你，证实它之前的；并降示了《律法书》和《福音》", revised.text)
            assertTrue(next.searchCount(zh.primaryVersionId, "律法书") > 0)
            assertEquals(0, next.searchCount(zh.primaryVersionId, "讨拉特"))
            val verse = next.chapter(zh.primaryVersionId, 1019, 1).first { it.verse == 74 }
            assertEquals("在他们之前，我们曾毁灭过多少世代！他们的家当和外表都更好。", verse.text)
            assertTrue(next.searchCount(zh.primaryVersionId, "家当") > 0)
            assertEquals(LastRead(1, 1, 1), next.lastRead(edition))
            val saved = next.bookmarks().single()
            assertTrue(saved.bookmarked)
            assertEquals("Genesis", saved.note)
            assertTrue(next.searchCount(edition.primaryVersionId, "love") > 0)
        } finally {
            next.close()
        }
    }

    @Test
    fun upgradeFromTenCorrectsEnglishSearchAndKeepsTheSavedVerse() = runBlocking {
        GZIPInputStream(File("src/main/assets/library.db.bin").inputStream().buffered()).use { input ->
            library.outputStream().use { output -> input.copyTo(output) }
        }
        val old = File("../texts/history/quran-ds-v4-pro-en-r1-20-77.txt").readText().trimEnd()
        android.database.sqlite.SQLiteDatabase.openDatabase(library.path, null, 0).use { db ->
            db.version = 10
            db.execSQL("UPDATE editions SET content_revision='r1' WHERE code='quran_ds_en'")
            db.execSQL("UPDATE verses SET text=? WHERE version_id=8 AND book_id=1020 AND verse=77", arrayOf(old))
        }
        // Keep the old file open while seeding a real bookmark, then trigger the upgrade.
        prefs.edit().putInt("content_version", 13).commit()
        val previous = BibleRepository(app) { error("Unexpected install before upgrade") }
        try {
            val en = previous.editions().first { it.code == "quran_ds_en" }
            previous.saveLastRead(en.code, 1020, 1, 77)
            previous.setBookmarked(en, 1020, 1, 77, old, null, true)
            previous.saveNote(en, 1020, 1, 77, old, null, "Crossing the sea")
        } finally {
            previous.close()
        }
        prefs.edit().putInt("content_version", 10).commit()
        val next = BibleRepository(app)
        try {
            val en = next.editions().first { it.code == "quran_ds_en" }
            assertEquals("r2", en.contentRevision)
            assertEquals(LastRead(1020, 1, 77), next.lastRead(en))
            val version = en.primaryVersionId
            val saved = next.bookmarks().single()
            assertEquals("r1", saved.contentRevision)
            assertTrue(saved.bookmarked)
            assertEquals("Crossing the sea", saved.note)
            assertEquals(old, saved.text)
            assertEquals(old.replace("fear overtaking", "fear being overtaken"), saved.currentText)
            assertEquals(1, next.searchCount(version, "overtaken", 1020))
            assertEquals(0, next.searchCount(version, "overtaking", 1020))
            val second = next.chapter(version, 1002, 1)
            assertTrue(second.first { it.verse == 61 }.text.contains("give up what is better for what is inferior"))
            assertTrue(second.first { it.verse == 108 }.text.contains("chooses disbelief in place of faith"))
            val verse = next.chapter(version, 1038, 1).first { it.verse == 14 }
            assertEquals("Every one of them denied the messengers, so My punishment came due", verse.text)
        } finally {
            next.close()
        }
    }

    @Test
    fun upgradeFromElevenUpdatesChineseSearchAndKeepsTheSavedVerse() = runBlocking {
        GZIPInputStream(File("src/main/assets/library.db.bin").inputStream().buffered()).use { input ->
            library.outputStream().use { output -> input.copyTo(output) }
        }
        val archive = File("../texts/history/quran-deepseek-flash-2-zh-r5.txt").readLines()
        val old = archive.single { it.startsWith("4\t172\t") }.substringAfterLast('\t')
        val oldFive = archive.single { it.startsWith("5\t117\t") }.substringAfterLast('\t')
        android.database.sqlite.SQLiteDatabase.openDatabase(library.path, null, 0).use { db ->
            db.version = 11
            db.execSQL("UPDATE editions SET content_revision='r5' WHERE code='quran_deepseek_zh'")
            db.execSQL("UPDATE verses SET text=? WHERE version_id=9 AND book_id=1004 AND verse=172", arrayOf(old))
            db.execSQL("UPDATE verses SET text=? WHERE version_id=9 AND book_id=1005 AND verse=117", arrayOf(oldFive))
        }
        prefs.edit().putInt("content_version", 13).commit()
        val previous = BibleRepository(app) { error("Unexpected install before upgrade") }
        try {
            val zh = previous.editions().first { it.code == "quran_deepseek_zh" }
            previous.saveLastRead(zh.code, 1004, 1, 172)
            previous.setBookmarked(zh, 1004, 1, 172, old, null, true)
            previous.saveNote(zh, 1004, 1, 172, old, null, "弥赛亚")
        } finally {
            previous.close()
        }
        prefs.edit().putInt("content_version", 11).commit()
        val next = BibleRepository(app)
        try {
            val zh = next.editions().first { it.code == "quran_deepseek_zh" }
            assertEquals("r7", zh.contentRevision)
            assertEquals(LastRead(1004, 1, 172), next.lastRead(zh))
            val version = zh.primaryVersionId
            val revised = next.chapter(version, 1004, 1).first { it.verse == 172 }.text
            assertTrue(revised.startsWith("弥赛亚绝不会不屑于做上帝的仆人，亲近的众天使也不会。"))
            val saved = next.bookmarks().single()
            assertEquals("r5", saved.contentRevision)
            assertTrue(saved.bookmarked)
            assertEquals("弥赛亚", saved.note)
            assertEquals(old, saved.text)
            assertEquals(revised, saved.currentText)
            val five = next.chapter(version, 1005, 1).first { it.verse == 117 }.text
            assertEquals(oldFive.replace("当你使我死亡时", "当你取走我时"), five)
            assertEquals(1, next.searchCount(version, "绝不会不屑于", 1004))
            assertEquals(0, next.searchCount(version, "绝不屑于", 1004))
            assertEquals(1, next.searchCount(version, "当你取走我时", 1005))
            assertEquals(0, next.searchCount(version, "当你使我死亡时", 1005))
        } finally {
            next.close()
        }
    }

    @Test
    fun upgradeFromTwelvePreservesR6ExcerptAndUsesRevisedChineseIndex() = runBlocking {
        GZIPInputStream(File("src/main/assets/library.db.bin").inputStream().buffered()).use { input ->
            library.outputStream().use { output -> input.copyTo(output) }
        }
        val old = File("../texts/history/quran-deepseek-flash-2-zh-r6.txt").readLines()
            .single { it.startsWith("9\t30\t") }.substringAfterLast('\t')
        android.database.sqlite.SQLiteDatabase.openDatabase(library.path, null, 0).use { db ->
            db.version = 12
            db.execSQL("UPDATE editions SET content_revision='r6' WHERE code='quran_deepseek_zh'")
            db.execSQL("UPDATE verses SET text=? WHERE version_id=9 AND book_id=1009 AND verse=30", arrayOf(old))
        }
        prefs.edit().putInt("content_version", 13).commit()
        val previous = BibleRepository(app) { error("Unexpected install before upgrade") }
        try {
            val zh = previous.editions().first { it.code == "quran_deepseek_zh" }
            previous.saveLastRead(zh.code, 1009, 1, 30)
            previous.setBookmarked(zh, 1009, 1, 30, old, null, true)
            previous.saveNote(zh, 1009, 1, 30, old, null, "旧译文")
        } finally {
            previous.close()
        }
        prefs.edit().putInt("content_version", 12).commit()
        val next = BibleRepository(app)
        try {
            val zh = next.editions().first { it.code == "quran_deepseek_zh" }
            assertEquals("r7", zh.contentRevision)
            assertEquals(LastRead(1009, 1, 30), next.lastRead(zh))
            val saved = next.bookmarks().single()
            assertTrue(saved.bookmarked)
            assertEquals("旧译文", saved.note)
            assertEquals("r6", saved.contentRevision)
            assertEquals(old, saved.text)
            assertEquals(old.replace("欧宰尔", "以斯拉"), saved.currentText)
            val version = zh.primaryVersionId
            assertEquals(1, next.searchCount(version, "以斯拉", 1009))
            assertEquals(0, next.searchCount(version, "欧宰尔", 1009))
            assertTrue(next.searchCount(version, "另立别神", 1002) > 0)
            assertEquals(0, next.searchCount(version, "设伙伴者"))
        } finally {
            next.close()
        }
    }

    @Test
    fun interruptedInstallKeepsPreviousFileAndNextAttemptCanRecover() {
        library.writeText("prior content")
        prefs.edit().putInt("content_version", 6).commit()
        staging.writeText("interrupted write")
        val failure = runCatching {
            LibraryInstaller.open(app, prefs) {
                if (it == LibrarySetup.Indexing) throw IOException("interrupted")
            }.close()
        }.exceptionOrNull()
        assertEquals("interrupted", failure?.message)
        assertFalse(staging.exists())
        assertEquals(6, prefs.getInt("content_version", 0))
        assertEquals("prior content", library.readText())
        LibraryInstaller.open(app, prefs) {}.use { db ->
            assertEquals(13, db.version)
            assertTrue(db.isReadOnly)
        }
        assertEquals(13, prefs.getInt("content_version", 0))
    }
}
