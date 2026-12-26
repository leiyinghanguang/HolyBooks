package com.kjvbible.reader.data

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kjvbible.reader.tts.onlineSeekMs
import com.kjvbible.reader.tts.spokenVerseAt
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class QuranVoicePacksTest {
    private val app = ApplicationProvider.getApplicationContext<Application>()

    @Test
    fun freshInstallIncludesEveryTranslationVoiceWithoutARequest() = runBlocking {
        val voices = QuranVoicePacks(app) { error("No network on launch") }.bundled()
        assertEquals(QuranVoice.entries.toSet(), voices.keys)
        assertEquals(2, voices.keys.count { it.edition == "quran_deepseek_zh" })
        assertEquals(3, voices.keys.count { it.edition == "quran_ds_en" })
        for ((voice, chapters) in voices) {
            assertEquals(114, chapters.size)
            assertEquals(6236, chapters.sumOf { it.verseStartMs.size })
            chapters.forEachIndexed { index, row ->
                assertEquals(1001 + index, row.bookId)
                assertTrue(row.url.startsWith(base(voice)))
                assertEquals(0, row.verseStartMs.first())
                assertEquals(row.verseStartMs.size, spokenVerseAt(row.verseStartMs, row.verseStartMs.last()!!))
            }
        }
    }
    private fun base(voice: QuranVoice): String = when (voice) {
        QuranVoice.ZH_SERENA, QuranVoice.ZH_UNCLEFU ->
            "https://github.com/leiyinghanguang/quran-audio/releases/download/quran-audio-zh-r7/"
        else ->
            "https://github.com/leiyinghanguang/quran-audio/releases/download/quran-audio-v1/"
    }
    private val reference = QuranAudioCatalog(app).chapters(1001)

    private fun manifest(voice: QuranVoice): JSONObject {
        val files = JSONArray()
        val timings = JSONArray()
        reference.forEachIndexed { index, chapter ->
            val number = (index + 1).toString().padStart(3, '0')
            files.put("quran-${voice.key}-$number.mp3")
            val starts = JSONArray()
            chapter.verseStartMs.indices.forEach { starts.put(it * 1234) }
            timings.put(starts)
        }
        val speaker = when (voice) {
            QuranVoice.ZH_SERENA, QuranVoice.EN_SERENA -> "Serena"
            QuranVoice.ZH_UNCLEFU -> "Uncle_Fu"
            QuranVoice.EN_AIDEN -> "Aiden"
            QuranVoice.EN_RYAN -> "Ryan"
        }
        return JSONObject()
            .put("formatVersion", 1)
            .apply {
                if (voice.edition == "quran_deepseek_zh") {
                    put("textSha256", "974302df79b4a15737c0bbcc74414420ed4d93193c24b31a6dc275e3833cf5af")
                }
            }
            .put("pack", voice.key)
            .put("edition", voice.edition)
            .put("language", voice.key.substringBefore('_'))
            .put("speaker", speaker)
            .put("baseUrl", base(voice))
            .put("files", files)
            .put("verseStartMs", timings)
    }

    @Test
    fun allFiveVoicesUseTheirOwnUrlsAndSeekTimesAndSurviveRestart() = runBlocking {
        val offline = QuranVoicePacks(app) { error("Unexpected network request") }
        for (voice in QuranVoice.entries) {
            val bundled = offline.load(voice, allowNetwork = false)
            assertTrue(bundled.isEmpty())
            val packs = QuranVoicePacks(app) { url ->
                assertEquals("${base(voice)}manifest-${voice.key}.json", url)
                manifest(voice).toString().encodeToByteArray()
            }
            val recordings = packs.load(voice, allowNetwork = true)
            assertEquals(114, recordings.size)
            assertEquals(6236, recordings.sumOf { it.verseStartMs.size })
            assertEquals(1001, recordings.first().bookId)
            assertEquals(1114, recordings.last().bookId)
            assertEquals("${base(voice)}quran-${voice.key}-114.mp3", recordings.last().url)
            assertEquals(1234, onlineSeekMs(recordings[1].verseStartMs, 2))
            assertEquals(286, spokenVerseAt(recordings[1].verseStartMs, 285 * 1234))
            assertEquals(recordings, offline.load(voice, allowNetwork = false))
            assertEquals(recordings, offline.load(voice, allowNetwork = true))
        }
    }

    @Test
    fun revisedChineseVoicesRejectOldTextAndRetryWithoutReusingLegacyCache() = runBlocking {
        for (voice in listOf(QuranVoice.ZH_SERENA, QuranVoice.ZH_UNCLEFU)) {
            val legacy = "quran-audio-zh-r6"
            val data = manifest(voice)
            java.io.File(app.noBackupFilesDir, "quran-audio-$legacy-${voice.key}.json").writeText(data.toString())
            val packs = QuranVoicePacks(app) { data.toString().encodeToByteArray() }
            assertTrue(packs.load(voice, allowNetwork = false).isEmpty())
            val baseUrl = data.getString("baseUrl")
            data.put("baseUrl", baseUrl.replace(voice.releaseTag, legacy))
            assertTrue(packs.load(voice, allowNetwork = true).isEmpty())
            data.put("baseUrl", baseUrl)
            val hash = data.remove("textSha256")
            assertTrue(packs.load(voice, allowNetwork = true).isEmpty())
            data.put("textSha256", "7e7fcb8603bdc3be17945764c037de875879b4f526ca33b3093db1d97b8c39c2")
            assertTrue(packs.load(voice, allowNetwork = true).isEmpty())
            data.put("textSha256", hash)
            assertEquals(114, packs.load(voice, allowNetwork = true).size)
            assertEquals(114, packs.load(voice, allowNetwork = false).size)
        }
    }

    @Test
    fun unavailableOrInvalidManifestDoesNotPreventLaterRetry() = runBlocking {
        val voice = QuranVoice.EN_RYAN
        var response: ByteArray? = null
        val packs = QuranVoicePacks(app) { response }
        assertTrue(packs.load(voice, allowNetwork = true).isEmpty())
        val broken = QuranVoicePacks(app) { throw IOException("Connection failed") }
        assertTrue(broken.load(voice, allowNetwork = true).isEmpty())
        for (data in listOf(ByteArray(150_000), "{".encodeToByteArray())) {
            response = data
            assertTrue(packs.load(voice, allowNetwork = true).isEmpty())
        }
        suspend fun reject(edit: JSONObject.() -> Unit) {
            response = manifest(voice).apply(edit).toString().encodeToByteArray()
            assertTrue(packs.load(voice, allowNetwork = true).isEmpty())
            assertTrue(packs.load(voice, allowNetwork = false).isEmpty())
        }
        reject { put("formatVersion", 2) }
        reject { put("edition", "quran_deepseek_zh") }
        reject { put("pack", "en_aiden") }
        reject { put("language", "zh") }
        reject { put("speaker", "Aiden") }
        reject { put("baseUrl", "https://example.org/") }
        reject { getJSONArray("files").put(0, "../unexpected.mp3") }
        reject { getJSONArray("files").remove(113) }
        reject { getJSONArray("verseStartMs").remove(113) }
        reject { getJSONArray("verseStartMs").getJSONArray(1).remove(285) }
        for (bad in listOf(-1, 0, 1234.5, "1234", JSONObject.NULL)) {
            reject { getJSONArray("verseStartMs").getJSONArray(0).put(1, bad) }
        }
        response = manifest(voice).toString().encodeToByteArray()
        assertEquals(114, packs.load(voice, allowNetwork = true).size)
    }
}
