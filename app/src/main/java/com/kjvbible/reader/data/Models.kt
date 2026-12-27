package com.kjvbible.reader.data

data class Edition(
    val id: Int,
    val code: String,
    val collectionId: Int,
    val name: String,
    val shortName: String,
    val language: String,
    val primaryVersionId: Int,
    val secondaryVersionId: Int?,
    val sort: Int,
    val contentRevision: String,
    val revisedAt: String,
    val revisionNote: String,
    val subtitle: String = "",
) {
    val isQuran: Boolean get() = collectionId == 2
    val ttsLanguage: String get() = if (primaryVersionId == 6) "ar" else language

    val displayName: String get() = when (code) {
        "quran_ar" -> "القرآن الكريم"
        "quran_deepseek_zh" -> "古兰经 · DeepSeek Flash 2"
        "quran_ds_en" -> "Quran · DS V4 Pro English"
        else -> name
    }

    val languageBadge: String get() = when (code) {
        "quran_ar" -> "العربية"
        "quran_literal_zh" -> "中文 · AI 直译初稿"
        "quran_deepseek_zh" -> "中文"
        "quran_literal_en" -> "English · AI literal draft"
        "quran_ds_en" -> "English"
        else -> shortName
    }
}

data class Book(
    val id: Int,
    val collectionId: Int,
    val name: String,
    val nameZh: String?,
    val nameAr: String?,
    val abbrev: String,
    val chapters: Int,
    val verseCount: Int,
    val sort: Int,
) {
    fun displayName(language: String): String = when {
        language == "ar" && !nameAr.isNullOrBlank() -> nameAr
        language == "zh" && !nameZh.isNullOrBlank() -> nameZh
        else -> name
    }
}

data class Verse(
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val text: String,
    val paragraphStart: Boolean,
)

data class SearchHit(
    val bookId: Int,
    val bookName: String,
    val bookNameZh: String?,
    val chapter: Int,
    val verse: Int,
    val text: String,
    val arabic: String? = null,
    /** Stable SQLite row id used for fast keyset pagination. */
    val rowId: Long = 0,
)

data class SearchPage(
    val hits: List<SearchHit>,
    val total: Int,
)

data class Bookmark(
    val id: Long,
    val editionId: Int?,
    val editionCode: String?,
    val contentRevision: String?,
    val contentFingerprint: String?,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val text: String,
    val secondaryText: String?,
    val note: String?,
    val currentText: String?,
    val bookmarked: Boolean,
    val createdAt: Long,
    val updatedAt: Long,
)

data class LastRead(
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
    val legacyChapterOnly: Boolean = false,
)

data class ChapterRef(
    val bookId: Int,
    val chapter: Int,
    val label: String,
)
