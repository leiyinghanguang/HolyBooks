package com.kjvbible.reader.data

import android.content.Context
import android.net.Uri
import org.json.JSONObject

class KjvAudioCatalog(context: Context) {
    private val root: JSONObject = context.assets.open("kjv_audio_manifest.json").bufferedReader().use {
        JSONObject(it.readText())
    }
    private val baseUrl = root.getString("baseUrl")

    fun chapters(startBookId: Int, startChapter: Int): List<OnlineChapter> {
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
}
