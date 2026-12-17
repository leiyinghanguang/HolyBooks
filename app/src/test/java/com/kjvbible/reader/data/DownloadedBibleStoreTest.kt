package com.kjvbible.reader.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class DownloadedBibleStoreTest {
    private lateinit var app: Application

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        app.deleteDatabase("downloaded_bibles.db")
    }

    @After
    fun tearDown() {
        app.deleteDatabase("downloaded_bibles.db")
    }

    @Test
    fun importedEditionSupportsBooksChaptersSearchAndRepositoryReads() = runBlocking<Unit> {
        val json = """
            [
              {"abbrev":"gn","name":"Genèse","chapters":[["Au commencement Dieu créa.","Et la terre était déserte."]]},
              {"abbrev":"mt","name":"Matthieu","chapters":[["Livre de la généalogie de Jésus."]]}
            ]
        """.trimIndent()
        val file = File.createTempFile("holybooks-import", ".json", app.cacheDir).apply { writeText(json) }
        val remote = RemoteBibleVersion(
            code = "fr_test",
            name = "French Test Bible",
            language = "French",
            languageTag = "fr",
            scope = "bible",
            notes = "",
            url = "https://example.invalid/fr_test.json",
        )
        val store = DownloadedBibleStore(app)
        val edition = store.importVersion(remote, "test-commit", file)
        assertEquals(1_000, edition.id)
        assertEquals(2, store.books(edition.primaryVersionId).size)
        assertEquals("Genèse", store.books(edition.primaryVersionId).first().name)
        assertEquals(2, store.chapter(edition.primaryVersionId, 1, 1).size)
        assertEquals("Matthieu", store.books(edition.primaryVersionId)[1].name)
        assertEquals(1, store.searchCount(edition.primaryVersionId, "\"commencement\"*", null, null))
        assertEquals(1, store.searchHits(edition.primaryVersionId, "\"commencement\"*", 0, 50, null, null).size)
        assertEquals(edition.id, store.importVersion(remote, "test-commit", file).id)

        val repository = BibleRepository(app)
        val editions = repository.editions()
        assertTrue(editions.any { it.code == "fr_test" })
        assertEquals(2, repository.booksForEdition(edition).size)
        assertEquals(2, repository.chapter(edition.primaryVersionId, 1, 1).size)
        assertEquals(3, repository.versionVerses(edition.primaryVersionId).size)
        assertEquals(1, repository.searchPage(edition.primaryVersionId, "commencement").hits.size)
        assertEquals(1, repository.searchPage(edition.primaryVersionId, "commencement").total)
        repository.setBookmarked(edition, 1, 1, 1, "Au commencement Dieu créa.", null, true)
        val saved = repository.bookmarks().single { it.editionCode == "fr_test" }
        assertEquals("Au commencement Dieu créa.", saved.currentText)
        repository.close()
        store.close()
        file.delete()
    }

    @Test
    fun remoteCatalogHasAll141PinnedVersionsAndSearchMetadata() {
        val catalog = RemoteBibleCatalog(app)
        assertEquals(141, catalog.versions.size)
        assertEquals("4df01c77a3d91e261db756e9230a77ad0f0bb582", catalog.commit)
        assertTrue(catalog.versions.all { it.url.contains("/4df01c77a3d91e261db756e9230a77ad0f0bb582/") })
        assertEquals("partial", catalog.versions.first { it.code == "ru_synod" }.scope)
        assertTrue(catalog.versions.any { it.code == "fr_apee" && it.language == "French" })
        assertTrue(catalog.matches(catalog.versions.first { it.code == "fr_apee" }, "french"))
    }
}
