package com.kjvbible.reader.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject

data class OnlineChapter(
    val bookId: Int,
    val chapter: Int,
    val url: String,
    val verseStartMs: List<Int?> = emptyList(),
    val sourceOverride: String? = null,
    val firstVerse: Int? = null,
    val endMs: Int? = null,
    val deviceVerses: IntRange? = null,
    val byteRange: ChapterRange? = null,
)

/** A build-time verified catalog; playback never calls the GitHub API. */
class CuvAudioCatalog(context: Context) {
    private val root: JSONObject = context.assets.open("cuv_audio_manifest.json").bufferedReader().use {
        JSONObject(it.readText())
    }
    private val baseUrl = root.getString("baseUrl")
    private val timings = VerseTimings(context.assets)

    fun sourceKey(mode: String): String = when (mode) {
        "rock", "shepherd", "music" -> mode
        else -> "rock"
    }

    fun chapters(mode: String, startBookId: Int, startChapter: Int): List<OnlineChapter> {
        val source = sourceKey(mode)
        val books = root.getJSONArray("books")
        return buildList {
            for (bookIndex in 0 until books.length()) {
                val book = books.getJSONObject(bookIndex)
                val bookId = book.getInt("bookId")
                if (bookId < startBookId) continue
                val firstChapter = if (bookId == startBookId) startChapter else 1
                val pattern = book.getJSONObject("paths").getString(source)
                for (chapter in firstChapter..book.getInt("chapters")) {
                    val path = pattern.replace("{chapter}", chapter.toString())
                    val starts = timings.starts(source, bookId, chapter)
                    add(OnlineChapter(bookId, chapter, baseUrl + Uri.encode(path, "/"), starts))
                }
            }
        }
    }
}
