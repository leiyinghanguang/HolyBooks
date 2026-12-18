package com.kjvbible.reader.data

import android.content.res.AssetManager
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.IOException

/** Optional per-recording timings. A null slot preserves the numbering of omitted verses. */
internal class VerseTimings(private val assets: AssetManager) {
    private val sources = mutableMapOf<String, Map<String, List<Int?>>>()

    fun starts(source: String, bookId: Int, chapter: Int): List<Int?> =
        sources.getOrPut(source) { load(source) }["$bookId:$chapter"].orEmpty()

    private fun load(source: String): Map<String, List<Int?>> = try {
        assets.open("verse_timings/$source.json").bufferedReader().use { parseVerseTimings(it.readText()) }
    } catch (_: IOException) {
        emptyMap()
    }
}

internal fun parseVerseTimings(text: String): Map<String, List<Int?>> {
    val root = try {
        JSONObject(text)
    } catch (_: JSONException) {
        return emptyMap()
    }
    return buildMap {
        for (name in root.keys()) {
            val key = name.toString()
            val times = root.optJSONArray(key)?.validatedStarts() ?: continue
            put(key, times)
        }
    }
}

private fun JSONArray.validatedStarts(): List<Int?>? {
    var previous = -1
    val starts = List(length()) { index ->
        val value = opt(index)
        if (value === JSONObject.NULL) return@List null
        if (value !is Int || value <= previous) return null
        previous = value
        value
    }
    return starts.takeIf { previous >= 0 }
}
