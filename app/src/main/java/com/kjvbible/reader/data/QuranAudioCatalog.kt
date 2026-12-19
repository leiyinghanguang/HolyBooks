package com.kjvbible.reader.data

import android.content.Context
import org.json.JSONObject

/** The library represents each surah as a book with one chapter. */
class QuranAudioCatalog(context: Context) {
    private val recordings = context.assets.open("quran_audio_manifest.json").bufferedReader().use { input ->
        val manifest = JSONObject(input.readText())
        val base = manifest.getString("baseUrl")
        val surahs = manifest.getJSONArray("verseStartMs")
        List(surahs.length()) { index ->
            val number = index + 1
            val starts = surahs.getJSONArray(index)
            OnlineChapter(
                bookId = 1000 + number,
                chapter = 1,
                url = base + number.toString().padStart(3, '0') + ".mp3",
                verseStartMs = List(starts.length()) { starts.getInt(it) },
            )
        }
    }

    fun chapters(startBookId: Int): List<OnlineChapter> {
        val index = recordings.indexOfFirst { it.bookId == startBookId }
        return if (index < 0) emptyList() else recordings.drop(index)
    }
}
