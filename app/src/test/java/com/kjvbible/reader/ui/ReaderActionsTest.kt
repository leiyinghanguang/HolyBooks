package com.kjvbible.reader.ui

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class ReaderActionsTest {
    @Test
    fun shareChooserCanLaunchFromLocalizedNonActivityContext() {
        val target = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "scripture")
        }
        val chooser = shareChooser(target)
        assertEquals(Intent.ACTION_CHOOSER, chooser.action)
        assertTrue(chooser.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertNotNull(chooser.extras?.get(Intent.EXTRA_INTENT))
    }

    @Test
    fun verseNumbersScaleWithBodyTextAndReserveWiderColumns() {
        assertTrue(verseNumberFontSize(30) > verseNumberFontSize(18))
        assertTrue(verseNumberColumnWidth(30) > verseNumberColumnWidth(18))
        assertEquals(12f, verseNumberFontSize(13))
        assertEquals(32f, verseNumberColumnWidth(13))
    }
}
