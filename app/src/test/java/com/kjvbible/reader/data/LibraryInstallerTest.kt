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
            assertEquals(7, prefs.getInt("content_version", 0))
            // Exact counts from the previous full version 7 library.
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
    fun existingVersionSevenIsReusedWithNotesAndPositionIntact() = runBlocking {
        // This is the same indexed gzip library installed by 0.8.1.
        GZIPInputStream(File("src/main/assets/library.db.bin").inputStream().buffered()).use { input ->
            library.outputStream().use { output -> input.copyTo(output) }
        }
        prefs.edit().putInt("content_version", 7).commit()
        val repo = BibleRepository(app) { error("Unexpected unpack on upgrade") }
        try {
            val edition = repo.editions().first { it.code == "kjv" }
            repo.saveLastRead(edition.code, 1, 1, 1)
            val verse = repo.chapter(edition.primaryVersionId, 1, 1).first()
            repo.setBookmarked(edition, 1, 1, 1, verse.text, null, true)
            repo.saveNote(edition, 1, 1, 1, verse.text, null, "Genesis")
        } finally {
            repo.close()
        }
        val next = BibleRepository(app) { error("Unexpected unpack after restart") }
        try {
            val edition = next.editions().first { it.code == "kjv" }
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
            assertEquals(7, db.version)
            assertTrue(db.isReadOnly)
        }
        assertEquals(7, prefs.getInt("content_version", 0))
    }
}
