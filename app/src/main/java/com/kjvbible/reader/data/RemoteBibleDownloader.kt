package com.kjvbible.reader.data

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

class RemoteBibleDownloader(private val context: Context) {
    fun download(
        version: RemoteBibleVersion,
        onProgress: (downloaded: Long, total: Long?) -> Unit,
    ): File {
        val directory = File(context.cacheDir, "bible-downloads").apply { mkdirs() }
        val target = File(directory, "${version.code}.json.part")
        val connection = (URL(version.url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = true
            requestMethod = "GET"
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "HolyBooks-Android")
        }
        try {
            val status = connection.responseCode
            if (status != HttpURLConnection.HTTP_OK) error("Download failed (HTTP $status)")
            val total = connection.contentLengthLong.takeIf { it > 0 }
            connection.inputStream.buffered().use { input ->
                target.outputStream().buffered().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    var downloaded = 0L
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        output.write(buffer, 0, count)
                        downloaded += count
                        onProgress(downloaded, total)
                        if (downloaded > 80 * 1024 * 1024) error("Translation is unexpectedly large")
                    }
                }
            }
            if (target.length() < 1_000) error("Downloaded translation is empty")
            return target
        } catch (t: Throwable) {
            target.delete()
            throw t
        } finally {
            connection.disconnect()
        }
    }
}
