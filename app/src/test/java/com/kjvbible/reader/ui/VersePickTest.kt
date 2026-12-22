package com.kjvbible.reader.ui

import com.kjvbible.reader.data.Verse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VersePickTest {
    private val verses = listOf(1, 3, 4, 5, 9).map { Verse(1, 1, it, "v$it", false) }

    @Test
    fun reverseRangesSkipAbsentVersesAndCanBeRefined() {
        val span = requireNotNull(VersePick(4).tap(1, verses))
        assertEquals(listOf(4, 3, 1), span.ids.toList())
        assertNull(span.anchor)
        val subset = requireNotNull(span.tap(3, verses))
        assertEquals(setOf(1, 4, 9), subset.tap(9, verses)?.ids)
        assertNull(VersePick(1).tap(1, verses))
    }
}
