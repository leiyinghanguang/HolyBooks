package com.kjvbible.reader.ui

import com.kjvbible.reader.data.QuranVoice
import org.junit.Assert.assertEquals
import org.junit.Test

class QuranPlaybackModeTest {
    @Test
    fun onlyValidatedVoicesFromTheChosenTranslationCanBeRestored() {
        val packs = QuranVoice.entries.toSet()
        for (voice in packs) {
            val other = if (voice.edition == "quran_ds_en") "quran_deepseek_zh" else "quran_ds_en"
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode(voice.edition, voice.key))
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode(other, voice.key, packs))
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
        for (code in listOf("quran_ds_en", "quran_deepseek_zh")) {
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode(code, null))
            assertEquals(AudioPlaybackMode.DEVICE, quranPlaybackMode(code, "rock"))
            assertEquals(AudioPlaybackMode.GHAMDI, quranPlaybackMode(code, "ghamdi"))
        }
    }
}
