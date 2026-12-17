package com.kjvbible.reader.ui.theme

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontWeight
import com.kjvbible.reader.R

enum class ReadingFont(val id: String) {
    SERIF("serif"),
    SANS("sans"),
    KAI("kai"),
    MONOSPACE("monospace"),
    ;

    companion object {
        fun fromId(value: String?): ReadingFont = entries.firstOrNull { it.id == value } ?: SERIF
    }
}

private val HolyBooksSerif = FontFamily(Font(R.font.holybooks_serif_sc, weight = FontWeight.Normal))
private val HolyBooksSans = FontFamily(Font(R.font.holybooks_sans_sc, weight = FontWeight.Normal))
private val HolyBooksKai = FontFamily(Font(R.font.holybooks_reading_kai, weight = FontWeight.Normal))

val ReadingFont.family: FontFamily
    get() = when (this) {
        ReadingFont.SERIF -> HolyBooksSerif
        ReadingFont.SANS -> HolyBooksSans
        ReadingFont.KAI -> HolyBooksKai
        ReadingFont.MONOSPACE -> FontFamily.Monospace
    }
