package com.kjvbible.reader.ui

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.view.Window
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.assertIsNotDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipe
import androidx.compose.ui.test.swipeLeft
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.annotation.Config
import com.kjvbible.reader.ui.theme.ReadingFont

/** Uses the real database, Android resources and Compose screens. */
@RunWith(AndroidJUnit4::class)
@Config(sdk = [35], qualifiers = "en")
class EditionLanguageTest {
    // setUp creates the only host. The release manifest does not declare the debug test activity.
    @get:Rule
    val compose = createEmptyComposeRule()
    private lateinit var vm: BibleViewModel
    private lateinit var activity: ComponentActivity

    @Before
    fun setUp() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        app.getSharedPreferences("reader_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        app.getSharedPreferences("reading_tools", Context.MODE_PRIVATE).edit().clear().commit()
        app.deleteDatabase("downloaded_bibles.db")
        vm = BibleViewModel(app)
        val deadline = System.currentTimeMillis() + 20_000
        while (!vm.ready && vm.error == null && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            Thread.sleep(20)
        }
        check(vm.error == null) { vm.error.orEmpty() }
        check(vm.ready) { "Library initialization timed out" }
        activity = Robolectric.buildActivity(ComponentActivity::class.java).setup().get()
        activity.setContent { BibleApp(vm) }
    }

    private fun render(region: Rect?, window: Window = activity.window): Bitmap = compose.runOnIdle {
        val view = window.decorView
        val width = region?.width?.toInt() ?: view.width
        val height = region?.height?.toInt() ?: view.height
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also {
            val canvas = android.graphics.Canvas(it)
            if (region != null) canvas.translate(-region.left, -region.top)
            view.draw(canvas)
        }
    }

