package com.kjvbible.reader.data

import android.content.Context
import android.media.MediaMetadataRetriever
import androidx.compose.runtime.*
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.*

/** Only URLs from local, verified catalogues are accepted. Segments may share a recording. */
internal class AudioShelf(context: Context) {
    private val directory = File(context.noBackupFilesDir, "chapter-audio")

    private fun file(url: String): File {
        val id = MessageDigest.getInstance("SHA-256").digest(url.toByteArray())
        return File(
            directory,
            android.util.Base64.encodeToString(
                id,
                android.util.Base64.URL_SAFE or
                    android.util.Base64.NO_WRAP or
                    android.util.Base64.NO_PADDING,
            ) + ".audio",
        )
    }

    fun resolve(url: String) = file(url).takeIf { it.length() > 0 }?.absolutePath

    var size by mutableLongStateOf(0L)
        private set

    var count by mutableIntStateOf(0)
        private set

    var total by mutableIntStateOf(0)
        private set

    var done by mutableIntStateOf(0)
        private set

    var busy by mutableStateOf(false)
        private set

    var failed by mutableStateOf(false)
        private set

    private var task: Job? = null

    suspend fun scan() {
        val files =
            withContext(Dispatchers.IO) {
                directory
                    .listFiles()
                    ?.filter { it.extension == "audio" }
                    ?.map { it.length() }
                    .orEmpty()
            }
        size = files.sum()
        count = files.size
    }

    fun cancel() = task?.cancel()

    fun change(
        scope: CoroutineScope,
        queue: List<OnlineChapter>,
        remove: Boolean = false,
        clear: Boolean = false,
    ) {
        if (busy) return
        busy = true
        failed = false
        total = 0
        done = 0
        task =
            scope.launch {
                try {
                    val urls = queue.map { it.url }.distinct()
                    total = urls.size
                    if (clear)
                        withContext(Dispatchers.IO) {
                            directory
                                .listFiles()
                                ?.filter { it.extension == "audio" }
                                ?.forEach { check(it.delete()) }
                        }
                    for (url in urls) {
                        ensureActive()
                        withContext(Dispatchers.IO) {
                            val dest = file(url)
                            if (remove) {
                                if (dest.exists()) check(dest.delete())
                            } else if (!dest.exists()) download(url, dest)
                        }
                        done++
                        if (done % 12 == 0) scan()
                    }
                } catch (e: CancellationException) {
                    total = 0
                    throw e
                } catch (_: Exception) {
                    failed = true
                } finally {
                    withContext(NonCancellable) {
                        scan()
                        busy = false
                    }
                }
            }
    }

    private suspend fun download(url: String, target: File) {
        directory.mkdirs()
        var location = URL(url)
        repeat(5) {
            require(
                location.protocol == "https" &&
                    location.port in listOf(-1, 443) &&
                    location.userInfo == null &&
                    location.host in
                        setOf(
                            "github.com",
                            "raw.githubusercontent.com",
                            "release-assets.githubusercontent.com",
                            "objects.githubusercontent.com",
                            "server7.mp3quran.net",
                        )
            )
            val conn =
                (location.openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    connectTimeout = 10000
                    readTimeout = 16000
                    setRequestProperty("Accept-Encoding", "identity")
                }
            try {
                val status = conn.responseCode
                if (status in listOf(301, 302, 303, 307, 308)) {
                    location =
                        URL(location, conn.getHeaderField("Location") ?: error("Missing location"))
                    return@repeat
                }
                check(status == 200)
                val temp = File(target.path + ".part")
                try {
                    val total = conn.contentLengthLong
                    val limit = 256L * 1024 * 1024
                    check(
                        total <= limit &&
                            directory.usableSpace > maxOf(0, total) + 32L * 1024 * 1024
                    )
                    conn.inputStream.use { input ->
                        temp.outputStream().buffered().use { output ->
                            val buffer = ByteArray(65536)
                            var bytes = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val n = input.read(buffer)
                                if (n < 0) break
                                bytes += n
                                check(bytes <= limit)
                                output.write(buffer, 0, n)
                            }
                            check(bytes > 1000 && (total < 0 || bytes == total))
                        }
                    }
                    val meta = MediaMetadataRetriever()
                    try {
                        meta.setDataSource(temp.path)
                        check(
                            (meta
                                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                                ?.toLongOrNull() ?: 0) > 0
                        )
                    } finally {
                        meta.release()
                    }
                    currentCoroutineContext().ensureActive()
                    check(temp.renameTo(target))
                } finally {
                    temp.delete()
                }
                return
            } finally {
                conn.disconnect()
            }
        }
        error("Too many redirects")
    }
}

/** A single logical verse can live in a neighbouring chapter's file. Never play past the cut. */
internal fun OnlineChapter.clip(verse: Int): OnlineChapter? {
    if (deviceVerses != null) return null
    val start = verseStartMs.getOrNull(verse - 1) ?: return null
    val next = verseStartMs.drop(verse).filterNotNull().firstOrNull()
    val end = listOfNotNull(next, endMs).minOrNull()
    if (end != null && end <= start) return null
    return copy(firstVerse = verse, endMs = end)
}
