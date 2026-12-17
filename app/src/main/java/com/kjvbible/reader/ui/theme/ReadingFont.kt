package com.kjvbible.reader.ui.theme

import androidx.compose.ui.text.font.FontFamily

enum class ReadingFont(val id: String) {
    SERIF("serif"),
    SANS("sans"),
    MONOSPACE("monospace"),
    ;

    companion object {
        fun fromId(value: String?): ReadingFont = entries.firstOrNull { it.id == value } ?: SERIF
    }
}

val ReadingFont.family: FontFamily
    get() = when (this) {
        ReadingFont.SERIF -> FontFamily.Serif
        ReadingFont.SANS -> FontFamily.SansSerif
        ReadingFont.MONOSPACE -> FontFamily.Monospace
    }
