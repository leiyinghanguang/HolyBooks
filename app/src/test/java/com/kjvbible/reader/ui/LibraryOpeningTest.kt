package com.kjvbible.reader.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kjvbible.reader.data.LibrarySetup
import com.kjvbible.reader.ui.theme.KjvTheme
import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "zh-rCN-w390dp-h844dp-320dpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class LibraryOpeningTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Test
    fun altarBurnsWhileUnpackingAndIndexing() {
        val host = Robolectric.buildActivity(ComponentActivity::class.java).setup()
        val activity = host.get()
        val stage = mutableStateOf<LibrarySetup>(LibrarySetup.Unpacking(42))
        val night = mutableStateOf(true)
        compose.mainClock.autoAdvance = false
        activity.setContent {
            KjvTheme(darkTheme = night.value) {
                SacredBackdrop(reading = false) { LibraryOpening(stage.value) }
            }
        }
        fun capture(name: String): Bitmap {
            val bitmap = compose.runOnIdle {
                val view = activity.window.decorView
                Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
                    .also { view.draw(Canvas(it)) }
            }
            val dir = File("build/outputs/reading-previews").apply { mkdirs() }
            File(dir, "opening-$name.png").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
            return bitmap
        }
        compose.mainClock.advanceTimeBy(32)
        compose.onNodeWithTag("librarySetup").assertExists()
        val altar = compose.onNodeWithTag("bronzeAltar").fetchSemanticsNode().boundsInRoot
        val motto = compose.onNodeWithText("万王之王是上帝的话语").fetchSemanticsNode().boundsInRoot
        val progress = compose.onNodeWithText("正在解压离线经文 · 42%").fetchSemanticsNode().boundsInRoot
        assertTrue(motto.bottom <= altar.top && altar.bottom <= progress.top)
        fun fire(name: String) = Bitmap.createBitmap(
            capture(name), altar.left.toInt(), altar.top.toInt(), altar.width.toInt(), (altar.height * .4f).toInt(),
        )
        val start = fire("start")
        compose.mainClock.advanceTimeBy(480)
        assertFalse(start.sameAs(fire("night")))
        compose.runOnIdle {
            night.value = false
            stage.value = LibrarySetup.Indexing
        }
        compose.mainClock.advanceTimeBy(640)
        compose.onNodeWithText("正在建立全文搜索索引…").assertExists()
        compose.onNodeWithText("万王之王是上帝的话语").assertExists()
        compose.onNodeWithText("正在解压离线经文 · 42%").assertDoesNotExist()
        compose.onNodeWithTag("bronzeAltar").assertExists()
        capture("light")
        host.pause().stop().destroy()
    }
}
