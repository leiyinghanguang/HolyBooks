package com.kjvbible.reader.ui

import com.kjvbible.reader.data.Book
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.data.Verse
import com.kjvbible.reader.data.LastRead
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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
        contentRevision = "r1",
        revisedAt = "2026-12-11",
        revisionNote = "Tanzil",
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

    @Test
    fun visibleItemIndexesIgnoreBismillahAndTrailingSpacer() {
        assertEquals(null, readerVerseAtItemIndex(reader("بسم الله"), 0))
        assertEquals(1, readerVerseAtItemIndex(reader("بسم الله"), 1))
        assertEquals(3, readerVerseAtItemIndex(reader(null), 2))
        assertEquals(null, readerVerseAtItemIndex(reader(null), 5))
    }

    @Test
    fun continueReadingUsesActualVerseAndFallsBackWithoutUsingAHeader() {
        assertEquals(1, resolveContinueVerse(verses, LastRead(book.id, 1, 1, legacyChapterOnly = true)))
        assertEquals(4, resolveContinueVerse(verses, LastRead(book.id, 1, 4)))
        assertEquals(1, resolveContinueVerse(verses, LastRead(book.id, 1, 99)))
        assertEquals(null, resolveContinueVerse(emptyList(), LastRead(book.id, 1, 1)))
    }

    @Test
    fun searchScopeRejectsChaptersOutsideTheBook() {
        assertEquals(1, validSearchChapter(book, 1))
        assertNull(validSearchChapter(book, 0))
        assertNull(validSearchChapter(book, 2))
        assertNull(validSearchChapter(book, null))
    }

    @Test
    fun backGesturesNeverChooseTheSystemExitAction() {
        assertEquals(AppBackAction.BACK, appBackAction(true, Screen.Reader(1, 1), 0))
        assertEquals(AppBackAction.READ_TAB, appBackAction(false, Screen.Home, 2))
        assertEquals(AppBackAction.OPEN_PICKER, appBackAction(false, Screen.Home, 0))
        assertEquals(AppBackAction.STAY, appBackAction(false, Screen.Picker, 0))
        assertEquals(AppBackAction.STAY, appBackAction(false, Screen.Chapters(1), 0))
    }
}
