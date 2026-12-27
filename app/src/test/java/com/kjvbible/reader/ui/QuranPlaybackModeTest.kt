package com.kjvbible.reader.ui

import com.kjvbible.reader.data.QuranVoice
import org.junit.Assert.assertEquals
import org.junit.Test

class QuranPlaybackModeTest {
    @Test
    fun bibleVoicesRespectEditionAndDeviceChoice() {
        assertEquals(AudioPlaybackMode.ASV, biblePlaybackMode("asv", null, "auto"))
        assertEquals(AudioPlaybackMode.YLT, biblePlaybackMode("ylt", null, "rock"))
        assertEquals(AudioPlaybackMode.DEVICE, biblePlaybackMode("ylt", "device", "auto"))
        assertEquals(AudioPlaybackMode.ASV, biblePlaybackMode("asv", "asv", "device"))
        assertEquals(AudioPlaybackMode.DEVICE, biblePlaybackMode("asv", null, "device"))
    }

    @Test
    fun onlyValidatedVoicesFromTheChosenTranslationCanBeRestored() {
        val packs = QuranVoice.entries.toSet()
        for (voice in packs) {
            val other = if (voice.edition == "quran_ds_en") "quran_deepseek_zh" else "quran_ds_en"
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode(voice.edition, voice.key))
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode(other, voice.key, packs))
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode("quran_literal_zh", voice.key, packs))
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode("quran_literal_en", voice.key, packs))
            assertEquals(AudioPlaybackMode.GHAMDI, quranPlaybackMode("quran_ar", voice.key, packs))
            assertEquals(voice.key, quranPlaybackMode(voice.edition, voice.key, packs).id)
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode(voice.edition, null, packs))
            assertEquals(AudioPlaybackMode.GHAMDI, quranPlaybackMode(voice.edition, "ghamdi", packs))
        }
    }

    @Test
    fun translationAudioDefaultsToTheSelectedLanguage() {
        assertEquals(AudioPlaybackMode.GHAMDI, quranPlaybackMode("quran_ar", null))
        assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode("quran_ar", "device"))
        for (code in listOf("quran_ds_en", "quran_deepseek_zh", "quran_literal_zh", "quran_literal_en")) {
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode(code, null))
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode(code, "rock"))
            assertEquals(AudioPlaybackMode.GHAMDI, quranPlaybackMode(code, "ghamdi"))
        }
    }
}
