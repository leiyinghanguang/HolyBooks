package com.kjvbible.reader.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Edition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: BibleViewModel) {
    var showAbout by remember { mutableStateOf(false) }

    val titleRes = when (vm.tab) {
        0 -> R.string.tab_read
        1 -> R.string.tab_search
        else -> R.string.tab_bookmarks
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    AutoFitHomeTitle(
                        text = if (vm.tab == 0) vm.activeEdition?.displayName.orEmpty() else stringResource(titleRes),
                    )
                },
                actions = {
                    EditionLanguageIconButton(onClick = vm::openPicker)
                    IconButton(onClick = { showAbout = true }) {
                        Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.about))
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                NavigationBarItem(
                    selected = vm.tab == 0,
                    onClick = {
                        vm.pauseSearch()
                        vm.tab = 0
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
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
                    icon = { Icon(Icons.Filled.Star, contentDescription = null) },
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

    if (showAbout) {
        AlertDialog(
            onDismissRequest = { showAbout = false },
            confirmButton = {
                TextButton(onClick = { showAbout = false }) {
                    Text(stringResource(R.string.close))
                }
            },
            title = { Text(stringResource(R.string.about)) },
            text = { Text(stringResource(R.string.about_text)) },
        )
    }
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
            EditionCard(edition) { vm.openPicker() }
        }
        vm.continueReading?.takeIf { it.editionId == edition.id }?.let { target ->
            item(key = "continue-reading") {
                Card(
                    onClick = vm::continueReading,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                ) {
                    Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)) {
                        Text(
                            text = stringResource(R.string.continue_reading),
                            style = MaterialTheme.typography.titleMedium,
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
                }
            }
        }

        if (edition.isQuran) {
            item(key = "quran") { SectionLabel(stringResource(R.string.quran_collection)) }
            items(books, key = { "book-${it.id}" }) { book ->
                BookRow(vm.bookName(book), book.verseCount, book.chapters, edition.isQuran) { vm.openBook(book.id) }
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
private fun EditionCard(edition: Edition, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = edition.displayName,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            EditionLanguageButton(onClick = onClick)
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        modifier = Modifier.padding(top = 18.dp, bottom = 6.dp),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun BookRow(bookName: String, verseCount: Int, chapterCount: Int = 1, isQuran: Boolean = false, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = bookName,
                style = MaterialTheme.typography.bodyLarge,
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
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
