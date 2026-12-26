package com.kjvbible.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Book
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.ui.theme.ReadingFont
import com.kjvbible.reader.ui.theme.family

@Composable
internal fun IndexTopBar(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier.fillMaxWidth().background(colors.surface),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(Modifier.widthIn(max = 968.dp).fillMaxWidth()) { content() }
        HorizontalDivider(color = colors.outline)
    }
}

@Composable
internal fun IndexPaper(content: @Composable BoxWithConstraintsScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(
            modifier = Modifier.widthIn(max = 968.dp).fillMaxSize()
                .clip(RoundedCornerShape(8.dp))
                .background(colors.surface)
                .border(1.dp, colors.outline, RoundedCornerShape(8.dp))
                .padding(4.dp)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(4.dp))
                .padding(1.dp),
            content = content,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(vm: BibleViewModel, searchListState: LazyListState) {
    var panel by remember {mutableStateOf<Panel?>(null)}
    panel?.let {ToolsPanel(vm,it){panel=null}}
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
            IndexTopBar {
                TopAppBar(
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
                        IconButton({panel=Panel.Menu}) {Icon(Icons.Filled.MoreVert,stringResource(R.string.reader_tools))}
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.primary,
                        actionIconContentColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.surface,
                tonalElevation = 0.dp,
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
                0 -> ReadTab(vm) { panel=Panel.Plan }
                1 -> SearchTab(vm, searchListState)
                else -> BookmarksTab(vm)
            }
        }
    }

    if (showReadingSettings) {
        ReadingSettingsDialog(vm = vm, onDismiss = { showReadingSettings = false },
            open={showReadingSettings=false;panel=it})
    }
}

@Composable
private fun ReadingSettingsDialog(vm: BibleViewModel, onDismiss: () -> Unit, open:(Panel)->Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.reading_settings)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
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
                OptionRow(stringResource(R.string.parallel),icon=Panel.Parallel.icon){open(Panel.Parallel)}
                OptionRow(stringResource(R.string.ui_language),icon=Panel.Language.icon){open(Panel.Language)}
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
        },
    )
}

