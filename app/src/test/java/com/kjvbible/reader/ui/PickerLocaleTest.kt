package com.kjvbible.reader.ui

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Test

class PickerLocaleTest {
    @Test
    fun chineseScriptTakesPrecedenceOverRegion() {
        for (tag in listOf("zh-TW", "zh-HK", "zh-MO", "zh-Hant", "zh-Hant-CN")) {
            assertEquals(tag, Locale.TRADITIONAL_CHINESE, pickerLocale(Locale.forLanguageTag(tag)))
        }
        for (tag in listOf("zh", "zh-CN", "zh-SG", "zh-Hans-TW")) {
            assertEquals(tag, Locale.SIMPLIFIED_CHINESE, pickerLocale(Locale.forLanguageTag(tag)))
        }
    }

    @Test
    fun supportedLocalesKeepTheirRegionAndOtherLanguagesFallBackToEnglish() {
        val arabic = Locale.forLanguageTag("ar-EG")
        assertEquals(arabic, pickerLocale(arabic))
        assertEquals(Locale.UK, pickerLocale(Locale.UK))
        assertEquals(Locale.ENGLISH, pickerLocale(Locale.FRENCH))
        assertEquals(Locale.ENGLISH, pickerLocale(null))
    }

    @Test
    fun appLocaleUsesPhoneBeforeSelectionThenEditionLanguage() {
        assertEquals(Locale.TRADITIONAL_CHINESE, appLocale(null, Locale.TRADITIONAL_CHINESE))
        assertEquals(Locale.ENGLISH, appLocale("en", Locale.TRADITIONAL_CHINESE))
        assertEquals(Locale.forLanguageTag("ar"), appLocale("ar", Locale.TRADITIONAL_CHINESE))
        assertEquals(Locale.SIMPLIFIED_CHINESE, appLocale("zh", Locale.ENGLISH))
    }
}