    private fun capture(name: String, region: Rect? = null, window: Window = activity.window) {
        val output = java.io.File("build/outputs/reading-previews").apply { mkdirs() }
        val image = render(region, window)
        java.io.File(output, name + ".png").outputStream().use {
            image.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    @Test
    @Config(qualifiers = "zh-rCN-w390dp-h844dp-night-320dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun startupMottoFadesWithoutMovingTheEditionList() {
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(64)
        compose.onNodeWithText("万王之王是上帝的话语").assertExists()
        val first = compose.onNodeWithTag("editionCard-kjv")
        val initial = first.getUnclippedBoundsInRoot()
        compose.onNodeWithTag("bronzeAltar").assertExists()
        val line = compose.onNodeWithText("万王之王是上帝的话语").fetchSemanticsNode().boundsInRoot
        val start = render(line)
        compose.mainClock.advanceTimeBy(720)
        assertFalse("Motto never faded in", start.sameAs(render(line)))
        capture("opening-picker")
        compose.mainClock.advanceTimeBy(3600)
        compose.onNodeWithText("万王之王是上帝的话语").assertDoesNotExist()
        compose.onNodeWithTag("bronzeAltar").assertDoesNotExist()
        assertEquals(initial, first.getUnclippedBoundsInRoot())
        compose.mainClock.autoAdvance = true
    }

    @Test
    @Config(qualifiers = "en-w390dp-h844dp-night-320dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun bindingAndChapterRespondBeforeNavigationAndOnlyNewBookmarksDrop() {
        compose.mainClock.autoAdvance = false
        compose.mainClock.advanceTimeBy(800)
        val cover = compose.onNodeWithTag("editionBadge-kjv", useUnmergedTree = true)
        val bounds = cover.fetchSemanticsNode().boundsInRoot
        val still = render(bounds)
        compose.onNodeWithText("King James Version").performClick()
        compose.mainClock.advanceTimeBy(112)
        assertEquals(Screen.Home, vm.screen)
        assertFalse(still.sameAs(render(bounds)))
        capture("binding-foil")
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText("Genesis").performClick()
        compose.mainClock.advanceTimeBy(600)
        val chapter = compose.onNodeWithTag("chapterNumber-1")
        val frame = chapter.fetchSemanticsNode().boundsInRoot
        val before = render(frame)
        chapter.performClick()
        compose.mainClock.advanceTimeBy(112)
        assertEquals(Screen.Reader(1, 1), vm.screen)
        assertFalse(before.sameAs(render(frame)))
        capture("chapter-foil")
        compose.mainClock.advanceTimeBy(640)
        waitUntil("Genesis did not load") { vm.reader?.chapter == 1 }
        val first = requireNotNull(vm.reader).primary.first()
        fun openMenu() {
            compose.mainClock.advanceTimeBy(100)
            compose.onNodeWithText(first.text).performClick()
            compose.mainClock.advanceTimeBy(300)
        }
        openMenu()
        compose.onNodeWithText("Bookmark").performClick()
        compose.mainClock.advanceTimeBy(64)
        waitUntil("Bookmark was not saved") { vm.reader?.bookmarked?.contains(1) == true }
        compose.mainClock.advanceTimeBy(600)
        val ribbon = compose.onNodeWithTag("bookmarkRibbon")
        ribbon.assertExists()
        capture("bookmark-ribbon")
        compose.mainClock.advanceTimeBy(1200)
        ribbon.assertDoesNotExist()
        openMenu()
        compose.onNodeWithText("Remove bookmark").performClick()
        compose.mainClock.advanceTimeBy(64)
        waitUntil("Bookmark was not removed") { vm.reader?.bookmarked?.contains(1) == false }
        compose.mainClock.advanceTimeBy(550)
        ribbon.assertDoesNotExist()
        compose.mainClock.autoAdvance = true
    }

    @Test
    fun englishPickerUsesSingleLanguageHeadingsAndNativeEditionNames() {
        compose.onNodeWithText("The King of kings is the Word of God").assertExists()
        compose.onNodeWithText("Choose edition").assertExists()
        compose.onNodeWithText("Bible").assertExists()
        compose.onNodeWithText("1769 · Public domain").assertExists()
        compose.onNodeWithTag("editionList").performScrollToNode(hasText("1919 · 公有领域"))
        compose.onNodeWithText("1919 · 公有领域").assertExists()
        compose.onNodeWithTag("editionList")
            .performScrollToNode(hasText("Quran"))
        compose.onNodeWithText("Quran").assertExists()
        compose.onNodeWithText("القرآن الكريم").assertExists()
        compose.onNodeWithTag("editionList").performScrollToNode(hasText("古兰经 · 中文直译稿"))
        compose.onNodeWithText("古兰经 · 中文直译稿").assertExists()
        compose.onNodeWithTag("editionList").performScrollToNode(hasText("古兰经 · DeepSeek Flash 2"))
        compose.onNodeWithText("古兰经 · DeepSeek Flash 2").assertExists()
        compose.onNodeWithTag("editionList")
            .performScrollToNode(hasText("Quran · DS V4 Pro English"))
        compose.onNodeWithText("Quran · DS V4 Pro English").assertExists()
        compose.onNodeWithText("用户提供", substring = true).assertDoesNotExist()
        compose.onNodeWithText("The Opening").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-420dpi")
    fun narrowBibleShelfKeepsLongTitlesReadableWhenManaging() {
        val before = editionBounds("asv")
        val layouts = mutableListOf<TextLayoutResult>()
        compose.onNodeWithTag("editionTitle-asv", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { getLayout ->
                assertTrue(getLayout(layouts))
            }
        val title = layouts.single()
        assertFalse(title.hasVisualOverflow)
        assertFalse(title.isLineEllipsized(title.lineCount - 1))
        compose.onNodeWithTag("manageEditions").performClick()
        assertEquals(before, editionBounds("asv"))
    }

    @Test
    @Config(qualifiers = "en-w1024dp-h768dp-160dpi")
    fun tabletShowsBothShelvesAtTheSameHeight() {
        assertAlignedShelves()
    }

    @Test
    @Config(qualifiers = "en-w900dp-h768dp-160dpi")
    fun decoratedShelvesStayAlignedNearHeaderBreakpoint() {
        assertAlignedShelves()
    }

    private fun assertAlignedShelves() {
        compose.onNodeWithTag("shelfColumns").assertExists()
        val bible = compose.onNodeWithTag("editionCard-kjv").getUnclippedBoundsInRoot()
        val quran = compose.onNodeWithTag("editionCard-quran_ar").getUnclippedBoundsInRoot()
        assertEquals(bible.top, quran.top)
        assertTrue(bible.right < quran.left)
    }

    @Test
    @Config(qualifiers = "en-notnight")
    fun shelfThemeSwitchPersistsAndCanReturnToSystem() {
        compose.onNodeWithContentDescription("Switch to dark theme").performClick()
        compose.onNodeWithContentDescription("Switch to light theme").assertExists()
        val repo = com.kjvbible.reader.data.BibleRepository(ApplicationProvider.getApplicationContext())
        try {
            assertEquals(true, repo.darkTheme)
            compose.onNodeWithTag("libraryTheme").performClick()
            compose.onNodeWithContentDescription("Switch to dark theme").assertExists()
            assertEquals(null, repo.darkTheme)
        } finally {
            repo.close()
        }
    }

    @Test
    @Config(qualifiers = "zh-rTW")
    fun pickerStartsInPhoneLanguageThenFollowsTheSelectedEditionLanguage() {
        compose.onNodeWithText("萬王之王是上帝的話語").assertExists()
        compose.onNodeWithText("選擇版本").assertExists()
        compose.onNodeWithText("聖經").assertExists()
        selectEdition("kjv")
        compose.onNodeWithText("Read").assertExists()
        compose.runOnIdle { vm.openPicker() }
        compose.onNodeWithText("Choose edition").assertExists()
        compose.onNodeWithText("The King of kings is the Word of God").assertDoesNotExist()
        compose.onNodeWithTag("bronzeAltar").assertDoesNotExist()
        compose.onNodeWithText("Bible").assertExists()
        compose.onNodeWithText("Manage editions").performClick()
        compose.onNodeWithText("Search editions or languages").assertExists()
        compose.onNodeWithTag("finishManagingEditions").performClick()
        selectEdition("quran_ar")
        compose.onNodeWithText("قراءة").assertExists()
        compose.runOnIdle { vm.openPicker() }
        compose.onNodeWithText("اختيار النسخة").assertExists()
        compose.onNodeWithText("الكتاب المقدس").assertExists()
    }

    @Test
    @Config(qualifiers = "ar")
    fun arabicPhoneUsesArabicPicker() {
        compose.onNodeWithText("ملك الملوك هو كلمة الله").assertExists()
        compose.onNodeWithText("اختيار النسخة").assertExists()
        compose.onNodeWithText("الكتاب المقدس").assertExists()
        compose.onNodeWithText("إدارة النسخ").assertExists()
    }

    @Test
    fun editionManagerHidesRestoresAndPersistsVisibleEditions() {
        compose.onNodeWithTag("manageEditions").performClick()
        compose.onNodeWithTag("editionVisibilityList")
            .performScrollToNode(hasTestTag("editionVisibility-asv"))
        compose.onNodeWithTag("editionVisibility-asv").performClick()
        compose.runOnIdle {
            assertTrue("asv" in vm.hiddenEditionCodes)
            val repo = com.kjvbible.reader.data.BibleRepository(ApplicationProvider.getApplicationContext())
            assertTrue("asv" in repo.hiddenEditionCodes)
            repo.close()
        }
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithText("American Standard Version").assertDoesNotExist()

        compose.onNodeWithTag("manageEditions").performClick()
        compose.onNodeWithText("Show all").performClick()
        compose.onNodeWithText("Done").performClick()
        compose.onNodeWithTag("editionList")
            .performScrollToNode(hasText("American Standard Version"))
        compose.onNodeWithText("American Standard Version").assertExists()
        compose.runOnIdle { assertTrue(vm.hiddenEditionCodes.isEmpty()) }
    }

    @Test
    @Config(qualifiers = "zh-rCN-w390dp-h960dp-420dpi")
    fun allCardsStayAlignedWhileEditingVisibility() {
        compose.onNodeWithText("选择版本").assertExists()
        compose.onNodeWithText("圣经").assertExists()
        compose.onNodeWithText("古兰经").assertExists()
        val codes = compose.runOnIdle { vm.visibleEditions.map { it.code } }
        val before = codes.associateWith(::editionBounds)
        compose.onNodeWithTag("manageEditions").performClick()
        assertEquals(before, codes.associateWith(::editionBounds))
        val asv = compose.onNodeWithTag("editionVisibility-asv")
        asv.assertIsOn().performClick()
        asv.assertIsOff()
        assertEquals(before, codes.associateWith(::editionBounds))
        asv.performClick()
        asv.assertIsOn()
        compose.onNodeWithTag("finishManagingEditions").performClick()
        assertEquals(before, codes.associateWith(::editionBounds))
    }

    @Test
    fun changeVersionReturnsToPickerRootAndOnlyManagementHasABackArrow() {
        selectEdition("kjv")
        compose.onNodeWithText("Change version / language").performTouchInput { click() }
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        compose.runOnIdle {
            assertEquals(Screen.Picker, vm.screen)
            assertFalse(vm.canGoBack)
            assertTrue(vm.canGoForward)
            activity.onBackPressedDispatcher.onBackPressed()
        }
        compose.onNodeWithTag("manageEditions").performTouchInput { click() }
        compose.onNodeWithContentDescription("Back").performTouchInput { click() }
        compose.onNodeWithTag("editionList").assertExists()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        compose.runOnIdle { assertFalse(vm.canGoBack) }
    }

    @Test
    fun managingFromHomeKeepsCurrentCardInPlaceAndBackReturnsToPicker() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openPicker() }
        val before = editionBounds("kjv")
        compose.onNodeWithTag("manageEditions").performClick()
        assertEquals(before, editionBounds("kjv"))
        compose.runOnIdle { activity.onBackPressedDispatcher.onBackPressed() }
        compose.onNodeWithTag("manageEditions").assertExists()
        assertEquals(before, editionBounds("kjv"))
        compose.runOnIdle { assertEquals(Screen.Picker, vm.screen) }
    }

    @Test
    fun previouslyHiddenEditionDoesNotDisplaceNextVisibleCardWhenManaging() {
        compose.runOnIdle { vm.setEditionVisible(vm.editions.first { it.code == "kjv" }, false) }
        val before = editionBounds("asv")
        compose.onNodeWithTag("manageEditions").performClick()
        assertEquals(before, editionBounds("asv"))
        compose.onNodeWithTag("finishManagingEditions").performClick()
        assertEquals(before, editionBounds("asv"))
    }

    @Test
    fun managementRoundTripPreservesScrolledQuranCardPosition() {
        compose.onNodeWithTag("editionList")
            .performScrollToNode(hasText("Quran · DS V4 Pro English"))
        val before = editionBounds("quran_ds_en")
        compose.onNodeWithTag("manageEditions").performClick()
        assertEquals(before, editionBounds("quran_ds_en"))
        compose.onNodeWithTag("editionManagerSearch").performTextInput("zzz-no-edition")
        compose.onNodeWithText("Nothing found.").assertExists()
        compose.onNodeWithContentDescription("Clear search").performClick()
        assertEquals(before, editionBounds("quran_ds_en"))
        compose.onNodeWithTag("finishManagingEditions").performClick()
        assertEquals(before, editionBounds("quran_ds_en"))
    }

    @Test
    fun editionManagerSearchesRemoteCatalogWithoutRegroupingInstalledEditions() {
        val before = editionBounds("kjv")
        compose.onNodeWithTag("manageEditions").performClick()
        compose.onNodeWithText("Shown editions").assertDoesNotExist()
        compose.onNodeWithText("Hidden editions").assertDoesNotExist()
        compose.onNodeWithTag("editionManagerSearch").performTextInput("French")
        compose.onNodeWithTag("editionVisibilityList")
            .performScrollToNode(hasTestTag("remoteEdition-fr_apee"))
        compose.onNodeWithTag("remoteEdition-fr_apee").assertExists()
        compose.onNodeWithText("Le Bible de I'Épée").assertExists()
        compose.onNodeWithTag("finishManagingEditions").performClick()
        assertEquals(before, editionBounds("kjv"))
        compose.onNodeWithTag("remoteEdition-fr_apee").assertDoesNotExist()
    }

    @Test
    fun currentAndLastVisibleEditionsCannotBeHidden() {
        selectEdition("kjv")
        compose.runOnIdle {
            val current = vm.editions.first { it.code == "kjv" }
            assertFalse(vm.canHideEdition(current))
            vm.editions.filterNot { it.id == current.id }.forEach { vm.setEditionVisible(it, false) }
            assertEquals(listOf(current), vm.visibleEditions)
            vm.setEditionVisible(current, false)
            assertTrue(vm.hiddenEditionCodes.none { it == current.code })
            vm.showAllEditions()
            vm.openPicker()
        }
        compose.onNodeWithTag("selectedEditionGlow-kjv").assertExists()
        compose.onNodeWithTag("manageEditions").performClick()
        compose.onNodeWithTag("editionVisibility-kjv").assertIsNotEnabled()
    }

    @Test
    fun englishQuranUsesEnglishInterfaceAndNames() {
        selectEdition("quran_ds_en")
        compose.onAllNodesWithText("Read").assertCountEquals(1)
        compose.onAllNodesWithText("Quran · DS V4 Pro English").assertCountEquals(1)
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
    fun englishLiteralDraftHasSeparateEnglishTitleAndChapterList() {
        selectEdition("quran_literal_en")
        compose.onNodeWithText("Quran · English Literal Draft").assertExists()
        compose.onNodeWithText("The Opening").assertExists()
        compose.onNodeWithText("Quran · DS V4 Pro English").assertDoesNotExist()
    }

    @Test
    fun chineseQuranHasNoArabicChapterSubtitle() {
        selectEdition("quran_deepseek_zh")
        compose.onAllNodesWithText("阅读").assertCountEquals(1)
        compose.onAllNodesWithText("古兰经 · DeepSeek Flash 2").assertCountEquals(1)
        compose.onNodeWithText("开端章").assertExists()
        compose.onAllNodesWithText("开端章").assertCountEquals(1)
        compose.onNodeWithTag("surahNumber-1", useUnmergedTree = true).assertExists()
        // No Arabic chapter subtitles are added under Chinese chapter names.
        compose.onNodeWithText("الفاتحة").assertDoesNotExist()
        compose.onNodeWithTag("bookList").performScrollToNode(hasText("阐释章"))
        compose.onNodeWithText("阐释章").assertExists()
        compose.onNodeWithText("奉绥来特章").assertDoesNotExist()
        compose.runOnIdle { vm.openChapter(1041, 1) }
        waitUntil("Surah 41 did not load") { vm.reader?.book?.id == 1041 }
        compose.onNodeWithText("第 41 章 · 阐释章").assertExists()
    }

    @Test
    fun homeReadingSettingsChangeAndPersistFontAndSize() {
        selectEdition("kjv")
        compose.onNodeWithContentDescription("Reading settings").performClick()
        compose.onNodeWithTag("readingFont-sans").performClick()
        compose.onNodeWithTag("readingFont-kai").performClick()
        compose.onNodeWithText("A+").performClick()
        compose.runOnIdle {
            assertEquals(ReadingFont.KAI, vm.readingFont)
            assertEquals(19, vm.fontSize)
            val repo = com.kjvbible.reader.data.BibleRepository(ApplicationProvider.getApplicationContext())
            assertEquals("kai", repo.fontFamily)
            assertEquals(19, repo.fontSize)
            repo.close()
        }
        compose.onNodeWithText("Close").performClick()
        compose.onNodeWithContentDescription("Reading settings").assertExists()
    }

    @Test
    fun chineseQuranPersonNamesUseChineseBibleEquivalents() {
        val names = ApplicationProvider.getApplicationContext<Application>().resources
            .getStringArray(com.kjvbible.reader.R.array.surah_names_chinese)
        assertEquals(114, names.size)
        assertEquals("暗兰的家属章", names[2])
        assertEquals("约拿章", names[9])
        assertEquals("约瑟章", names[11])
        assertEquals("亚伯拉罕章", names[13])
        assertEquals("马利亚章", names[18])
        assertEquals("示巴章", names[33])
        assertEquals("挪亚章", names[70])
        assertEquals("呼德章", names[10])
        assertEquals("鲁格曼章", names[30])
    }

    @Test
    fun arabicEditionChangesInterfaceAndBackToEnglishBible() {
        selectEdition("quran_ar")
        compose.onAllNodesWithText("قراءة").assertCountEquals(1)
        compose.onNodeWithText("The Opening").assertDoesNotExist()
        compose.onNodeWithText("开端章").assertDoesNotExist()
        compose.onNodeWithText("بحث").performClick()
        compose.onNodeWithText("ابحث في النص…").assertExists()

        compose.runOnIdle { vm.openPicker() }
        compose.onNodeWithText("اختيار النسخة").assertExists()
        compose.onNodeWithText("King James Version").performClick()
        compose.onAllNodesWithText("Read").assertCountEquals(1)
        compose.onAllNodesWithText("King James Version").assertCountEquals(1)
        compose.onNodeWithTag("bookList").performScrollToNode(hasText("Genesis"))
        compose.onNodeWithText("Genesis").assertExists()
        compose.onNodeWithText("قراءة").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w390dp-h844dp-night-320dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun mercySeatScrollsWithItsVerseAtChapterStartMiddleAndEnd() {
        selectEdition("cuv")
        val ornament = compose.onNodeWithTag("mercySeat")
        fun goTo(book: Int, chapter: Int, verse: Int) {
            compose.runOnIdle { vm.openChapter(book, chapter, verse) }
            waitUntil("Chapter failed to load") { vm.reader?.book?.id == book && vm.reader?.chapter == chapter }
            compose.waitForIdle()
            val reader = requireNotNull(vm.reader)
            val marked = reader.primary.single { it.hasMercySeatHeading() }
            assertEquals(verse, marked.verse)
            val index = readerTargetItemIndex(reader, verse)
            assertEquals(verse - 1, index)
            assertEquals(verse, readerVerseAtItemIndex(reader, index))
            val text = compose.onNodeWithText(marked.text, useUnmergedTree = true).getUnclippedBoundsInRoot()
            val heading = ornament.getUnclippedBoundsInRoot()
            assertTrue(heading.bottom <= text.top)
            val list = compose.onNodeWithTag("readerList").getUnclippedBoundsInRoot()
            assertTrue(heading.top >= list.top && text.bottom <= list.bottom)
        }

        goTo(2, 20, 1)
        capture("exodus-night")
        compose.onNodeWithTag("readerList").performScrollToIndex(5)
        ornament.assertDoesNotExist()
        goTo(5, 5, 6)
        capture("deuteronomy-night")
        compose.runOnIdle { vm.setDarkTheme(false) }
        goTo(66, 11, 19)
        capture("revelation-day")
        compose.runOnIdle { vm.setDarkTheme(true) }
        capture("revelation-night")
    }

    @Test
    @Config(qualifiers = "zh-rCN-w390dp-h844dp-night-320dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun incenseRisesAtTheStartOfEachPassageAndScrollsAway() {
        selectEdition("cuv")
        val altar = compose.onNodeWithTag("incenseAltar")
        val list = compose.onNodeWithTag("readerList")
        fun open(book: Int, chapter: Int, verse: Int) {
            compose.runOnIdle { vm.openChapter(book, chapter, verse) }
            waitUntil("Chapter did not open") {
                compose.mainClock.advanceTimeBy(32)
                vm.reader?.book?.id == book && vm.reader?.chapter == chapter
            }
            compose.mainClock.advanceTimeBy(600)
            compose.waitForIdle()
            val reader = requireNotNull(vm.reader)
            val first = reader.primary.single { it.hasIncenseAltarHeading() }
            assertEquals(verse, first.verse)
            assertEquals(verse - 1, readerTargetItemIndex(reader, verse))
            assertEquals(verse, readerVerseAtItemIndex(reader, verse - 1))
            val heading = altar.fetchSemanticsNode().boundsInRoot
            val text = compose.onNodeWithText(first.text, useUnmergedTree = true).fetchSemanticsNode().boundsInRoot
            assertTrue(heading.top >= list.fetchSemanticsNode().boundsInRoot.top && heading.bottom <= text.top)
            compose.onNodeWithTag("mercySeat").assertDoesNotExist()
            compose.onNodeWithTag("bronzeAltar").assertDoesNotExist()
            compose.onNodeWithText("万王之王是上帝的话语").assertDoesNotExist()
        }

        // Start the transition with a manual clock. The test auto-clock cancels infinite animations.
        compose.mainClock.autoAdvance = false
        open(2, 30, 1)
        compose.mainClock.advanceTimeBy(96)
        fun checkAltarOnPage() {
            val box = altar.fetchSemanticsNode().boundsInRoot
            // The space on both sides of the altar should match the page margin.
            val row = render(Rect(box.left, box.center.y, box.right, box.center.y + 1))
            val offset = (box.height * .42f).toInt()
            assertEquals(row.getPixel(0, 0), row.getPixel(row.width / 2 - offset, 0))
            assertEquals(row.getPixel(0, 0), row.getPixel(row.width / 2 + offset, 0))
            val plume = Rect(box.center.x - 65, box.top, box.center.x + 65, box.top + box.height * .36f)
            val metal = Rect(box.center.x - 42, box.top + box.height * .68f, box.center.x + 42, box.bottom)
            val still = render(metal)
            val before = render(plume)
            compose.mainClock.advanceTimeBy(920)
            assertFalse(before.sameAs(render(plume)))
            assertTrue(still.sameAs(render(metal)))
        }
        checkAltarOnPage()
        capture("incense-exodus")
        compose.mainClock.autoAdvance = true
        list.performScrollToIndex(5)
        altar.assertDoesNotExist()
        compose.mainClock.autoAdvance = false
        open(66, 8, 3)
        capture("incense-revelation-night")
        compose.runOnIdle { vm.setDarkTheme(false) }
        compose.mainClock.advanceTimeBy(640)
        compose.waitForIdle()
        checkAltarOnPage()
        capture("incense-revelation")
        compose.mainClock.autoAdvance = true
        list.performScrollToIndex(3)
        altar.assertIsNotDisplayed()
    }

    @Test
    @Config(qualifiers = "en-w390dp-h844dp-night-320dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun incenseStaysWithTheHighlightedVerseInParallelReading() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openChapter(66, 8, 3) }
        waitUntil("Revelation did not open") { vm.reader?.chapter == 8 }
        val third = requireNotNull(vm.reader).primary.single { it.verse == 3 }
        val track = vm.audioTracks(0).first()
        org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
            org.robolectric.shadows.util.DataSource.toDataSource(track.url),
            org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(900_000, 0),
        )
        compose.runOnIdle {
            vm.setCompare(vm.editions.single { it.code == "cuv" })
            vm.speakVerse(third)
        }
        waitUntil("Parallel playback did not start") {
            vm.speechState.value.playing && vm.reader?.secondary != null
        }
        compose.onNodeWithTag("incenseAltar").assertExists()
        compose.onNodeWithText(third.text).assertExists()
        val parallel = requireNotNull(vm.reader?.secondary).single { it.verse == 3 }
        compose.onNodeWithText(parallel.text).assertExists()
        assertTrue(isSpeechVerse(vm.speechState.value, 66, 8, 3))
        compose.onNodeWithTag("verseLight").assertExists()
        capture("reading-light")
        compose.runOnIdle { vm.stopSpeech() }
        waitUntil("Playback did not stop") { !vm.speechState.value.playing }
        compose.onNodeWithTag("verseLight").assertDoesNotExist()
    }

    @Test
    fun comparisonAndPlaybackShareOneHeadingAtTheEndOfRevelation() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openChapter(66, 11, 19) }
        waitUntil("Revelation 11 did not load") { vm.reader?.chapter == 11 }
        val last = requireNotNull(vm.reader).primary.last()
        val track = vm.audioTracks(0).first()
        org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
            org.robolectric.shadows.util.DataSource.toDataSource(track.url),
            org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(900_000, 0),
        )
        compose.runOnIdle {
            vm.setCompare(vm.editions.single { it.code == "cuv" })
            vm.speakVerse(last)
        }
        waitUntil("Playing the last verse with a translation") {
            vm.speechState.value.playing && vm.reader?.secondary != null
        }
        compose.onNodeWithTag("mercySeat").assertExists()
        compose.onNodeWithText(last.text).assertExists()
        compose.onNodeWithText("现出他的约柜", substring = true).assertExists()
        val state = vm.speechState.value
        assertTrue(isSpeechVerse(state, 66, 11, 19))
        assertFalse(isSpeechVerse(state, 66, 11, 18))
        compose.runOnIdle { vm.stopSpeech() }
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

    @Test
    @Config(qualifiers = "zh-rCN-w390dp-h844dp-night-320dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun chineseParallelViewCanBeClosedOnAPhone() {
        selectEdition("cuv")
        compose.runOnIdle { vm.openChapter(43, 3, 16) }
        waitUntil("John 3 did not load") { vm.reader?.chapter == 3 }
        compose.onNodeWithContentDescription("双语对照").performClick()
        compose.onNodeWithText("King James Version").performScrollTo().performClick()
        waitUntil("KJV did not load") { vm.reader?.secondary?.isNotEmpty() == true }
        compose.waitForIdle()
        val other = requireNotNull(vm.reader?.secondary).single { it.verse == 16 }
        compose.onNodeWithText(other.text, substring = true).assertExists()
        capture("parallel")
        compose.onNodeWithContentDescription("关闭对照").performClick()
        compose.onNodeWithText(other.text, substring = true).assertDoesNotExist()
        compose.onNodeWithText("神爱世人", substring = true).assertExists()
        capture("single")
    }

    @Test
    fun parallelButtonAndCloseKeepTheFocusedPassage() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openChapter(43, 3, 16) }
        waitUntil("John 3 did not load") { vm.reader?.chapter == 3 }
        val primary = requireNotNull(vm.reader).primary.single { it.verse == 16 }
        compose.onNodeWithText(primary.text, substring = true).assertExists()
        compose.onNodeWithContentDescription("Single edition").assertDoesNotExist()
        compose.onNodeWithContentDescription("Parallel texts").performClick()
        val chinese = vm.editions.single { it.code == "cuv" }
        compose.onNodeWithText(chinese.displayName).performScrollTo().performClick()
        compose.runOnIdle { assertEquals(chinese.code, vm.reader?.comparison?.code) }
        waitUntil("Parallel verses did not load") { vm.reader?.secondary?.isNotEmpty() == true }
        val alt = requireNotNull(vm.reader?.secondary).single { it.verse == 16 }
        compose.onNodeWithText(alt.text, substring = true).assertExists()
        compose.onNodeWithContentDescription("Single edition").performClick()
        compose.onNodeWithText(alt.text, substring = true).assertDoesNotExist()
        compose.onNodeWithText(primary.text, substring = true).assertExists()
        compose.runOnIdle {
            assertEquals(null, vm.reader?.comparison)
            assertEquals(null, vm.reader?.secondary)
            assertEquals(0, vm.tools.order(requireNotNull(vm.activeEdition)))
        }
    }

    @Test
    fun languageOverrideAndCompanionAreIndependent() {
        selectEdition("quran_deepseek_zh")
        compose.runOnIdle {
            vm.tools.language("en")
            vm.setCompare(vm.editions.single { it.code == "quran_ar" })
            vm.openChapter(1002, 1, 255)
        }
        waitUntil("Al-Baqarah did not load") { vm.reader?.secondary?.isNotEmpty() == true }
        compose.onNodeWithContentDescription("Reading tools").assertExists()
        compose.onNodeWithContentDescription("Single edition").performClick()
        compose.runOnIdle {
            assertEquals("en", vm.tools.locale)
            assertEquals(null, vm.reader?.secondary)
            assertEquals("quran_deepseek_zh", vm.activeEdition?.code)
        }
    }

    @Test
    fun closingParallelWhileListeningKeepsRecordingPlaying() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openChapter(43, 3, 16) }
        waitUntil("John 3 did not load") { vm.reader?.chapter == 3 }
        val track = vm.audioTracks(0).first()
        val target = requireNotNull(vm.reader).primary.single { it.verse == 16 }
        org.robolectric.shadows.ShadowMediaPlayer.addMediaInfo(
            org.robolectric.shadows.util.DataSource.toDataSource(track.url),
            org.robolectric.shadows.ShadowMediaPlayer.MediaInfo(900_000, 0),
        )
        compose.runOnIdle {
            vm.setCompare(vm.editions.single { it.code == "cuv" })
            vm.speakVerse(target)
        }
        waitUntil("Recording did not start") { vm.speechState.value.playing && vm.reader?.secondary != null }
        val before = vm.speechState.value
        assertTrue(before.remote)
        assertEquals(16, before.verse)
        compose.onNodeWithContentDescription("Single edition").performClick()
        compose.runOnIdle {
            assertNull(vm.reader?.comparison)
            val now = vm.speechState.value
            assertTrue(now.playing && now.remote)
            assertEquals(before.verse, now.verse)
            vm.speakChapter()
        }
        waitUntil("Recording did not pause") { vm.speechState.value.paused }
        compose.onNodeWithTag("verseLight").assertExists()
        compose.runOnIdle {
            val heard = requireNotNull(vm.tools.listening(requireNotNull(vm.activeEdition)))
            assertEquals(track.url, heard.url)
            assertTrue(heard.ms >= requireNotNull(track.verseStartMs[15]))
            vm.stopSpeech()
        }
    }

    @Test
    fun recordingScopesAndToolSettingsFollowEdition() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openChapter(43, 3, 16) }
        waitUntil("John 3 did not load") { vm.reader?.chapter == 3 }
        compose.runOnIdle {
            assertEquals(1, vm.audioTracks(0).size)
            assertEquals(21, vm.audioTracks(1).size)
            assertEquals(1189, vm.audioTracks(2).size)
            vm.speed(1.25f)
            vm.sleep(15)
            assertEquals(15, vm.sleepMinutes)
            vm.sleep(0)
            assertEquals(0, vm.sleepMinutes)
            vm.selectAudioMode(AudioPlaybackMode.DEVICE)
            assertTrue(vm.audioTracks(0).isEmpty())
        }
        selectEdition("quran_ar")
        compose.runOnIdle {
            assertEquals(114, vm.audioTracks(2).size)
            assertEquals(1.25f, vm.tools.speed, .001f)
        }
        selectEdition("asv")
        compose.runOnIdle {
            assertEquals(AudioPlaybackMode.ASV, vm.audioMode)
            assertEquals(1189, vm.audioTracks(2).size)
            vm.selectAudioMode(AudioPlaybackMode.DEVICE)
            assertTrue(vm.audioTracks(2).isEmpty())
        }
        selectEdition("ylt")
        compose.runOnIdle {
            assertEquals(AudioPlaybackMode.YLT, vm.audioMode)
            assertEquals(1189, vm.audioTracks(2).size)
        }
        selectEdition("asv")
        compose.runOnIdle { assertEquals(AudioPlaybackMode.DEVICE, vm.audioMode) }
    }

    @Test
    fun translationVoicesAvailableOnFirstOpenWithoutDiscovery() {
        selectEdition("quran_deepseek_zh")
        compose.runOnIdle {
            assertTrue(!vm.tools.discovery)
            assertEquals(5, vm.availableVoices.size)
            assertTrue(!vm.checkingVoices("quran_deepseek_zh"))
            vm.selectAudioMode(AudioPlaybackMode.ZH_UNCLEFU)
            assertEquals(114, vm.audioTracks(2).size)
            assertTrue(vm.audioTracks(2).first().url.contains("quran-audio-zh-r7/quran-zh_unclefu"))
        }
        selectEdition("quran_literal_zh")
        compose.runOnIdle {
            assertEquals(AudioPlaybackMode.DEVICE, vm.audioMode)
            vm.selectAudioMode(AudioPlaybackMode.ZH_UNCLEFU)
            assertEquals(AudioPlaybackMode.DEVICE, vm.audioMode)
            assertTrue(vm.audioTracks(2).isEmpty())
        }
        selectEdition("quran_literal_en")
        compose.runOnIdle {
            assertEquals(AudioPlaybackMode.DEVICE, vm.audioMode)
            vm.selectAudioMode(AudioPlaybackMode.EN_RYAN)
            assertEquals(AudioPlaybackMode.DEVICE, vm.audioMode)
            assertTrue(vm.audioTracks(2).isEmpty())
        }
        selectEdition("quran_ds_en")
        compose.runOnIdle {
            for (voice in listOf(AudioPlaybackMode.EN_AIDEN, AudioPlaybackMode.EN_RYAN, AudioPlaybackMode.EN_SERENA)) {
                vm.selectAudioMode(voice)
                assertEquals(114, vm.audioTracks(2).size)
                assertTrue(vm.audioTracks(2).first().url.contains(voice.id))
            }
        }
        selectEdition("quran_deepseek_zh")
        compose.runOnIdle { assertEquals(AudioPlaybackMode.ZH_UNCLEFU, vm.audioMode) }
    }

    @Test
    fun studyAndPlanUseTheCurrentChapter() {
        selectEdition("kjv")
        compose.runOnIdle {
            vm.tools.plan("kjv", Plan(java.time.LocalDate.now().toEpochDay(), 365))
            vm.openChapter(2, 26)
        }
        waitUntil("Exodus did not load") { vm.reader?.chapter == 26 }
        compose.onNodeWithContentDescription("Reading tools").performClick()
        compose.onNodeWithText("Mark as read").performScrollTo().performClick()
        compose.runOnIdle { assertTrue("2:26" in vm.tools.read("kjv")) }
        compose.onNodeWithText("Study guide").performScrollTo().performClick()
        compose.onNodeWithText("Tabernacle").performScrollTo().performClick()
        compose.onNodeWithText("1   Ark of the Covenant").performClick()
        waitUntil("Study link did not open") { vm.reader?.chapter == 40 }
        compose.runOnIdle { assertEquals(Screen.Reader(2,40,3), vm.screen) }
    }

    @Test
    fun readerControlsCollapseAndRestoreWithScrollDirection() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openChapter(19, 119) }
        waitUntil("Psalm 119 did not load") { vm.reader?.chapter == 119 && vm.reader?.primary?.isNotEmpty() == true }
        compose.onNodeWithText("Psalms 119").assertExists()
        compose.onNodeWithContentDescription("Parallel texts").assertExists()
        compose.onNodeWithContentDescription("Back").assertExists()
        val expandedBounds = compose.onNodeWithTag("readerTopBar").getUnclippedBoundsInRoot()
        val expandedHeight = expandedBounds.bottom - expandedBounds.top

        compose.onNodeWithTag("readerList").performScrollToIndex(20)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Parallel texts").assertDoesNotExist()
        compose.onNodeWithContentDescription("Back").assertDoesNotExist()
        val collapsedBounds = compose.onNodeWithTag("readerTopBar").getUnclippedBoundsInRoot()
        val collapsedHeight = collapsedBounds.bottom - collapsedBounds.top
        assertTrue("Top bar should shrink while scrolling", collapsedHeight < expandedHeight)

        compose.onNodeWithTag("readerList").performScrollToIndex(0)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Parallel texts").assertExists()
        compose.onNodeWithContentDescription("Back").assertExists()
        val restoredBounds = compose.onNodeWithTag("readerTopBar").getUnclippedBoundsInRoot()
        assertTrue(restoredBounds.bottom - restoredBounds.top > collapsedHeight)
    }

    @Test
    @Config(qualifiers = "en-w390dp-h844dp-night-320dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun verseSelectionNotesAndChapterIndicators() {
        selectEdition("kjv")
        compose.onNodeWithText("Genesis").performClick()
        compose.onNodeWithTag("chapterNumber-1").performClick()
        waitUntil("Genesis did not load") { vm.reader?.chapter == 1 }
        val verses = requireNotNull(vm.reader).primary
        fun tag(name: String) = compose.onNodeWithTag(name)
        fun back() = compose.runOnIdle { activity.onBackPressedDispatcher.onBackPressed() }
        tag("verse-1").performTouchInput { longClick() }
        tag("quickMark").assertExists()
        tag("verse-3").performClick()
        tag("verse-2").performClick()
        capture("multi-select")
        tag("quickColor-2").performClick()
        compose.runOnIdle {
            assertEquals(listOf(2, 0, 2), verses.take(3).map { vm.tools.color("kjv", it) })
            vm.saveNote(verses.first(), "First day of creation")
        }
        waitUntil("Note missing") { vm.bookmarkFor(1, 1, 1)?.note != null }
        assertFalse(requireNotNull(vm.bookmarkFor(1, 1, 1)).bookmarked)
        tag("verse-1").performTouchInput { longClick() }
        tag("pickEach").performClick()
        tag("verse-3").performClick()
        tag("savePicked").performClick()
        waitUntil("Bookmarks missing") { vm.reader?.bookmarked == setOf(1, 3) }
        compose.runOnIdle { vm.toggleBookmark(verses.first()) }
        waitUntil("Bookmark not removed") { vm.reader?.bookmarked == setOf(3) }
        tag("notesColumn").assertDoesNotExist()
        tag("notesToggle").performClick()
        tag("notesColumn").assertExists()
        compose.onNodeWithText("First day of creation").assertExists()
        compose.onNodeWithText(verses.first().text).assertExists()
        capture("notes-side")
        tag("noteJump-1").performClick()
        tag("noteEdit-1").assertExists()
        back()
        tag("notesColumn").assertDoesNotExist()
        tag("readerList").assertExists()
        back()
        compose.onNodeWithTag("chapterBookmark-1", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("chapterNote-1", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("chapterMark-1", useUnmergedTree = true).assertExists()
        compose.onNodeWithTag("chapterNote-2", useUnmergedTree = true).assertDoesNotExist()
        capture("chapter-annotations")
    }

    @Test
    fun verseSelectionNoteEditorOpensFromSideColumn() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openChapter(1, 1) }
        waitUntil("Genesis did not load") { vm.reader?.chapter == 1 }
        compose.runOnIdle { vm.saveNote(requireNotNull(vm.reader).primary.first(), "Creation") }
        waitUntil("Note missing") { vm.bookmarkFor(1, 1, 1)?.note != null }
        compose.onNodeWithTag("notesToggle").performClick()
        compose.onNodeWithTag("noteEdit-1").performClick()
        compose.onNodeWithText("Cancel").performClick()
        compose.onNodeWithText("Creation").assertExists()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h800dp-night-320dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun verseSelectionChineseReaderAndArabicChapterAreIndependent() {
        selectEdition("cuv")
        compose.runOnIdle { vm.openChapter(1, 1) }
        waitUntil("Chinese text missing") { vm.reader?.chapter == 1 }
        val rows = requireNotNull(vm.reader).primary
        compose.runOnIdle { vm.saveNote(rows[2], "留意这里的「光」，再读第 4 节。") }
        waitUntil("Chinese note missing") { vm.bookmarkFor(1, 1, 3)?.note != null }
        compose.onNodeWithTag("verse-3").performTouchInput { longClick() }
        compose.onNodeWithTag("verse-1").performClick()
        compose.onNodeWithTag("verse-2").performClick()
        capture("multi-select-zh")
        compose.onNodeWithTag("quickColor-1").performClick()
        compose.onNodeWithTag("notesToggle").performClick()
        capture("notes-side-zh")
        compose.onNodeWithTag("notesToggle").performClick()
        compose.runOnIdle { vm.back() }
        compose.waitForIdle()
        capture("chapter-annotations-zh")
        selectEdition("quran_ar")
        compose.runOnIdle { vm.openChapter(1001, 1) }
        waitUntil("Arabic text missing") { vm.reader?.book?.id == 1001 }
        compose.onNodeWithTag("notesToggle").assertDoesNotExist()
        compose.onNodeWithTag("verse-1").performTouchInput { longClick() }
        compose.onNodeWithTag("verse-2").performClick()
        compose.onNodeWithTag("quickColor-3").performClick()
        compose.runOnIdle {
            assertEquals(listOf(1, 0, 1), rows.take(3).map { vm.tools.color("cuv", it) })
            assertEquals(listOf(3, 3), requireNotNull(vm.reader).primary.take(2).map { vm.tools.color("quran_ar", it) })
        }
    }

    @Test
    fun longPressHorizontalSwipeChangesChapterInBothDirections() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openChapter(1, 2) }
        waitUntil("Genesis 2 did not load") { vm.reader?.book?.id == 1 && vm.reader?.chapter == 2 }

        compose.onNodeWithTag("readerList").performTouchInput {
            down(center)
            advanceEventTime(700)
            moveTo(Offset(center.x - 180f, center.y))
            up()
        }
        waitUntil("Long-press left swipe did not open the next chapter") {
            vm.screen == Screen.Reader(1, 3) && vm.reader?.chapter == 3
        }
        compose.waitForIdle()

        compose.onNodeWithTag("readerList").performTouchInput {
            down(center)
            advanceEventTime(700)
            moveTo(Offset(center.x + 180f, center.y))
            up()
        }
        waitUntil("Long-press right swipe did not return to the previous chapter") {
            vm.screen == Screen.Reader(1, 2) && vm.reader?.chapter == 2
        }
    }

    @Test
    fun backFromBibleReaderReturnsToThatBooksChapterChooser() {
        selectEdition("kjv")
        compose.runOnIdle {
            assertEquals(true, vm.canGoBack)
            vm.back()
            assertEquals(Screen.Picker, vm.screen)
            vm.selectEdition(vm.editions.first { it.code == "kjv" })
            assertEquals(Screen.Home, vm.screen)
            vm.openPicker()
            assertEquals(Screen.Picker, vm.screen)
            assertFalse(vm.canGoBack)
            vm.forward()
            assertEquals(Screen.Home, vm.screen)
            vm.openBook(1)
            assertEquals(Screen.Chapters(1), vm.screen)
            vm.back()
            assertEquals(Screen.Home, vm.screen)
            vm.openBook(1)
            vm.openChapter(1, 2)
            assertEquals(Screen.Reader(1, 2), vm.screen)
            vm.followSpeechChapter(1, 3, 5)
            assertEquals(Screen.Reader(1, 3, 5), vm.screen)
            vm.back()
            assertEquals(Screen.Chapters(1), vm.screen)
            assertEquals(true, vm.canGoBack)
        }
    }

    @Test
    fun forwardNavigationRestoresTheWholePathAfterBackingToThePicker() {
        selectEdition("kjv")
        compose.runOnIdle {
            vm.openBook(1)
            vm.openChapter(1, 2, 5)
            vm.back()
            vm.back()
            vm.back()
            assertEquals(Screen.Picker, vm.screen)
            assertFalse(vm.canGoBack)
            assertTrue(vm.canGoForward)

            vm.forward()
            assertEquals(Screen.Home, vm.screen)
            vm.forward()
            assertEquals(Screen.Chapters(1), vm.screen)
            vm.forward()
            assertEquals(Screen.Reader(1, 2, 5), vm.screen)
            assertFalse(vm.canGoForward)
            assertEquals(NavigationMotion.FORWARD, vm.navigationMotion)

            vm.back()
            assertEquals(Screen.Chapters(1), vm.screen)
            assertEquals(NavigationMotion.BACK, vm.navigationMotion)
            vm.openChapter(1, 3)
            assertFalse(vm.canGoForward)
        }
    }

    @Test
    @Config(qualifiers = "en-w390dp-h844dp-notnight-320dpi")
    fun themeTapAfterBackWorksAndKeepsForwardHistory() {
        compose.onNodeWithTag("editionCard-kjv").performTouchInput { click() }
        compose.runOnIdle {
            assertEquals(Screen.Home, vm.screen)
            activity.onBackPressedDispatcher.onBackPressed()
        }
        compose.runOnIdle {
            assertEquals(Screen.Picker, vm.screen)
            assertTrue(vm.canGoForward)
        }

        // A semantics click bypasses hit testing and would miss an overlay intercepting the tap.
        compose.onNodeWithTag("libraryTheme").performTouchInput { click() }
        compose.runOnIdle { assertEquals(true, vm.darkTheme) }
        compose.onNodeWithContentDescription("Switch to light theme").performTouchInput { click() }
        compose.runOnIdle {
            assertNull(vm.darkTheme)
            assertTrue(vm.canGoForward)
        }
        compose.onNodeWithTag("navigationRoot").performTouchInput {
            swipeLeft(startX = right - 8f, endX = right - 220f, durationMillis = 250)
        }
        compose.runOnIdle { assertEquals(Screen.Home, vm.screen) }
    }

    @Test
    @Config(qualifiers = "zh-rCN-w360dp-h640dp-night-320dpi")
    fun rightEdgeStillScrollsAfterBackInDarkMode() {
        selectEdition("cuv")
        compose.runOnIdle { vm.back() }
        compose.onNodeWithTag("libraryTheme").performTouchInput { click() }
        compose.runOnIdle { assertEquals(false, vm.darkTheme) }

        val root = compose.onNodeWithTag("navigationRoot")
        root.performTouchInput {
            swipeLeft(startX = center.x, endX = 20f, durationMillis = 250)
            swipeLeft(startX = right - 8f, endX = right - 70f, durationMillis = 250)
        }
        compose.runOnIdle { assertEquals(Screen.Picker, vm.screen) }

        val card = compose.onNodeWithTag("editionCard-asv")
        val before = card.getUnclippedBoundsInRoot().top
        root.performTouchInput {
            swipe(Offset(right - 8f, center.y + 120f), Offset(right - 8f, center.y - 120f), 600)
        }
        assertTrue(card.getUnclippedBoundsInRoot().top < before)
        compose.runOnIdle {
            assertEquals(Screen.Picker, vm.screen)
            assertTrue(vm.canGoForward)
        }
    }

    @Test
    fun toolsTapAfterBackFromChaptersStillOpensMenu() {
        selectEdition("kjv")
        compose.runOnIdle { vm.openBook(1) }
        compose.runOnIdle { vm.back() }
        compose.runOnIdle {
            assertEquals(Screen.Home, vm.screen)
            assertTrue(vm.canGoForward)
        }
        compose.onNodeWithContentDescription("Reading tools").performTouchInput { click() }
        compose.onNodeWithText("Listening settings").assertExists()
    }

    @Test
    fun rightEdgeLeftSwipeAdvancesFromPickerToHome() {
        selectEdition("kjv")
        compose.runOnIdle {
            vm.openBook(1)
            vm.openChapter(1, 2, 5)
            vm.back()
            vm.back()
            vm.back()
            assertEquals(Screen.Picker, vm.screen)
        }
        compose.onNodeWithTag("navigationRoot").performTouchInput {
            swipeLeft(startX = right - 8f, endX = right - 180f, durationMillis = 250)
        }
        waitUntil("The right-edge gesture did not navigate forward") { vm.screen == Screen.Home }
        compose.runOnIdle {
            assertEquals(NavigationMotion.FORWARD, vm.navigationMotion)
            assertTrue(vm.canGoForward)
        }
    }

    @Test
    @Config(qualifiers = "zh-rCN-w390dp-h844dp-night-480dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun lampstandIsCenteredAndKeepsItsFootprintAcrossThemes() {
        // Take control before the lamps enter composition, or the test clock skips infinite animations.
        compose.mainClock.autoAdvance = false
        selectEdition("cuv")
        compose.mainClock.advanceTimeBy(1200)
        val description = activity.getString(com.kjvbible.reader.R.string.olive_lampstand)
        fun bounds() = compose.onNodeWithContentDescription(description, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val lamp = bounds()
        val list = compose.onNodeWithTag("bookList").getUnclippedBoundsInRoot()
        assertEquals(96f, lamp.width.value, .5f)
        assertEquals(96f, lamp.height.value, .5f)
        assertEquals((list.left + list.right).value, (lamp.left + lamp.right).value, 1f)
        assertTrue(lamp.bottom < compose.onNodeWithTag("bookNumber-1", useUnmergedTree = true)
            .getUnclippedBoundsInRoot().top)
        val area = compose.onNodeWithContentDescription(description, useUnmergedTree = true)
            .fetchSemanticsNode().boundsInRoot
        val bough = Rect(list.left.value * 3f + 8f, area.top, list.left.value * 3f + 102f, area.bottom)
        val branch = render(bough)
        val first = render(area)
        compose.mainClock.advanceTimeBy(352)
        assertFalse("Olive branch is still", branch.sameAs(render(bough)))
        val second = render(area)
        fun unchanged(x: Int, y: Int, width: Int, height: Int) =
            Bitmap.createBitmap(first, x, y, width, height)
                .sameAs(Bitmap.createBitmap(second, x, y, width, height))

        // Check each flame above the rim, then the entire stand below the halos.
        val width = first.width / 10
        for (i in -3..3) {
            val x = first.width / 2 + i * (first.width / 8) - width / 2
            assertFalse("Flame $i is still", unchanged(x, 0, width, first.height / 6))
        }
        assertFalse("Gold wall is still", unchanged(0, 0, first.width / 18, first.height / 5))
        val y = first.height / 4
        assertTrue("Lampstand moved", unchanged(0, y, first.width, first.height - y))
        assertEquals(lamp, bounds())
        compose.mainClock.autoAdvance = true
        capture("lampstand-night")
        capture("lampstand-header", compose.onNodeWithContentDescription(description)
            .fetchSemanticsNode().boundsInRoot)
        compose.runOnIdle { vm.setDarkTheme(false) }
        assertEquals(lamp, bounds())
        capture("lampstand-day")
    }

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-320dpi")
    fun oliveTreesScrollWithTheBibleBooksAndLeaveTheListClear() {
        val description = "A golden lampstand with seven lamps between two olive trees"
        selectEdition("kjv")
        val emblem = compose.onNodeWithContentDescription(description, useUnmergedTree = true)
            .getUnclippedBoundsInRoot()
        val list = compose.onNodeWithTag("bookList").getUnclippedBoundsInRoot()
        val tips = compose.onNodeWithTag("oliveTips")
        val firstBook = compose.onNodeWithTag("bookNumber-1", useUnmergedTree = true)
        val initialTips = tips.getUnclippedBoundsInRoot()
        val initialBook = firstBook.getUnclippedBoundsInRoot()
        // The original 12 dp leaf margin sits inside a second 12 dp of cloth.
        assertEquals(12f, (initialTips.left - list.left).value, .5f)
        assertEquals(12f, (initialBook.left - initialTips.left).value, .5f)
        assertTrue(emblem.left > list.left && emblem.right < list.right)
        assertEquals((list.left + list.right).value, (emblem.left + emblem.right).value, 1f)
        compose.onNodeWithText("Bible · 66 books").assertExists()
        compose.onNodeWithTag("bookList").performScrollToIndex(1)
        val shift = initialTips.top - tips.getUnclippedBoundsInRoot().top
        assertTrue(shift.value > 0f)
        assertEquals(shift.value, (initialBook.top - firstBook.getUnclippedBoundsInRoot().top).value, .5f)
        compose.onNodeWithTag("bookList").performScrollToIndex(20)
        compose.onNodeWithContentDescription(description, useUnmergedTree = true).assertDoesNotExist()
        tips.assertDoesNotExist()
        compose.onNodeWithTag("bookList").performScrollToIndex(0)
        assertEquals(initialTips, tips.getUnclippedBoundsInRoot())
        compose.runOnIdle { vm.openPicker() }
        selectEdition("quran_ds_en")
        compose.onNodeWithText("The Opening").assertExists()
        compose.onNodeWithContentDescription(description, useUnmergedTree = true).assertDoesNotExist()
        tips.assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w390dp-h844dp-night-320dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun newJerusalemOpensFromTheRevelationGallery() {
        selectEdition("cuv")
        compose.runOnIdle { vm.openBook(66) }
        val title = "新耶路撒冷"
        compose.onNodeWithTag("chapterList").performScrollToNode(hasText(title))
        compose.waitUntil(10_000) {
            compose.onAllNodesWithContentDescription(title, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        compose.onNodeWithText("第 21-22 章", useUnmergedTree = true).assertExists()
        capture("new-jerusalem-gallery")
        compose.onNodeWithText(title).performClick()
        val close = activity.getString(com.kjvbible.reader.R.string.close)
        compose.onNodeWithContentDescription(close).assertExists()
        compose.onAllNodesWithContentDescription(title, useUnmergedTree = true).assertCountEquals(2)
        val dialog = requireNotNull(org.robolectric.shadows.ShadowDialog.getLatestDialog())
        capture("new-jerusalem-viewer", window = requireNotNull(dialog.window))
        compose.onNodeWithContentDescription(close).performClick()
        compose.onNodeWithContentDescription(close).assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "zh-rCN-w390dp-h844dp-night-320dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun chapterOrnamentsStayBelowTheCountAcrossThemes() {
        selectEdition("cuv")
        val description = activity.getString(com.kjvbible.reader.R.string.chapter_ornaments)
        val ornaments = compose.onNodeWithContentDescription(description)
        ornaments.assertDoesNotExist()
        compose.runOnIdle { vm.openBook(1) }
        val bounds = ornaments.getUnclippedBoundsInRoot()
        val banner = compose.onNodeWithTag("chapterBanner").getUnclippedBoundsInRoot()
        assertEquals((banner.left + banner.right).value, (bounds.left + bounds.right).value, 1f)
        val title = compose.onNodeWithText("创世记").getUnclippedBoundsInRoot()
        val count = compose.onNodeWithText("50 章").getUnclippedBoundsInRoot()
        assertTrue(title.top > banner.top && title.bottom <= count.top)
        assertTrue(count.bottom <= bounds.top && bounds.bottom < banner.bottom)
        compose.onNodeWithTag("incenseAltar").assertDoesNotExist()
        capture("ornaments-night")
        compose.runOnIdle { vm.setDarkTheme(false) }
        assertEquals(bounds, ornaments.getUnclippedBoundsInRoot())
        capture("ornaments-day")
    }

    @Test
    @Config(qualifiers = "en-w340dp-h780dp-night-480dpi")
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun chapterFlamesAndSmokeMoveWhileTheTableStaysStill() {
        selectEdition("kjv")
        compose.onNodeWithTag("bookList").performScrollToNode(hasText("Deuteronomy"))
        compose.mainClock.autoAdvance = false
        compose.onNodeWithText("Deuteronomy").performClick()
        val description = activity.getString(com.kjvbible.reader.R.string.chapter_ornaments)
        // Both pages contain the book title while the navigation transition is in progress.
        compose.waitUntil(10_000) {
            compose.mainClock.advanceTimeBy(64)
            compose.onAllNodesWithContentDescription(description).fetchSemanticsNodes().isNotEmpty() &&
                compose.onAllNodesWithText("Deuteronomy").fetchSemanticsNodes().size == 1
        }
        compose.mainClock.advanceTimeBy(96)
        val area = compose.onNodeWithContentDescription(description).fetchSemanticsNode().boundsInRoot
        val title = compose.onNodeWithText("Deuteronomy").getUnclippedBoundsInRoot()
        val count = compose.onNodeWithText("34 chapters").getUnclippedBoundsInRoot()
        assertTrue(title.bottom <= count.top)
        capture("ornaments-english")
        capture("ornaments-banner", compose.onNodeWithTag("chapterBanner").fetchSemanticsNode().boundsInRoot)
        val first = render(area)
        compose.mainClock.advanceTimeBy(448)
        val second = render(area)
        val width = first.width / 3
        fun still(third: Int) = Bitmap.createBitmap(first, third * width, 0, width, first.height)
            .sameAs(Bitmap.createBitmap(second, third * width, 0, width, first.height))
        assertFalse("Lamp flames", still(0))
        assertFalse("Incense smoke", still(1))
        assertTrue("Table of showbread", still(2))
        compose.mainClock.autoAdvance = true
    }

    @Test
    @Config(qualifiers = "en-w320dp-h640dp-320dpi")
    fun chapterCurtainsLeaveTappableNumbersAndAnEvenLastRow() {
        selectEdition("kjv")
        compose.onNodeWithText("Genesis").performClick()
        val description = activity.getString(com.kjvbible.reader.R.string.chapter_ornaments)
        val ornaments = compose.onNodeWithContentDescription(description)
        val list = compose.onNodeWithTag("chapterList")
        val bounds = list.getUnclippedBoundsInRoot()
        val banner = compose.onNodeWithTag("chapterBanner").getUnclippedBoundsInRoot()
        val first = compose.onNodeWithTag("chapterNumber-1").getUnclippedBoundsInRoot()
        assertEquals(bounds.width, banner.width)
        assertTrue(ornaments.getUnclippedBoundsInRoot().height.value <= 13f)
        assertTrue(first.top >= banner.bottom)
        assertEquals(17f, (first.left - bounds.left).value, .5f)
        assertTrue(first.width.value >= 48f && first.height.value >= 48f)
        list.performScrollToNode(hasTestTag("chapterNumber-50"))
        ornaments.assertDoesNotExist()
        val last = compose.onNodeWithTag("chapterNumber-50")
        assertEquals(first.width.value, last.getUnclippedBoundsInRoot().width.value, 1f)
        last.performClick()
        compose.runOnIdle { assertEquals(Screen.Reader(1, 50), vm.screen) }
    }

    @Test
    @Config(qualifiers = "en-w900dp-h768dp-160dpi")
    fun tabletBookRowsHaveTwoColumnsAndPsalmsCanReachTheLastChapter() {
        selectEdition("kjv")
        fun book(n: Int) = compose.onNodeWithTag("bookNumber-$n", useUnmergedTree = true).getUnclippedBoundsInRoot()
        assertEquals(book(1).top, book(2).top)
        assertTrue(book(2).left > book(1).right)
        compose.onNodeWithTag("bookList").performScrollToNode(hasText("Psalms"))
        compose.onNodeWithText("Psalms").performClick()
        compose.onNodeWithTag("chapterList").performScrollToNode(hasTestTag("chapterNumber-150"))
        compose.onNodeWithTag("chapterNumber-150").performClick()
        compose.runOnIdle { assertEquals(Screen.Reader(19, 150), vm.screen) }
    }

    @Test
    fun longEditionNameAppearsCompleteInTheReadingTopBar() {
        selectEdition("asv")
        compose.onAllNodesWithText("American Standard Version").assertCountEquals(1)
        compose.onNodeWithText("Bible · 66 books").assertExists()
        compose.onAllNodesWithText("Read").assertCountEquals(1)
        compose.onNodeWithTag("bookList").performScrollToIndex(20)
        compose.onNodeWithText("Bible · 66 books").assertDoesNotExist()
        compose.onNodeWithText("American Standard Version").assertExists()
    }

    @Test
    fun readerAndBookSearchEntriesApplyTheirRequestedScope() {
        selectEdition("kjv")
        compose.runOnIdle {
            vm.openChapter(1, 2)
            vm.searchInChapter(1, 2)
            assertEquals(1, vm.tab)
            assertEquals(Screen.Home, vm.screen)
            assertEquals(1, vm.searchBookId)
            assertEquals(2, vm.searchChapter)
            assertEquals(true, vm.canGoBack)
            vm.back()
            assertEquals(Screen.Reader(1, 2), vm.screen)
            vm.searchInBook(19)
            assertEquals(19, vm.searchBookId)
            assertEquals(null, vm.searchChapter)
        }
    }

    @Test
    fun searchScopePickerUsesEnglishWhenEnglishEditionIsActive() {
        selectEdition("kjv")
        compose.runOnIdle { vm.tab = 1 }
        compose.waitForIdle()
        compose.onNodeWithText("Search range: entire edition").performClick()
        compose.onNodeWithText("Choose search range").assertExists()
        compose.onNodeWithText("Book or surah").assertExists()
        compose.onNodeWithText("选择搜索范围").assertDoesNotExist()
    }

    @Test
    fun searchScopePickerUsesArabicWhenArabicEditionIsActive() {
        selectEdition("quran_ar")
        compose.runOnIdle { vm.tab = 1 }
        compose.waitForIdle()
        compose.onNodeWithText("نطاق البحث: النسخة كاملة").performClick()
        compose.onNodeWithText("اختيار نطاق البحث").assertExists()
        compose.onNodeWithText("السفر أو السورة").assertExists()
        compose.onNodeWithText("Choose search range").assertDoesNotExist()
    }

    @Test
    fun continuingToReadAfterSearchLoadsEveryInstalledEdition() {
        selectEdition("kjv")
        val editions = vm.editions
        for (edition in editions) {
            val bookId = compose.runOnIdle {
                vm.openPicker()
                vm.selectEdition(edition)
                val book = vm.books.first()
                vm.searchInChapter(book.id, 1)
                assertEquals(1, vm.tab)
                vm.tab = 0
                vm.openChapter(book.id, 1)
                book.id
            }
            val deadline = System.currentTimeMillis() + 20_000
            while ((vm.reader?.edition?.id != edition.id || vm.reader?.primary.isNullOrEmpty()) &&
                vm.error == null && System.currentTimeMillis() < deadline
            ) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                compose.waitForIdle()
                Thread.sleep(20)
            }
            compose.runOnIdle {
                assertEquals("Edition ${edition.code} failed to load", null, vm.error)
                assertEquals(edition.id, vm.reader?.edition?.id)
                assertEquals(bookId, vm.reader?.book?.id)
                assertTrue(vm.reader?.primary?.isNotEmpty() == true)
            }
        }
    }

    @Test
    fun rapidlyReplacedOrPausedSearchCannotLeaveTheSpinnerStuck() {
        selectEdition("kjv")
        compose.runOnIdle {
            vm.onQueryChange("God")
            assertTrue(vm.searching)
            vm.onQueryChange("beginning")
            assertTrue(vm.searching)
            vm.pauseSearch()
            assertFalse(vm.searching)
            assertFalse(vm.loadingMore)

            vm.resumeSearchIfNeeded()
            assertTrue(vm.searching)
            vm.pauseSearch()
            assertFalse(vm.searching)
        }
    }

    @Test
    fun returningFromAVerseKeepsTheSearchViewportUntilQueryOrScopeChanges() {
        selectEdition("kjv")
        compose.runOnIdle {
            vm.tab = 1
            vm.onQueryChange("God")
        }
        waitUntil("Search did not load several pages") { vm.results.size > 200 }
        fun reference(index: Int) = compose.runOnIdle {
            val hit = vm.results[index]
            "${hit.bookName} ${hit.chapter}:${hit.verse}"
        }
        val list = compose.onNodeWithTag("searchResults")
        list.performScrollToIndex(180)
        val anchor = reference(180)
        fun position() = compose.onNodeWithText(anchor, useUnmergedTree = true).getUnclippedBoundsInRoot()
        val before = position()
        compose.onNodeWithText(anchor).performClick()
        waitUntil("Reader did not open") { vm.screen is Screen.Reader && vm.reader != null }
        list.assertDoesNotExist()
        compose.runOnIdle { vm.back() }
        compose.waitForIdle()
        assertEquals(before, position())
        compose.runOnIdle { vm.setSearchScope(vm.books.first().id, null) }
        waitUntil("Scoped search did not load") { vm.results.size > 20 }
        compose.onNodeWithText(reference(0)).assertExists()
        list.performScrollToIndex(15)
        compose.runOnIdle { vm.onQueryChange("earth") }
        waitUntil("New query did not load") { vm.results.isNotEmpty() }
        compose.onNodeWithText(reference(0)).assertExists()
    }

    @Test
    fun searchContinuesWithoutScrollingAndOpeningAResultLoadsTheRequestedVerse() {
        selectEdition("kjv")
        compose.runOnIdle {
            vm.tab = 1
            vm.onQueryChange("God")
        }
        waitUntil("Results did not grow past the old page limit without scrolling") {
            !vm.searching && vm.results.size > 50
        }
        val target = compose.runOnIdle {
            assertFalse(vm.searchFailed)
            vm.results[24].also { hit -> vm.openChapter(hit.bookId, hit.chapter, hit.verse) }
        }
        waitUntil("Opening a search result left the reader loading") {
            vm.reader?.book?.id == target.bookId && vm.reader?.chapter == target.chapter &&
                vm.reader?.primary?.any { it.verse == target.verse } == true
        }
        compose.runOnIdle {
            assertEquals(null, vm.error)
            assertEquals(Screen.Reader(target.bookId, target.chapter, target.verse), vm.screen)
            vm.back()
            assertEquals(Screen.Home, vm.screen)
            assertEquals(target, vm.results[24])
        }
        waitUntil("Search did not finish after returning to the list") {
            vm.searchTotalKnown && !vm.loadingMore
        }
        compose.runOnIdle {
            assertFalse(vm.searchFailed)
            assertTrue(vm.results.size > 150)
            assertTrue(vm.results.zipWithNext().all { (a,b) -> a.rowId < b.rowId })
        }
    }

    @Test
    fun cancellingAnActiveSearchDoesNotPreventChapterLoading() {
        selectEdition("kjv")
        compose.runOnIdle {
            vm.tab = 1
            vm.onQueryChange("the")
        }
        Thread.sleep(300)
        compose.runOnIdle {
            vm.openChapter(19, 119, 176)
        }
        waitUntil("A cancelled search blocked the chapter") {
            vm.reader?.book?.id == 19 && vm.reader?.chapter == 119 &&
                vm.reader?.primary?.lastOrNull()?.verse == 176
        }
        compose.runOnIdle {
            assertEquals(null, vm.error)
            assertFalse(vm.searching)
            assertFalse(vm.loadingMore)
        }
    }

    private fun waitUntil(message: String, condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 20_000
        while (!condition() && vm.error == null && System.currentTimeMillis() < deadline) {
            org.robolectric.shadows.ShadowLooper.idleMainLooper()
            compose.waitForIdle()
            Thread.sleep(20)
        }
        check(vm.error == null) { vm.error.orEmpty() }
        check(condition()) {
            "$message (searching=${vm.searching}, loadingMore=${vm.loadingMore}, " +
                "known=${vm.searchTotalKnown}, failed=${vm.searchFailed}, results=${vm.results.size})"
        }
    }

    private fun editionBounds(code: String) =
        listOf("editionCard", "editionTitle", "editionBadge").associateWith { part ->
            compose.onNodeWithTag("$part-$code", useUnmergedTree = true).getUnclippedBoundsInRoot()
        }

    private fun selectEdition(code: String) {
        compose.runOnIdle { vm.selectEdition(vm.editions.first { it.code == code }) }
        compose.waitForIdle()
    }
}
