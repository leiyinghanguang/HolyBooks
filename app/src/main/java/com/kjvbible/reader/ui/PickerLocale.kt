package com.kjvbible.reader.ui

import java.util.Locale

/** Match the phone's primary language to the available edition-picker translations. */
internal fun pickerLocale(phone: Locale?): Locale = when (phone?.language) {
    "zh" -> when {
        phone.script == "Hant" -> Locale.TRADITIONAL_CHINESE
        phone.script == "Hans" -> Locale.SIMPLIFIED_CHINESE
        phone.country in setOf("TW", "HK", "MO") -> Locale.TRADITIONAL_CHINESE
        else -> Locale.SIMPLIFIED_CHINESE
    }
    "ar", "en" -> phone
    else -> Locale.ENGLISH
}

/** Picker and reader follow the active edition's language once one has been chosen. */
internal fun appLocale(editionLanguage: String?, phoneLocale: Locale): Locale = when (editionLanguage) {
    null -> phoneLocale
    "zh" -> Locale.SIMPLIFIED_CHINESE
    else -> Locale.forLanguageTag(editionLanguage)
}
