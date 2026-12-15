package com.kjvbible.reader.ui

import android.app.Application
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config

/** Uses the real database, Android resources and Compose screens. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "en")
class EditionLanguageTest {
    @get:Rule
    val compose = createComposeRule()
    private lateinit var vm: BibleViewModel

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        vm = BibleViewModel(app)
        val deadline = System.currentTimeMillis() + 20_000
        while (!vm.ready && vm.error == null && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        check(vm.error == null) { vm.error.orEmpty() }
        check(vm.ready) { "Library initialization timed out" }
        Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
            .setContent { BibleApp(vm) }
    }

    @Test
    fun pickerUsesBilingualHeadingsAndNativeNamesOnly() {
        compose.onNodeWithText("Bible / 圣经").assertExists()
        compose.onNodeWithTag("editionList")
            .performScrollToNode(hasText("Quran / 古兰经"))
        compose.onNodeWithText("Quran / 古兰经").assertExists()
        compose.onNodeWithText("القرآن الكريم").assertExists()
        compose.onNodeWithText("古兰经 · DeepSeek Flash 2").assertExists()
        compose.onNodeWithText("Quran · DS V4 Pro English").assertExists()
        compose.onNodeWithText("Public domain", substring = true).assertDoesNotExist()
        compose.onNodeWithText("公有领域", substring = true).assertDoesNotExist()
        compose.onNodeWithText("用户提供", substring = true).assertDoesNotExist()
        compose.onNodeWithText("The Opening").assertDoesNotExist()
    }

    @Test
    fun englishQuranUsesEnglishInterfaceAndNames() {
        selectEdition("quran_ds_en")
        compose.onAllNodesWithText("Read").assertCountEquals(2)
        compose.onAllNodesWithText("The Opening").assertCountEquals(1)
        compose.onNodeWithText("开端章").assertDoesNotExist()
        compose.onNodeWithText("القرآن الكريم").assertDoesNotExist()
        val verses = kotlinx.coroutines.runBlocking {
            com.kjvbible.reader.data.BibleRepository(
                ApplicationProvider.getApplicationContext(),
            ).chapter(8, 1001, 1)
        }
        assert(verses.size == 7)
        assert(verses.all { verse -> verse.text.none { it in '؀'..'ۿ' || it in '一'..'鿿' } })
    }

    @Test
    fun chineseQuranHasNoArabicChapterSubtitle() {
        selectEdition("quran_deepseek_zh")
        compose.onAllNodesWithText("阅读").assertCountEquals(2)
        compose.onNodeWithText("开端章").assertExists()
        compose.onAllNodesWithText("开端章").assertCountEquals(1)
        // No Arabic chapter subtitles are added under Chinese chapter names.
        compose.onNodeWithText("الفاتحة").assertDoesNotExist()
    }

    @Test
    fun arabicEditionChangesInterfaceAndBackToEnglishBible() {
        selectEdition("quran_ar")
        compose.onAllNodesWithText("قراءة").assertCountEquals(2)
        compose.onNodeWithText("The Opening").assertDoesNotExist()
        compose.onNodeWithText("开端章").assertDoesNotExist()
        compose.onNodeWithText("بحث").performClick()
        compose.onNodeWithText("ابحث في النص…").assertExists()

        compose.runOnIdle { vm.openPicker() }
        compose.onNodeWithText("اختيار النسخة").assertExists()
        compose.onNodeWithText("King James Version").performClick()
        compose.onAllNodesWithText("Read").assertCountEquals(2)
        compose.onNodeWithText("Genesis").assertExists()
        compose.onNodeWithText("قراءة").assertDoesNotExist()
    }

    @Test
    fun openingChapterWithFocusVerseScrollsToThatVerse() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openChapter(1, 1, 24) }
        val deadline = System.currentTimeMillis() + 20_000
        while (vm.reader?.primary?.getOrNull(23)?.verse != 24 && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.waitForIdle()
            Thread.sleep(20)
        }
        check(vm.reader?.primary?.getOrNull(23)?.verse == 24) { "Chapter did not load" }
        compose.waitForIdle()
        val focus = requireNotNull(vm.reader).primary[23]
        compose.onNodeWithText(focus.text, substring = true).assertExists()
        compose.onNodeWithText("In the beginning God created", substring = true).assertDoesNotExist()
    }

    private fun selectEdition(code: String) {
        compose.runOnIdle { vm.selectEdition(vm.editions.first { it.code == code }) }
        compose.waitForIdle()
    }
}
