package com.kjvbible.reader.data

import android.content.Context
import org.json.JSONObject
import java.security.MessageDigest

private const val TAG = "asv-aiden-ylt-ryan-v1"
private const val ROOT = "https://github.com/leiyinghanguang/bibletext-audio/releases/download/$TAG/"
private val SHA256 = Regex("[0-9a-f]{64}")

/** An uncompressed ZIP member. Never play the container or use a neighbouring chapter's bytes. */
data class ChapterRange(val offset: Long, val size: Int, val sha256: String) {
    init {
        require(offset in 1..(32L * 1024 * 1024) && size in 1001..(12 * 1024 * 1024))
        require(SHA256.matches(sha256))
    }

    private val end = offset + size - 1
    val header get() = "bytes=$offset-$end"

    internal fun accepts(status: Int, contentRange: String?, contentLength: Long): Boolean {
        if (status != 206 || contentRange == null || (contentLength >= 0 && contentLength != size.toLong())) return false
        val prefix = "bytes $offset-$end/"
        return contentRange.startsWith(prefix) &&
            (contentRange.substring(prefix.length).toLongOrNull() ?: 0L) > end
    }

    internal fun matches(bytes: ByteArray): Boolean {
        val expected = ByteArray(32) { i -> sha256.substring(i * 2, i * 2 + 2).toInt(16).toByte() }
        return MessageDigest.isEqual(expected, bytes)
    }
}

internal class EnglishBibleAudio(context: Context) {
    private val assets = context.assets
    private val timings = VerseTimings(assets)
    val asv by lazy { chapters("asv", "Aiden") }
    val ylt by lazy { chapters("ylt", "Ryan") }

    private fun chapters(code: String, speaker: String): List<OnlineChapter> {
        val manifest = assets.open("${code}_audio_manifest.json").bufferedReader().use { JSONObject(it.readText()) }
        require(manifest.getInt("formatVersion") == 1 && manifest.getString("tag") == TAG)
        require(manifest.getString("edition") == code && manifest.getString("speaker") == speaker)
        val rows = manifest.getJSONArray("chapters")
        require(rows.length() == 1189)
        return List(rows.length()) { index ->
            val row = rows.getJSONObject(index)
            val book = row.getInt("book")
            val chapter = row.getInt("chapter")
            val volume = row.getInt("volume")
            val name = "$code-${speaker.lowercase()}-${book.toString().padStart(2, '0')}-${volume.toString().padStart(3, '0')}.zip"
            val range = ChapterRange(row.getLong("offset"), row.getInt("size"), row.getString("sha256"))
            // The fragment distinguishes shelf entries and resume positions within the same ZIP.
            OnlineChapter(book, chapter, "$ROOT$name#chapter=$chapter",
                timings.starts(code, book, chapter), byteRange = range)
        }
    }
}
