package com.kjvbible.reader.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class QuranPlaybackModeTest {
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
