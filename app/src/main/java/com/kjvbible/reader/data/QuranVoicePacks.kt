package com.kjvbible.reader.data

import android.content.Context
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject

private const val FULL_RELEASE_TAG = "quran-audio-v1"
private const val ZH_RELEASE_TAG = "quran-audio-zh-r7"
// Lowercase SHA-256 of all 6,236 Chinese verses in order, joined by LF without a trailing LF.
private const val ZH_TEXT_SHA256 = "974302df79b4a15737c0bbcc74414420ed4d93193c24b31a6dc275e3833cf5af"
private const val RELEASE_DOWNLOAD_ROOT =
    "https://github.com/leiyinghanguang/quran-audio/releases/download"
private const val MAX_BYTES = 128 * 1024

internal enum class QuranVoice(val key: String, val edition: String) {
    ZH_SERENA("zh_serena", "quran_deepseek_zh"),
    ZH_UNCLEFU("zh_unclefu", "quran_deepseek_zh"),
    EN_AIDEN("en_aiden", "quran_ds_en"),
    EN_RYAN("en_ryan", "quran_ds_en"),
    EN_SERENA("en_serena", "quran_ds_en");

    val releaseTag: String
        get() = if (edition == "quran_deepseek_zh") ZH_RELEASE_TAG else FULL_RELEASE_TAG

    val releaseBaseUrl: String
        get() = "$RELEASE_DOWNLOAD_ROOT/$releaseTag/"
}

/** Local timing indexes for first launch. Missing indexes can still be recovered online. */
internal class QuranVoicePacks(
    context: Context,
    private val fetch: (String) -> ByteArray? = ::downloadManifest,
) {
    private val app = context.applicationContext
    private val counts by lazy {
        QuranAudioCatalog(app).chapters(1001).map { it.verseStartMs.size }
    }

    suspend fun bundled(): Map<QuranVoice, List<OnlineChapter>> = withContext(Dispatchers.IO) {
        buildMap {
            for (voice in QuranVoice.entries) {
                val bytes = try {
                    app.assets.open("quran_voices/manifest-" + voice.key + ".json").use { it.readBytes() }
                } catch (_: IOException) {
                    continue
                }
                parse(voice, bytes, voice.releaseBaseUrl)?.let { put(voice, it) }
            }
        }
    }

    suspend fun load(voice: QuranVoice, allowNetwork: Boolean): List<OnlineChapter> = withContext(Dispatchers.IO) {
        val baseUrl = voice.releaseBaseUrl
        val cache = File(app.noBackupFilesDir, "quran-audio-" + voice.releaseTag + "-" + voice.key + ".json")
        try {
            if (cache.length() in 1L..MAX_BYTES.toLong()) {
                parse(voice, cache.readBytes(), baseUrl)?.let { return@withContext it }
            }
        } catch (_: IOException) {
            // A missing or unreadable cache can be replaced when the user checks online.
        }
        if (!allowNetwork) return@withContext emptyList()
        val bytes = try {
            fetch(baseUrl + "manifest-" + voice.key + ".json")
        } catch (_: IOException) {
            null
        } ?: return@withContext emptyList()
        val recordings = parse(voice, bytes, baseUrl) ?: return@withContext emptyList()
        try {
            val temp = File.createTempFile("quran", ".tmp", app.noBackupFilesDir)
            try {
                temp.writeBytes(bytes)
                temp.renameTo(cache)
            } finally {
                temp.delete()
            }
        } catch (_: IOException) {
            // A full disk need not prevent this session from streaming.
        }
        recordings
    }

    private fun parse(voice: QuranVoice, bytes: ByteArray, baseUrl: String): List<OnlineChapter>? {
        if (bytes.size !in 1..MAX_BYTES) return null
        try {
            val root = JSONObject(bytes.decodeToString())
            if (root.opt("formatVersion") != 1 || root.opt("pack") != voice.key ||
                root.opt("edition") != voice.edition || root.opt("baseUrl") != baseUrl ||
                root.opt("language") != voice.key.substringBefore('_') ||
                root.getString("speaker").replace("_", "").lowercase() != voice.key.substringAfter('_')
            ) return null
            if (voice.releaseTag == ZH_RELEASE_TAG && root.opt("textSha256") != ZH_TEXT_SHA256) return null
            val files = root.getJSONArray("files")
            val rows = root.getJSONArray("verseStartMs")
            if (files.length() != counts.size || rows.length() != counts.size) return null
            return counts.mapIndexed { index, count ->
                val number = (index + 1).toString().padStart(3, '0')
                val file = "quran-${voice.key}-$number.mp3"
                if (files.opt(index) != file) return null
                val row = rows.getJSONArray(index)
                if (row.length() != count || row.opt(0) != 0) return null
                var previous = -1
                val starts = List(count) { verse ->
                    val start = row.opt(verse)
                    if (start !is Int || start <= previous) return null
                    previous = start
                    start
                }
                OnlineChapter(1001 + index, 1, baseUrl + file, starts)
            }
        } catch (_: JSONException) {
            return null
        }
    }
}

private fun downloadManifest(url: String): ByteArray? {
    var target = URL(url)
    // GitHub redirects public release downloads to a signed asset URL.
    repeat(2) {
        val connection = (target.openConnection() as HttpURLConnection).apply {
            connectTimeout = 5_000
            readTimeout = 8_000
            instanceFollowRedirects = false
        }
        try {
            when (connection.responseCode) {
                301, 302, 303, 307, 308 -> {
                    target = URL(connection.getHeaderField("Location") ?: return null)
                    if (target.protocol != "https" || target.host != "release-assets.githubusercontent.com" ||
                        target.userInfo != null || target.port !in listOf(-1, 443)
                    ) return null
                }
                200 -> {
                    if (connection.contentLengthLong > MAX_BYTES) return null
                    connection.inputStream.use { input ->
                        val buffer = ByteArray(MAX_BYTES + 1)
                        var size = 0
                        while (size <= MAX_BYTES) {
                            val read = input.read(buffer, size, buffer.size - size)
                            if (read < 0) return buffer.copyOf(size)
                            size += read
                        }
                    }
                    return null
                }
                else -> return null
            }
        } finally {
            connection.disconnect()
        }
    }
    return null
}
