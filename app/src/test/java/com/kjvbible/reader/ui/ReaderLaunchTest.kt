package com.kjvbible.reader.ui

import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kjvbible.reader.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config

/** Exercise the actual manifest entry point, including the default ViewModel and bundled library. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "en")
class ReaderLaunchTest {
    @get:Rule val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun freshInstallOpensLibrary() {
        compose.waitUntil(20_000) {
            compose.onAllNodes(androidx.compose.ui.test.hasTestTag("editionList"))
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithTag("editionCard-kjv").assertExists()
    }
}
