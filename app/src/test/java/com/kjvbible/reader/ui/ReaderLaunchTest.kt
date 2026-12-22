package com.kjvbible.reader.ui

import android.content.Context
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTouchInput
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kjvbible.reader.MainActivity
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Exercise the actual manifest entry point, including the default ViewModel and bundled library. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "en")
class ReaderLaunchTest {
    @get:Rule val compose = createEmptyComposeRule()

    @Before
    fun resetLaunchPreferences() {
        val app = ApplicationProvider.getApplicationContext<Context>()
        app.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("reading_tools", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun waitForLibrary() {
        compose.waitUntil(20_000) {
            compose.onAllNodes(hasTestTag("editionList") or hasTestTag("bookList"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("editionCard-kjv").assertExists()
    }

    @Test
    fun freshInstallOpensLibrary() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForLibrary()
            compose.onNodeWithTag("selectedEditionGlow-kjv").assertDoesNotExist()
        }
    }

    @Test
    @Config(qualifiers = "zh-rCN-w390dp-h844dp-320dpi")
    fun coldRelaunchHighlightsLastChoiceWithoutOpeningIt() {
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForLibrary()
            compose.onNodeWithTag("editionCard-kjv").performTouchInput { click() }
            compose.onNodeWithText("Read").assertExists()
            it.moveToState(Lifecycle.State.CREATED)
            it.moveToState(Lifecycle.State.RESUMED)
            compose.onNodeWithText("Read").assertExists()
        }
        // A new activity and ViewModel read the saved preferences from the first launch.
        ActivityScenario.launch(MainActivity::class.java).use {
            waitForLibrary()
            compose.onNodeWithText("选择版本").assertExists()
            compose.onNodeWithText("万王之王是上帝的话语").assertExists()
            compose.onNodeWithTag("selectedEditionGlow-kjv").assertExists()
            compose.onNodeWithContentDescription("返回").assertDoesNotExist()
            compose.onNodeWithTag("editionCard-asv").performTouchInput { click() }
            compose.onNodeWithText("Read").assertExists()
        }
    }
}
