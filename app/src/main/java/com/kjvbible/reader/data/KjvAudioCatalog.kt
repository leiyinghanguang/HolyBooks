package com.kjvbible.reader.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject

class KjvAudioCatalog(context: Context) {
    private val root: JSONObject = context.assets.open("kjv_audio_manifest.json").bufferedReader().use {
        JSONObject(it.readText())
    }
    private val baseUrl = root.getString("baseUrl")
    private val timings = VerseTimings(context.assets)
    private val musicRoot = context.assets.open("kjv_music_audio_manifest.json").bufferedReader().use {
        JSONObject(it.readText())
    }

    fun chapters(startBookId: Int, startChapter: Int): List<OnlineChapter> =
        chapters("kjv", startBookId, startChapter)

    fun chapters(mode: String, startBookId: Int, startChapter: Int): List<OnlineChapter> {
        if (mode == "kjv_music") return musicChapters(startBookId, startChapter)
        val chapters = root.getJSONArray("chapters")
        return buildList {
            var started = false
            for (index in 0 until chapters.length()) {
                val item = chapters.getJSONObject(index)
                val bookId = item.getInt("bookId")
                val chapter = item.getInt("chapter")
                if (!started && bookId == startBookId && chapter == startChapter) started = true
                if (!started) continue
                val timing = item.getJSONArray("verseStartMs")
                add(
                    OnlineChapter(
                        bookId = bookId,
                        chapter = chapter,
                        url = baseUrl + Uri.encode(item.getString("path"), "/"),
                        verseStartMs = List(timing.length()) { timing.getInt(it) },
                    ),
                )
            }
        }
    }

    private fun musicChapters(startBookId: Int, startChapter: Int): List<OnlineChapter> {
        val base = musicRoot.getString("baseUrl")
        val books = musicRoot.getJSONArray("books")
        return buildList {
            for (bookIndex in 0 until books.length()) {
                val book = books.getJSONObject(bookIndex)
                val bookId = book.getInt("bookId")
                if (bookId < startBookId) continue
                val firstChapter = if (bookId == startBookId) startChapter else 1
                for (chapter in firstChapter..book.getInt("chapters")) {
                    val path = "audio/b${bookId.toString().padStart(2, '0')}c${chapter.toString().padStart(3, '0')}.mp3"
                    val starts = timings.starts("kjv_music", bookId, chapter)
                    add(OnlineChapter(bookId, chapter, base + Uri.encode(path, "/"), starts))
                }
            }
        }
    }
}
