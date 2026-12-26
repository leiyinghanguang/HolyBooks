package com.kjvbible.reader.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kjvbible.reader.R
import com.kjvbible.reader.ui.theme.KjvTheme
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
private fun ScreenLocale(locale: Locale, content: @Composable () -> Unit) {
    val base = LocalContext.current
    val baseConfiguration = LocalConfiguration.current
    val configuration = remember(baseConfiguration, locale) {
        android.content.res.Configuration(baseConfiguration).apply {
            setLocale(locale)
        }
    }
    val localized = remember(base, configuration) { base.createConfigurationContext(configuration) }
    val localizedResources = remember(localized) { localized.resources }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalResources provides localizedResources,
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides if (locale.language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
        content = content,
    )
}

@Composable
fun BibleApp(vm: BibleViewModel = viewModel()) {
    val phoneLocale = pickerLocale(LocalConfiguration.current.locales[0])
    val darkTheme = vm.darkTheme ?: isSystemInDarkTheme()
    val window = LocalActivity.current?.window
    val view = LocalView.current
    LaunchedEffect(window, view, darkTheme) {
        if (window != null) {
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }
    KjvTheme(
        darkTheme = darkTheme,
        teal = vm.screen != Screen.Picker && vm.activeEdition?.isQuran == true,
    ) {
        val picker = remember(vm) { EditionPickerState() }
        // The reader replaces Home during navigation. Keep the viewport with the search,
        // including its pixel offset, until the query or its scope changes.
        val searchListState = key(vm.activeEdition?.id, vm.query, vm.searchBookId, vm.searchChapter) {
            rememberLazyListState()
        }
        // An existing library skips the opening screen. Show the motto once without delaying input.
        var showMotto by rememberSaveable { mutableStateOf(true) }
        if (vm.ready && showMotto) {
            val accessibility = LocalAccessibilityManager.current
            LaunchedEffect(vm.screen, picker.managing) {
                if (vm.screen == Screen.Picker && !picker.managing) {
                    delay(accessibility?.calculateRecommendedTimeoutMillis(3000L, containsText = true) ?: 3000L)
                }
                showMotto = false
            }
        }
        EdgeNavigationHost(vm, allowForward = !picker.managing) { screen ->
            val locale = when (val preference = vm.tools.locale) {
                "auto" -> appLocale(vm.activeEdition?.language, phoneLocale)
                "system" -> phoneLocale
                else -> Locale.forLanguageTag(preference)
            }
            ScreenLocale(locale) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onBackground,
                ) {
                    SacredBackdrop(reading = screen is Screen.Reader) {
                        when {
                            vm.error != null -> Box(
                                modifier = Modifier.fillMaxSize().padding(32.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (vm.ready) vm.error.orEmpty() else stringResource(R.string.library_failed),
                                        color = MaterialTheme.colorScheme.error,
                                        textAlign = TextAlign.Center,
                                    )
                                    if (!vm.ready) {
                                        Button(onClick = vm::retryLibrary, modifier = Modifier.padding(top = 16.dp)) {
                                            Text(stringResource(R.string.retry))
                                        }
                                    }
                                }
                            }
                            !vm.ready -> vm.librarySetup.collectAsState().value?.let {
                                LaunchedEffect(Unit) { showMotto = false }
                                LibraryOpening(it)
                            }
                            else -> when (screen) {
                                Screen.Picker -> EditionPickerScreen(vm, picker, showMotto)
                                Screen.Home -> HomeScreen(vm, searchListState)
                                is Screen.Chapters -> ChaptersScreen(vm, screen.bookId)
                                is Screen.Reader -> ReaderScreen(vm, screen)
                            }
                        }
                    }
                }
            }
        }
        // Swipe/back gestures are navigation only. At the picker root they
        // are consumed instead of unexpectedly finishing the activity.
        BackHandler(enabled = vm.screen !is Screen.Reader || !vm.ready) {
            if (picker.managing) {
                picker.finish()
                return@BackHandler
            }
            when (appBackAction(vm.canGoBack, vm.screen, vm.tab)) {
                AppBackAction.BACK -> vm.back()
                AppBackAction.READ_TAB -> {
                    vm.pauseSearch()
                    vm.tab = 0
                }
                AppBackAction.OPEN_PICKER -> vm.openPicker()
                AppBackAction.STAY -> Unit
            }
        }
    }
}