@Composable
private fun AutoFitHomeTitle(text: String) {
    val baseStyle = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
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
private fun ReadTab(vm: BibleViewModel, showPlan: () -> Unit) {
    val edition = vm.activeEdition ?: return
    val books = vm.books
    val savedByBook = remember(vm.bookmarks, edition.code) {
        vm.bookmarks.filter { it.editionCode == edition.code }.groupBy { it.bookId }.mapValues { it.value.counts() }
    }
    val oldTestament = books.filter { it.collectionId == 1 && it.sort <= 39 }
    val newTestament = books.filter { it.collectionId == 1 && it.sort > 39 }

    IndexPaper {
        val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
        val columns = if (maxWidth >= 704.dp * scale) 2 else 1
        val margin = if (columns == 2) 18.dp else 12.dp
        val oliveInk = MaterialTheme.colorScheme.tertiary
        val frame = if (edition.isQuran) Modifier else Modifier.bibleCurtains(margin)
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("bookList"),
            contentPadding = PaddingValues(bottom = 20.dp),
        ) {
            item(key = "edition") {
                EditionCard(edition, books.size) { vm.openPicker() }
            }
            vm.tools.plan(edition.code)?.let { plan ->
                item(key = "today") {
                    val all = remember(books, plan) { plan.list(books) }
                    val today = java.time.LocalDate.now().toEpochDay()
                    val targets = plan.targets(all, today)
                    val done = vm.tools.read(edition.code)
                    val next = targets.firstOrNull { it.id !in done }
                    val progress = stringResource(R.string.day_num, plan.day(all.size, today) + 1, plan.days)
                    val subtitle = next?.let { vm.reference(it.book, it.chapter, 1).substringBeforeLast(":") }
                    Box(frame.fillMaxWidth().padding(horizontal = 10.dp)) {
                        OptionRow(stringResource(R.string.plan), selected = next == null,
                            icon = Panel.Plan.icon, tip = listOfNotNull(progress, subtitle).joinToString(" · "), click = showPlan)
                    }
                }
            }
            vm.tools.listening(edition)?.let { position ->
                item(key="listen-resume") {
                    Box(frame.fillMaxWidth().padding(horizontal=10.dp)) {ContinueListening(vm,position)}
                }
            }
            vm.continueReading?.takeIf { it.editionId == edition.id }?.let { target ->
                item(key = "continue-reading") {
                    Row(
                        modifier = frame.fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .clickable(onClick = vm::continueReading)
                            .padding(horizontal = 14.dp, vertical = 11.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Filled.Bookmark, null, tint = MaterialTheme.colorScheme.tertiary)
                        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                            Text(
                                text = stringResource(R.string.continue_reading),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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

            fun section(title: Int, entries: List<Book>) {
                if (entries.isEmpty()) return
                item(key = title) {
                    val edges = if (edition.isQuran) Modifier else {
                        Modifier.testTag("oliveTips").oliveTips(oliveInk)
                    }
                    SectionLabel(stringResource(title), frame.then(edges))
                }
                // One full-width row keeps both edges continuous even when a title
                // wraps on a tablet or the final row has just one book.
                itemsIndexed(entries.chunked(columns), key = { _, row -> "book-${row.first().id}" }) { index, row ->
                    Row(frame.fillMaxWidth()) {
                        row.forEachIndexed { column, book ->
                            val edges = if (edition.isQuran) Modifier else {
                                Modifier.oliveTips(oliveInk, row = 1 + index, column = column, columns = columns)
                            }
                            BookRow(
                                book = book,
                                bookName = vm.bookName(book),
                                annotations = savedByBook[book.id],
                                isQuran = edition.isQuran,
                                modifier = Modifier.weight(1f).then(edges).padding(horizontal = margin),
                            ) { vm.openBook(book.id) }
                        }
                        if (row.size < columns) Spacer(Modifier.weight(1f))
                    }
                }
            }
            if (edition.isQuran) {
                section(R.string.quran_collection, books)
            } else {
                section(R.string.old_testament, oldTestament)
                section(R.string.new_testament, newTestament)
                item(key = "books-hem") { WovenEdge(Modifier.fillMaxWidth(), teal = false) }
            }
        }
    }
}

@Composable
private fun EditionCard(edition: Edition, bookCount: Int, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        ClothPanel(edition.isQuran, squareBottom = true, oliveBranches = !edition.isQuran) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                if (!edition.isQuran) {
                    GoldenLampstand()
                }
                Text(
                    text = stringResource(
                        if (edition.isQuran) R.string.surah_total else R.string.bible_book_total, bookCount,
                    ),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                )
                EditionLanguageButton(onClick)
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String, modifier: Modifier) {
    Row(
        modifier = modifier.fillMaxWidth().padding(horizontal = 18.dp)
            .padding(top = 18.dp, bottom = 10.dp).semantics { heading() },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
    ) {
        ShelfFinial(Modifier.weight(1f).padding(end = 12.dp), false, MaterialTheme.colorScheme.tertiary)
        Text(
            text = text,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold),
        )
        ShelfFinial(Modifier.weight(1f).padding(start = 12.dp), true, MaterialTheme.colorScheme.tertiary)
    }
}

@Composable
private fun BookRow(
    book: Book,
    bookName: String,
    annotations: AnnotationCounts?,
    isQuran: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale.coerceIn(1f, 2f)
    val count = if (isQuran) {
        stringResource(R.string.ayah_count, book.verseCount)
    } else {
        pluralStringResource(R.plurals.chapter_count, book.chapters, book.chapters)
    }
    Column(modifier) {
        Row(
            modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
                .heightIn(min = 52.dp).padding(vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = book.sort.toString(),
                modifier = Modifier.width(36.dp * fontScale)
                    .testTag(if (isQuran) "surahNumber-${book.sort}" else "bookNumber-${book.sort}"),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.bodyLarge.copy(fontFamily = FontFamily.Serif),
                color = colors.tertiary,
            )
            VerticalDivider(modifier = Modifier.height(21.dp * fontScale), color = colors.outline)
            Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                Text(
                    text = bookName,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 18.sp,
                    ),
                    color = colors.onSurface,
                )
                if (fontScale > 1.25f) {
                    Text(count, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            annotations?.let { SavedGlyphs(it.saved > 0, it.notes > 0, Modifier.padding(end = 5.dp)) }
            if (fontScale <= 1.25f) {
                Text(count, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = colors.tertiary,
            )
        }
        HorizontalDivider(color = colors.outlineVariant)
    }
}
