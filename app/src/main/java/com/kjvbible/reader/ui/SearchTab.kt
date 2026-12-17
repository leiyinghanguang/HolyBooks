package com.kjvbible.reader.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.data.SearchHit
import com.kjvbible.reader.ui.theme.ScriptureFont
import kotlinx.coroutines.flow.collectLatest

@Composable
fun SearchTab(vm: BibleViewModel) {
    val focusManager = LocalFocusManager.current
    val edition = vm.activeEdition
    val listState = rememberLazyListState()
    var showScope by remember { mutableStateOf(false) }
    val scopeBook = vm.searchBookId?.let { id -> vm.books.firstOrNull { it.id == id } }
    val scopeName = when {
        scopeBook == null -> stringResource(R.string.search_scope_edition)
        edition?.isQuran == true -> vm.bookName(scopeBook)
        vm.searchChapter != null -> vm.bookName(scopeBook) + " · " +
            stringResource(R.string.chapter_label, vm.searchChapter ?: 1)
        else -> vm.bookName(scopeBook)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = vm.query,
            onValueChange = vm::onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 2.dp),
            placeholder = { Text(stringResource(R.string.search_hint)) },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = {
                if (vm.query.isNotEmpty()) {
                    IconButton(onClick = { vm.onQueryChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
        )

        Text(
            text = stringResource(R.string.search_in, edition?.displayName.orEmpty()),
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        TextButton(
            onClick = { showScope = true },
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
        ) {
            Text(stringResource(R.string.search_scope, scopeName))
        }
        LaunchedEffect(listState, vm.query, vm.searchBookId, vm.searchChapter) {
            snapshotFlow {
                val info = listState.layoutInfo
                (info.visibleItemsInfo.lastOrNull()?.index ?: 0) to info.totalItemsCount
            }.collectLatest { (lastVisible, totalItems) ->
                // Fetch only when the reader approaches the end. Each returned
                // batch is appended immediately; there is no background full scan.
                if (totalItems > 1 && lastVisible >= totalItems - 4) {
                    vm.loadMoreSearchResults()
                }
            }
        }
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                vm.query.isBlank() -> EmptyState(stringResource(R.string.search_empty))

                vm.searching -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )

                vm.searchFailed && vm.results.isEmpty() -> SearchErrorState(onRetry = vm::retrySearch)

                vm.results.isEmpty() -> EmptyState(stringResource(R.string.no_results))

                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().testTag("searchResults"),
                ) {
                    item(key = "search-count") {
                        Text(
                            text = if (vm.searchTotalKnown) {
                                stringResource(R.string.search_progress, vm.results.size, vm.searchTotal)
                            } else {
                                stringResource(R.string.search_progress_counting, vm.results.size)
                            },
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(vm.results, key = { "${it.bookId}-${it.chapter}-${it.verse}" }) { hit ->
                        SearchRow(hit, vm.query, edition) {
                            focusManager.clearFocus()
                            vm.openChapter(hit.bookId, hit.chapter, hit.verse)
                        }
                    }
                    if (!vm.loadingMore && (!vm.searchTotalKnown || vm.results.size < vm.searchTotal)) {
                        item(key = "load-more") {
                            Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                if (vm.searchFailed) {
                                    TextButton(onClick = vm::retrySearch) {
                                        Text(stringResource(R.string.retry))
                                    }
                                } else {
                                    TextButton(onClick = vm::loadMoreSearchResults) {
                                        Text(stringResource(R.string.load_more))
                                    }
                                }
                            }
                        }
                    }
                    if (vm.loadingMore) {
                        item(key = "loading-more") {
                            Box(modifier = Modifier.fillMaxWidth().padding(12.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }
    if (showScope) {
        SearchScopeDialog(vm, onDismiss = { showScope = false })
    }
}

@Composable
private fun SearchErrorState(onRetry: () -> Unit) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = stringResource(R.string.search_failed),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            TextButton(onClick = onRetry) { Text(stringResource(R.string.retry)) }
        }
    }
}

@Composable
private fun SearchScopeDialog(vm: BibleViewModel, onDismiss: () -> Unit) {
    var chapterBookId by remember(vm.activeEdition?.code) { mutableStateOf<Int?>(null) }
    val chapterBook = chapterBookId?.let { id -> vm.books.firstOrNull { it.id == id } }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (chapterBook == null) stringResource(R.string.choose_search_scope)
                else vm.bookName(chapterBook),
            )
        },
        text = {
            LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 440.dp)) {
                if (chapterBook == null) {
                    item(key = "entire-edition") {
                        Text(
                            text = stringResource(R.string.search_scope_edition),
                            modifier = Modifier.fillMaxWidth().clickable {
                                vm.setSearchScope(null, null)
                                onDismiss()
                            }.padding(vertical = 14.dp),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    item(key = "book-heading") {
                        Text(
                            text = stringResource(R.string.search_scope_book_section),
                            modifier = Modifier.padding(top = 10.dp, bottom = 4.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(vm.books, key = { "scope-book-${it.id}" }) { book ->
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = vm.bookName(book),
                                modifier = Modifier.weight(1f).clickable {
                                    vm.setSearchScope(book.id, null)
                                    onDismiss()
                                }.padding(vertical = 14.dp),
                                style = MaterialTheme.typography.bodyLarge,
                            )
                            if (book.chapters > 1) {
                                TextButton(onClick = { chapterBookId = book.id }) {
                                    Text(stringResource(R.string.choose_chapter))
                                }
                            }
                        }
                    }
                } else {
                    item(key = "back-to-books") {
                        TextButton(onClick = { chapterBookId = null }) {
                            Text(stringResource(R.string.back_to_books))
                        }
                    }
                    items((1..chapterBook.chapters).toList(), key = { "scope-chapter-$it" }) { chapter ->
                        Text(
                            text = stringResource(R.string.chapter_label, chapter),
                            modifier = Modifier.fillMaxWidth().clickable {
                                vm.setSearchScope(chapterBook.id, chapter)
                                onDismiss()
                            }.padding(vertical = 13.dp),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
}

@Composable
private fun SearchRow(hit: SearchHit, query: String, edition: Edition?, onClick: () -> Unit) {
    val names = when {
        edition?.code == "quran_ds_en" -> androidx.compose.ui.res.stringArrayResource(R.array.surah_names_english)
        edition?.language == "zh" -> androidx.compose.ui.res.stringArrayResource(R.array.surah_names_chinese)
        else -> null
    }
    val name = names?.getOrNull(hit.bookId - 1001)
        ?: if (edition?.language == "zh") hit.bookNameZh ?: hit.bookName else hit.bookName
    val reference = if (hit.bookId >= 1000) {
        "$name ${hit.bookId - 1000}:${hit.verse}"
    } else {
        "$name ${hit.chapter}:${hit.verse}"
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 11.dp),
    ) {
        Text(
            text = reference,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        hit.arabic?.let { arabic ->
            Text(
                text = arabic,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontFamily = ScriptureFont,
                    textDirection = TextDirection.Rtl,
                ),
                textAlign = TextAlign.Right,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val textIsArabic = hit.text.any { it in '\u0600'..'\u06FF' }
        val bodyStyle = if (textIsArabic) {
            MaterialTheme.typography.bodyMedium.copy(
                fontFamily = ScriptureFont,
                textDirection = TextDirection.Rtl,
            )
        } else {
            MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content)
        }
        Text(
            text = rememberHighlighted(hit.text, query),
            style = bodyStyle,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            textAlign = if (textIsArabic) TextAlign.Right else TextAlign.Start,
        )
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
}
