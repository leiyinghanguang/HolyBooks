package com.kjvbible.reader.ui

import com.kjvbible.reader.data.Book
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.data.Verse
import org.junit.Assert.assertEquals
import org.junit.Test

class ReaderTargetIndexTest {
    private val edition = Edition(
        id = 6,
        code = "quran_ar",
        collectionId = 2,
        name = "Quran",
        shortName = "Arabic",
        language = "ar",
        primaryVersionId = 6,
        secondaryVersionId = null,
        sort = 1,
    )
    private val book = Book(
        id = 1002,
        collectionId = 2,
        name = "Al-Baqarah",
        nameZh = null,
        nameAr = null,
        abbrev = "BAQ",
        chapters = 1,
        verseCount = 5,
        sort = 2,
    )
    private val verses = (1..5).map { Verse(book.id, 1, it, "verse $it", false) }

    private fun reader(bismillah: String?) = ReaderUi(
        edition = edition,
        book = book,
        chapter = 1,
        primary = verses,
        secondary = null,
        bismillah = bismillah,
        prev = null,
        next = null,
        bookmarked = emptySet(),
    )

    @Test
    fun verseIndexIsUsedDirectlyWithoutBismillahHeader() {
        assertEquals(2, readerTargetItemIndex(reader(null), focusVerse = 3))
    }

    @Test
    fun bismillahHeaderOffsetsVerseIndex() {
        assertEquals(3, readerTargetItemIndex(reader("بسم الله"), focusVerse = 3))
    }

    @Test
    fun missingOrUnknownFocusStartsAtChapterTop() {
        assertEquals(0, readerTargetItemIndex(reader(null), focusVerse = null))
        assertEquals(0, readerTargetItemIndex(reader(null), focusVerse = 99))
        assertEquals(0, readerTargetItemIndex(reader("بسم الله"), focusVerse = null))
    }
}
