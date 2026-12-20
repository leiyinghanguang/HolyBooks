package com.kjvbible.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.ui.theme.ReadingFont
import com.kjvbible.reader.ui.theme.family

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: BibleViewModel) {
    var showReadingSettings by remember { mutableStateOf(false) }

    val titleRes = when (vm.tab) {
        0 -> R.string.tab_read
        1 -> R.string.tab_search
        else -> R.string.tab_bookmarks
    }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    AutoFitHomeTitle(
                        text = if (vm.tab == 0) vm.activeEdition?.displayName.orEmpty() else stringResource(titleRes),
                    )
                },
                actions = {
                    if (vm.tab == 0) {
                        IconButton(onClick = { showReadingSettings = true }) {
                            Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.reading_settings))
                        }
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.primary,
                    actionIconContentColor = MaterialTheme.colorScheme.primary,
                ),
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                NavigationBarItem(
                    selected = vm.tab == 0,
                    onClick = {
                        vm.pauseSearch()
                        vm.tab = 0
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_read)) },
                )
                NavigationBarItem(
                    selected = vm.tab == 1,
                    onClick = {
                        if (vm.tab != 1) {
                            vm.tab = 1
                            vm.resumeSearchIfNeeded()
                        }
                    },
                    icon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_search)) },
                )
                NavigationBarItem(
                    selected = vm.tab == 2,
                    onClick = {
                        vm.pauseSearch()
                        vm.tab = 2
                        vm.refreshBookmarks()
                    },
                    icon = { Icon(Icons.Filled.Bookmark, contentDescription = null) },
                    label = { Text(stringResource(R.string.tab_bookmarks)) },
                )
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (vm.tab) {
                0 -> ReadTab(vm)
                1 -> SearchTab(vm)
                else -> BookmarksTab(vm)
            }
        }
    }

    if (showReadingSettings) {
        ReadingSettingsDialog(vm = vm, onDismiss = { showReadingSettings = false })
    }
}

@Composable
private fun ReadingSettingsDialog(vm: BibleViewModel, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reading_settings)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.reading_text_size),
                    style = MaterialTheme.typography.labelLarge,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = vm::decreaseFont) { Text("A-") }
                    Text(
                        text = vm.fontSize.toString(),
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.titleMedium,
                    )
                    TextButton(onClick = vm::increaseFont) { Text("A+") }
                }
                Text(
                    text = stringResource(R.string.reading_font),
                    modifier = Modifier.padding(top = 10.dp),
                    style = MaterialTheme.typography.labelLarge,
                )
                ReadingFont.entries.forEach { font ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("readingFont-${font.id}")
                            .clickable { vm.selectReadingFont(font) },
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(
                            selected = vm.readingFont == font,
                            onClick = { vm.selectReadingFont(font) },
                        )
                        Text(
                            text = stringResource(
                                when (font) {
                                    ReadingFont.SERIF -> R.string.font_serif
                                    ReadingFont.SANS -> R.string.font_sans
                                    ReadingFont.KAI -> R.string.font_kai
                                    ReadingFont.MONOSPACE -> R.string.font_monospace
                                },
                            ),
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(R.string.reading_font_preview),
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = vm.readingFont.family,
                        fontSize = vm.fontSize.sp,
                        lineHeight = (vm.fontSize * 1.5f).sp,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
}

@Composable
private fun AutoFitHomeTitle(text: String) {
    val baseStyle = MaterialTheme.typography.titleLarge
    var fontSize by remember(text) { mutableFloatStateOf(baseStyle.fontSize.value) }
    Text(
        text = text,
        style = baseStyle.copy(fontSize = fontSize.sp),
        maxLines = 1,
        softWrap = false,
        overflow = TextOverflow.Clip,
        onTextLayout = { layout ->
            if (layout.hasVisualOverflow && fontSize > 13f) {
                fontSize = (fontSize * 0.88f).coerceAtLeast(13f)
            }
        },
    )
}

@Composable
private fun ReadTab(vm: BibleViewModel) {
    val edition = vm.activeEdition ?: return
    val books = vm.books
    val oldTestament = books.filter { it.collectionId == 1 && it.sort <= 39 }
    val newTestament = books.filter { it.collectionId == 1 && it.sort > 39 }

    LazyColumn(
        modifier = Modifier.fillMaxSize().testTag("bookList"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        item(key = "edition") {
            EditionCard(edition, books.size) { vm.openPicker() }
        }
        vm.continueReading?.takeIf { it.editionId == edition.id }?.let { target ->
            item(key = "continue-reading") {
                Card(
                    onClick = vm::continueReading,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Bookmark, null, tint = MaterialTheme.colorScheme.tertiary)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                text = stringResource(R.string.continue_reading),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = stringResource(
                                    R.string.continue_reading_position,
                                    vm.reference(target.bookId, target.chapter, target.verse),
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.tertiary)
                    }
                }
            }
        }

        if (edition.isQuran) {
            item(key = "quran") { SectionLabel(stringResource(R.string.quran_collection)) }
            items(books, key = { "book-${it.id}" }) { book ->
                BookRow(
                    bookName = vm.bookName(book),
                    verseCount = book.verseCount,
                    chapterCount = book.chapters,
                    isQuran = edition.isQuran,
                    number = book.sort,
                ) { vm.openBook(book.id) }
            }
        } else {
            item(key = "ot") { SectionLabel(stringResource(R.string.old_testament)) }
            items(oldTestament, key = { "book-${it.id}" }) { book ->
                BookRow(vm.bookName(book), book.verseCount, book.chapters, edition.isQuran) { vm.openBook(book.id) }
            }
            item(key = "nt") { SectionLabel(stringResource(R.string.new_testament)) }
            items(newTestament, key = { "book-${it.id}" }) { book ->
                BookRow(vm.bookName(book), book.verseCount, book.chapters, edition.isQuran) { vm.openBook(book.id) }
            }
        }
    }
}

@Composable
private fun EditionCard(edition: Edition, bookCount: Int, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
        shape = RoundedCornerShape(10.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        ClothPanel(edition.isQuran) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    if (!edition.isQuran) {
                        Lampstand(Modifier.size(58.dp))
                        Spacer(Modifier.width(10.dp))
                    }
                    Text(
                        text = stringResource(
                            if (edition.isQuran) R.string.surah_total else R.string.bible_book_total, bookCount,
                        ),
                        modifier = Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleLarge,
                        textAlign = TextAlign.Center,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                EditionLanguageButton(onClick)
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Row(Modifier.padding(top = 10.dp, bottom = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        GiltRule(Modifier.weight(1f).padding(end = 12.dp))
        Text(
            text, color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold),
        )
        GiltRule(Modifier.weight(1f).padding(start = 12.dp))
    }
}

@Composable
private fun BookRow(
    bookName: String,
    verseCount: Int,
    chapterCount: Int = 1,
    isQuran: Boolean = false,
    number: Int? = null,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (number != null) {
            Text(
                text = number.toString(),
                modifier = Modifier.width(38.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp))
                    .padding(vertical = 5.dp).testTag("surahNumber-$number"),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        if (number != null) Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bookName,
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif, fontSize = 18.sp),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = if (isQuran) {
                stringResource(R.string.ayah_count, verseCount)
            } else {
                pluralStringResource(R.plurals.chapter_count, chapterCount, chapterCount)
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.tertiary,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f))
}
