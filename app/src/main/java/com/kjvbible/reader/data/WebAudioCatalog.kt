package com.kjvbible.reader.data

import android.content.Context
import org.json.JSONObject

/** David Williams' public-domain WEB narration, stored as GitHub Release assets. */
class WebAudioCatalog(context: Context) {
    private val timings = VerseTimings(context.assets)
    private val root: JSONObject = context.assets.open("web_audio_manifest.json").bufferedReader().use {
        JSONObject(it.readText())
    }

    fun chapters(startBookId: Int, startChapter: Int): List<OnlineChapter> {
        val books = root.getJSONArray("books")
        val releases = root.getJSONObject("releases")
        return buildList {
            for (bookIndex in 0 until books.length()) {
                val book = books.getJSONObject(bookIndex)
                val bookId = book.getInt("bookId")
                if (bookId < startBookId) continue
                val baseUrl = releases.getJSONObject(book.getString("release")).getString("baseUrl")
                val firstChapter = if (bookId == startBookId) startChapter else 1
                for (chapter in firstChapter..book.getInt("chapters")) {
                    val name = "WEB_${bookId.toString().padStart(2, '0')}_${chapter.toString().padStart(3, '0')}.mp3"
                    val starts = timings.starts("web", bookId, chapter)
                    add(OnlineChapter(bookId, chapter, baseUrl + name, starts))
                }
            }
        }
    }
}
