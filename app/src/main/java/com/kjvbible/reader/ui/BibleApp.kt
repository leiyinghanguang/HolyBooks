package com.kjvbible.reader.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kjvbible.reader.ui.theme.KjvTheme
import java.util.Locale

@Composable
fun BibleApp(vm: BibleViewModel = viewModel()) {
    val base = LocalContext.current
    val baseConfiguration = LocalConfiguration.current
    val systemLocale = baseConfiguration.locales[0]
    val language = vm.activeEdition?.language ?: systemLocale?.language ?: "en"
    val locale = Locale.forLanguageTag(language)
    val configuration = remember(baseConfiguration, language) {
        android.content.res.Configuration(baseConfiguration).apply {
            setLocale(locale)
            setLocales(android.os.LocaleList(locale))
            setLayoutDirection(locale)
        }
    }
    val localized = remember(base, configuration) { base.createConfigurationContext(configuration) }
    CompositionLocalProvider(
        LocalContext provides localized,
        LocalConfiguration provides configuration,
        LocalLayoutDirection provides if (language == "ar") LayoutDirection.Rtl else LayoutDirection.Ltr,
    ) {
        KjvTheme(darkTheme = isSystemInDarkTheme()) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                when {
                    vm.error != null -> Box(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(vm.error.orEmpty(), color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                    }

                    !vm.ready -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }

                    else -> when (val screen = vm.screen) {
                        Screen.Picker -> EditionPickerScreen(vm)
                        Screen.Home -> HomeScreen(vm)
                        is Screen.Chapters -> ChaptersScreen(vm, screen.bookId)
                        is Screen.Reader -> ReaderScreen(vm, screen)
                    }
                }
            }
            BackHandler(enabled = vm.canGoBack) { vm.back() }
        }
    }
}
