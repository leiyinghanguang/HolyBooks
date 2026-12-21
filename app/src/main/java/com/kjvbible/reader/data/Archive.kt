package com.kjvbible.reader.data

import android.content.ContentValues
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import java.io.InputStream
import androidx.core.database.sqlite.transaction
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONObject

internal object Archive {
    private const val limit = 32 * 1024 * 1024
    private val marker = Regex("""mark\.[a-zA-Z0-9._-]{1,160}\.\d{1,5}\.\d{1,3}\.\d{1,3}""")
    private const val divider = "\n\n———\n\n"

    fun read(input: InputStream): ByteArray {
        val buffer = ByteArray(32768)
        val data = java.io.ByteArrayOutputStream()
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            require(data.size() + n <= limit)
            data.write(buffer, 0, n)
        }
        return data.toByteArray()
    }

    private fun str(obj: JSONObject, key: String): String? {
        val item = obj.opt(key)
        if (item == null || item == JSONObject.NULL) return null
        return (item as String).also { require(it.length <= limit / 2) }
    }

    fun encode(saved: List<Bookmark>, prefs: SharedPreferences): ByteArray {
        val entries = JSONArray()
        for (b in saved) entries.put(
            JSONObject().apply {
                put("edition", b.editionCode)
                put("revision", b.contentRevision)
                put("book", b.bookId)
                put("chapter", b.chapter)
                put("verse", b.verse)
                put("text", b.text)
                put("translation", b.secondaryText)
                put("note", b.note)
                put("bookmark", b.bookmarked)
                put("created", b.createdAt)
                put("updated", b.updatedAt)
            }
        )
        val marks = JSONObject()
        for ((key, value) in prefs.all) if (marker.matches(key) && value is Int)
            marks.put(key, value)
        return JSONObject()
            .put("format", "HolyBooks-1")
            .put("entries", entries)
            .put("marks", marks)
            .toString()
            .encodeToByteArray()
            .also { require(it.size <= limit) }
    }

    fun merge(
        bytes: ByteArray,
        user: SQLiteDatabase,
        prefs: SharedPreferences,
        hash: (String) -> String,
    ) {
        val root = JSONObject(bytes.decodeToString(throwOnInvalidSequence = true))
        require(root.getString("format") == "HolyBooks-1")
        val marks = root.getJSONObject("marks")
        val changes = mutableMapOf<String,Int>()
        for (key in marks.keys()) {
            val value = marks.getInt(key)
            require(marker.matches(key) && value in 1..5)
            if (!prefs.contains(key)) changes[key] = value
        }
        val rows = root.getJSONArray("entries")
        user.transaction {
            for (i in 0 until rows.length()) {
                val row = rows.getJSONObject(i)
                val code = str(row, "edition")
                require(code == null || (code.length in 1..160 && !code.contains('\u0000')))
                val b = row.getInt("book")
                val c = row.getInt("chapter")
                val v = row.getInt("verse")
                require(b in 1..99999 && c in 1..999 && v in 1..999)
                val text = str(row, "text") ?: error("Missing text")
                val note = str(row, "note")?.takeIf { it.isNotBlank() }
                val marked = row.getBoolean("bookmark")
                val updated = row.getLong("updated")
                val created = row.getLong("created")
                if (note == null && !marked) continue
                val keys = arrayOf(code.orEmpty(), b.toString(), c.toString(), v.toString())
                user
                    .rawQuery(
                        "SELECT id,note,is_bookmarked,updated_at,text FROM saved_entries " +
                            "WHERE IFNULL(edition_code,'')=? AND book_id=? AND chapter=? AND verse=?",
                        keys,
                    )
                    .use { cursor ->
                        if (cursor.moveToFirst()) {
                            val old = cursor.getString(1)
                            val incoming =
                                if (text != cursor.getString(4))
                                    listOfNotNull(text, note).joinToString("\n")
                                else note
                            val combined =
                                listOfNotNull(old, incoming)
                                    .flatMap { it.split(divider) }
                                    .distinct()
                                    .joinToString(divider)
                                    .ifBlank { null }
                            user.execSQL(
                                "UPDATE saved_entries SET note=?,is_bookmarked=?,updated_at=? WHERE id=?",
                                arrayOf<Any?>(
                                    combined,
                                    if (marked || cursor.getInt(2) == 1) 1 else 0,
                                    maxOf(updated, cursor.getLong(3)),
                                    cursor.getLong(0),
                                ),
                            )
                        } else {
                            user.insertOrThrow(
                                "saved_entries",
                                null,
                                ContentValues().apply {
                                    put("edition_code", code)
                                    put("content_revision", str(row, "revision"))
                                    put("content_fingerprint", hash(text))
                                    put("book_id", b)
                                    put("chapter", c)
                                    put("verse", v)
                                    put("text", text)
                                    put("secondary_text", str(row, "translation"))
                                    put("note", note)
                                    put("is_bookmarked", if (marked) 1 else 0)
                                    put("created_at", created)
                                    put("updated_at", updated)
                                },
                            )
                        }
                    }
            }
        }
        prefs.edit { for ((key, value) in changes) putInt(key, value) }
    }
}
