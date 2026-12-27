package com.kjvbible.reader.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitLongPressOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kjvbible.reader.R
import com.kjvbible.reader.data.ChapterRef
import com.kjvbible.reader.data.Bookmark
import com.kjvbible.reader.data.QuranVoice
import com.kjvbible.reader.data.Verse
import com.kjvbible.reader.tts.SpeechError
import com.kjvbible.reader.tts.SpeechState
import com.kjvbible.reader.ui.theme.family
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlin.math.abs

@Composable
private fun ReaderTopBar(
    title: String,
    bible: Boolean,
    chromeVisible: Boolean,
    rightToLeft: Boolean,
    speechActive: Boolean,
    followEnabled: Boolean,
    onBack: () -> Unit,
    onSearch: () -> Unit,
    onTools: () -> Unit,
    onCompare: () -> Unit,
    onToggleFollow: () -> Unit,
) {
    val barHeight by animateDpAsState(
        targetValue = if (chromeVisible) 56.dp else 40.dp,
        animationSpec = tween(220),
        label = "readerTopBarHeight",
    )
    val iconSize by animateDpAsState(
        targetValue = if (chromeVisible) 48.dp else 40.dp,
        animationSpec = tween(220),
        label = "readerTopBarIcons",
    )
    val titleSize by animateFloatAsState(
        targetValue = when {
            !chromeVisible -> 16f
            speechActive -> 18f
            else -> 20f
        },
        animationSpec = tween(220),
        label = "readerTopBarTitle",
    )
    Column {
        Row(
            modifier = Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .heightIn(min = barHeight)
                .testTag("readerTopBar"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AnimatedVisibility(
                visible = chromeVisible,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut(),
            ) {
                Row {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                    }
                    IconButton(onClick = onSearch) {
                        Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.search_this_chapter))
                    }
                }
            }
            Text(
                text = title,
                modifier = Modifier.weight(1f),
                color = MaterialTheme.colorScheme.primary,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontSize = titleSize.sp,
                    fontWeight = FontWeight.Bold,
                    lineHeight = (titleSize * 1.2f).sp,
                    textDirection = if (rightToLeft) TextDirection.Rtl else TextDirection.Content,
                ),
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            AnimatedVisibility(
                visible = chromeVisible,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut(),
            ) {
                Row {
                    IconButton(onClick=onCompare) {
                        Icon(Icons.AutoMirrored.Filled.CompareArrows, stringResource(R.string.parallel))
                    }
                    IconButton(onClick=onTools) {
                        Icon(Icons.Filled.MoreVert, stringResource(R.string.reader_tools))
                    }
                }
            }
            if (speechActive) {
                IconToggleButton(
                    checked = followEnabled,
                    onCheckedChange = { onToggleFollow() },
                    modifier = Modifier.size(iconSize).testTag("followSpeech"),
                ) {
                    Icon(
                        Icons.Filled.Subtitles,
                        contentDescription = stringResource(R.string.follow_speech),
                        modifier = Modifier
                            .background(
                                if (followEnabled) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                                CircleShape,
                            )
                            .padding(7.dp),
                        tint = if (followEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        WovenEdge(Modifier.fillMaxWidth(), teal = !bible)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(vm: BibleViewModel, target: Screen.Reader) {
    val ui = vm.reader
    val edition = ui?.edition ?: vm.activeEdition
    val book = vm.allBooks.firstOrNull { it.id == target.bookId }
    val requestedEdition = vm.activeEdition
    val listState = rememberLazyListState()
    val verseHeights = remember(edition?.id, target.bookId, target.chapter) { mutableStateMapOf<Int, Int>() }
    var pendingRibbon by remember(edition?.id, target.bookId, target.chapter) { mutableStateOf<Int?>(null) }
    var pick by remember(edition?.code, target.bookId, target.chapter) { mutableStateOf<VersePick?>(null) }
    var showNotes by rememberSaveable(edition?.code, target.bookId, target.chapter) { mutableStateOf(false) }
    var jumpVerse by remember(edition?.code, target.bookId, target.chapter) { mutableStateOf<Int?>(null) }
    val scope = rememberCoroutineScope()
    val entries = remember(vm.bookmarks, edition?.code, target.bookId, target.chapter) {
        vm.bookmarks.filter {
            it.editionCode == edition?.code && it.bookId == target.bookId && it.chapter == target.chapter
        }.associateBy { it.verse }
    }
    val notes = remember(entries) { entries.values.filter { !it.note.isNullOrBlank() }.sortedBy { it.verse } }
    val sideOpen = showNotes && notes.isNotEmpty()
    LaunchedEffect(jumpVerse) {
        if (jumpVerse != null) {
            delay(1800)
            jumpVerse = null
        }
    }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val speech by vm.speechState.collectAsState()
    val readyToPlay = speech.initialized || (ui != null && vm.canUseOnlineAudio(ui))

    var selected by remember(target.bookId, target.chapter) { mutableStateOf<Verse?>(null) }
    var noteTarget by remember(target.bookId, target.chapter) { mutableStateOf<Verse?>(null) }
    var archived by remember { mutableStateOf<com.kjvbible.reader.data.Bookmark?>(null) }
    var positioned by remember(target.bookId, target.chapter, target.focusVerse) { mutableStateOf(false) }
    var visibleVerse by remember(target.bookId, target.chapter, target.focusVerse) { mutableStateOf<Int?>(null) }
    var chromeVisible by remember(target.bookId, target.chapter) { mutableStateOf(true) }
    var panel by remember { mutableStateOf<Panel?>(null) }
    var rangeStart by remember(target) { mutableStateOf<Verse?>(null) }
    panel?.let { ToolsPanel(vm,it){panel=null} }
    rangeStart?.let { first -> if(ui!=null) MarkDialog(vm,ui,first){rangeStart=null} }
    var showAudioMode by remember { mutableStateOf(false) }
    val latestVisibleVerse by rememberUpdatedState(visibleVerse)

    LaunchedEffect(vm.audioNoticeRes) {
        val notice = vm.audioNoticeRes ?: return@LaunchedEffect
        Toast.makeText(context, notice, Toast.LENGTH_LONG).show()
        vm.consumeAudioNotice()
    }

    fun saveVisiblePosition() {
        val active = vm.reader?.takeIf { it.book.id == target.bookId && it.chapter == target.chapter } ?: return
        latestVisibleVerse?.let { verse -> vm.onVisibleVerseChanged(active.book.id, active.chapter, verse) }
    }

    fun readerBack() {
        when {
            selected != null -> selected = null
            pick != null -> pick = null
            sideOpen -> showNotes = false
            else -> {
                saveVisiblePosition()
                vm.back()
            }
        }
    }
    BackHandler(enabled = vm.screen == target) { readerBack() }

    LaunchedEffect(
        target.bookId,
        target.chapter,
        requestedEdition?.code,
        requestedEdition?.contentRevision,
        vm.readerRequestVersion,
    ) {
        vm.loadChapter(target.bookId, target.chapter)
    }

    // Wait for this exact chapter (not a stale one) before positioning the list, otherwise the
    // initial scroll-to-top can race with the jump and leave search results at verse 1.
    val loaded = ui != null && ui.book.id == target.bookId && ui.chapter == target.chapter
    LaunchedEffect(target.bookId, target.chapter, target.focusVerse, loaded) {
        val current = vm.reader?.takeIf { it.book.id == target.bookId && it.chapter == target.chapter }
            ?: return@LaunchedEffect
        if (!loaded) return@LaunchedEffect
        listState.scrollToItem(readerTargetItemIndex(current, target.focusVerse))
        positioned = true
    }

    val currentReader = ui?.takeIf { it.book.id == target.bookId && it.chapter == target.chapter }
    val revisionEntry = currentReader?.let { current ->
        vm.bookmarks.firstOrNull { saved ->
            saved.editionCode == current.edition.code && saved.bookId == current.book.id &&
                saved.chapter == current.chapter && (saved.bookmarked || !saved.note.isNullOrBlank()) &&
                current.primary.firstOrNull { it.verse == saved.verse }?.text?.let { it != saved.text } == true
        }
    }
    LaunchedEffect(currentReader, positioned) {
        val reader = currentReader ?: return@LaunchedEffect
        if (!positioned) return@LaunchedEffect
        snapshotFlow {
            listState.layoutInfo.visibleItemsInfo.firstNotNullOfOrNull { item ->
                readerVerseAtItemIndex(reader, item.index)
            }
        }.filterNotNull().distinctUntilChanged().collectLatest { verse ->
            visibleVerse = verse
            delay(500)
            vm.onVisibleVerseChanged(reader.book.id, reader.chapter, verse)
        }
    }

    LaunchedEffect(listState, target.bookId, target.chapter, positioned) {
        if (!positioned) return@LaunchedEffect
        var previousIndex = listState.firstVisibleItemIndex
        var previousOffset = listState.firstVisibleItemScrollOffset
        snapshotFlow { listState.firstVisibleItemIndex to listState.firstVisibleItemScrollOffset }
            .collectLatest { (index, offset) ->
                val delta = (index - previousIndex) * 1_000 + offset - previousOffset
                if (abs(delta) > 8) chromeVisible = delta < 0
                previousIndex = index
                previousOffset = offset
            }
    }

    LaunchedEffect(
        speech.playing,
        speech.bookId,
        speech.chapter,
        speech.verse,
        target.bookId,
        target.chapter,
        vm.speechFollowEnabled,
    ) {
        if (!vm.speechFollowEnabled) return@LaunchedEffect
        val chapter = speech.chapter ?: return@LaunchedEffect
        val speechBook = speech.bookId ?: return@LaunchedEffect
        if (speech.playing && (speechBook != target.bookId || chapter != target.chapter)) {
            vm.followSpeechChapter(speechBook, chapter, speech.verse ?: 1)
        }
    }

    LaunchedEffect(currentReader, speech.playing, speech.chapter, speech.verse, vm.speechFollowEnabled) {
        val reader = currentReader ?: return@LaunchedEffect
        val verse = speech.verse ?: return@LaunchedEffect
        if (!vm.speechFollowEnabled || !speech.playing || speech.bookId != reader.book.id ||
            speech.chapter != reader.chapter || reader.primary.none { it.verse == verse }
        ) return@LaunchedEffect
        val visible = listState.layoutInfo.visibleItemsInfo.any { item ->
            readerVerseAtItemIndex(reader, item.index) == verse &&
                item.offset >= 0 && item.offset + item.size <= listState.layoutInfo.viewportEndOffset
        }
        if (!visible) {
            val index = readerTargetItemIndex(reader, verse)
            listState.animateScrollToItem((index - 1).coerceAtLeast(0))
        }
    }

    DisposableEffect(lifecycleOwner, loaded, currentReader) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                val reader = currentReader
                val verse = latestVisibleVerse
                if (loaded && reader != null && verse != null) {
                    vm.onVisibleVerseChanged(reader.book.id, reader.chapter, verse)
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            val reader = currentReader
            val verse = latestVisibleVerse
            if (loaded && reader != null && verse != null) {
                vm.onVisibleVerseChanged(reader.book.id, reader.chapter, verse)
            }
        }
    }

    LaunchedEffect(speech.error) {
        when (speech.error) {
            SpeechError.LANGUAGE -> Toast.makeText(context, R.string.speech_language_missing, Toast.LENGTH_LONG).show()
            SpeechError.ENGINE -> Toast.makeText(context, R.string.speech_engine_missing, Toast.LENGTH_LONG).show()
            null -> Unit
        }
    }

    fun translationFor(verse: Verse): String? =
        vm.reader?.secondary?.firstOrNull { it.verse == verse.verse }?.text

    fun formatted(verse: Verse): String {
        val reference = vm.reference(target.bookId, target.chapter, verse.verse)
        val translation = translationFor(verse)
        return buildString {
            append(verse.text)
            if (!translation.isNullOrBlank()) {
                append("\n\n")
                append(translation)
            }
            append("\n\n— ")
            append(reference)
        }
    }

    fun copyText(value: String) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("Scripture", value))
        Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    fun shareVerse(verse: Verse) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, formatted(verse))
        }
        context.startActivity(shareChooser(intent))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                val title = book?.let { currentBook ->
                    if (edition?.isQuran == true) {
                        stringResource(R.string.surah_title_numbered, currentBook.sort, vm.bookName(currentBook))
                    } else {
                        "${vm.bookName(currentBook)} ${target.chapter}"
                    }
                }.orEmpty()
                val selection = pick
                if (ui != null && selection != null) {
                    val rows = ui.primary.filter { it.verse in selection.ids }
                    QuickMarkBar(
                        pick = selection,
                        onPick = { pick = it },
                        onColor = { color -> vm.tools.highlight(ui.edition, rows, color); pick = null },
                        onBookmark = {
                            pendingRibbon = rows.firstOrNull { it.verse !in ui.bookmarked }?.verse
                            vm.bookmarkSelection(rows)
                            pick = null
                        },
                        onCopy = { copyText(rows.joinToString("\n\n") { formatted(it) }); pick = null },
                    )
                } else ReaderTopBar(
                    title = title,
                    bible = edition?.isQuran == false,
                    chromeVisible = chromeVisible,
                    rightToLeft = edition?.primaryVersionId == 6,
                    speechActive = speech.playing || speech.paused || speech.loading,
                    followEnabled = vm.speechFollowEnabled,
                    onBack = ::readerBack,
                    onSearch = {
                        saveVisiblePosition()
                        vm.searchInChapter(target.bookId, target.chapter)
                    },
                    onTools = { panel=Panel.Menu },
                    onCompare = { panel=Panel.Parallel },
                    onToggleFollow = vm::toggleSpeechFollow,
                )
            },
            bottomBar = {
                AnimatedVisibility(
                    visible = chromeVisible || speech.playing || speech.paused || speech.loading,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut(),
                ) {
                    ReaderBottomBar(
                        prev = ui?.prev,
                        next = ui?.next,
                        chapterMode = speech.chapterMode && (speech.playing || speech.paused || speech.loading),
                        speechPlaying = speech.playing,
                        speechReady = readyToPlay && !speech.loading,
                        speechLoading = speech.loading,
                        audioStatus = if (speech.remote && (speech.playing || speech.paused || speech.loading)) {
                            stringResource(AudioPlaybackMode.fromId(speech.remoteSource).label())
                        } else {
                            null
                        },
                        readingVerse = speech.verse,
                        readingChapter = if (ui?.edition?.isQuran == true) speech.bookId?.minus(1000) else speech.chapter,
                        onListen = vm::speakChapter,
                        onPrev = { ui?.prev?.let { vm.replaceChapter(it.bookId, it.chapter, NavigationMotion.BACK) } },
                        onNext = { ui?.next?.let { vm.replaceChapter(it.bookId, it.chapter) } },
                        onChooseAudio = if (ui?.edition?.isQuran == true || ui?.edition?.code in recordedBibles) {
                            { showAudioMode = true }
                        } else {
                            null
                        },
                    )
                }
            },
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                ui?.comparison?.let { other ->
                    ComparisonBar(vm,ui,other)
                }
                revisionEntry?.let { saved ->
                    if (saved.verse == target.focusVerse || target.focusVerse == null) {
                        Surface(
                            modifier = Modifier.fillMaxWidth().clickable { archived = saved },
                            color = MaterialTheme.colorScheme.secondaryContainer,
                        ) {
                            Text(
                                text = stringResource(R.string.revised_since_saved) + " · " +
                                    stringResource(R.string.view_saved_text),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
                if (ui != null && notes.isNotEmpty()) {
                    NotesToggle(notes.size, sideOpen) { showNotes = !showNotes }
                }
                BoxWithConstraints(
                    Modifier.widthIn(max = if (sideOpen) 1080.dp else 760.dp).fillMaxWidth().weight(1f),
                ) {
                    val sideWidth = (maxWidth * .36f).coerceIn(110.dp, 320.dp)
                    if (ui == null) {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    } else Row(Modifier.fillMaxSize()) {
                        Box(Modifier.weight(1f).fillMaxHeight()) {
                            val arabic = ui.edition.isQuran && ui.edition.primaryVersionId == 6
                            val translations = ui.secondary?.associateBy { it.verse }.orEmpty()
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize().testTag("readerList").chapterSwipeGesture(
                                    key = "${ui.edition.id}:${ui.book.id}:${ui.chapter}",
                                    enabled = pick == null,
                                    onHold = { y ->
                                        // Only the text portion of a row can start selection, never the artwork.
                                        val layout = listState.layoutInfo
                                        val held = layout.visibleItemsInfo.firstOrNull { item ->
                                            val n = item.key as? Int ?: return@firstOrNull false
                                            val height = verseHeights[n] ?: return@firstOrNull false
                                            val bottom = item.offset + item.size + layout.beforeContentPadding
                                            y >= bottom - height && y < bottom
                                        }?.key as? Int
                                        if (held != null) {
                                            selected = null
                                            pick = VersePick(held)
                                            chromeVisible = true
                                        }
                                    },
                                    onPrevious = { ui.prev?.let { vm.replaceChapter(it.bookId, it.chapter, NavigationMotion.BACK) } },
                                    onNext = { ui.next?.let { vm.replaceChapter(it.bookId, it.chapter) } },
                                ),
                                contentPadding = PaddingValues(
                                    horizontal = if (sideOpen) 3.dp else 14.dp,
                                    vertical = if (arabic) 4.dp else 8.dp,
                                ),
                            ) {
                                if (arabic) ui.bismillah?.let { text ->
                                    item(key = "bismillah") { Bismillah(text, vm.fontSize, vm.readingFont.family) }
                                }
                                items(ui.primary, key = { it.verse }) { verse ->
                                    if (!ui.edition.isQuran) {
                                        when {
                                            verse.hasMercySeatHeading() -> MercySeatHeading()
                                            verse.hasIncenseAltarHeading() -> IncenseAltarHeading()
                                        }
                                    }
                                    val n = verse.verse
                                    val checked = pick?.ids?.contains(n)
                                    val modifier = Modifier.onSizeChanged { verseHeights[n] = it.height }
                                        .testTag("verse-$n").semantics { if (checked != null) this.selected = checked }
                                    val tap: () -> Unit = {
                                        chromeVisible = true
                                        val selection = pick
                                        if (selection == null) selected = verse else pick = selection.tap(n, ui.primary)
                                    }
                                    if (arabic) QuranAyahRow(
                                        modifier = modifier,
                                        entry = entries[n],
                                        checked = checked,
                                        verse = verse,
                                        translation = comparisonText(ui, translations[n]),
                                        markedColor = vm.tools.color(ui.edition.code, verse),
                                        fontSize = vm.fontSize,
                                        fontFamily = vm.readingFont.family,
                                        isSelected = checked == true || selected?.verse == n || jumpVerse == n,
                                        isSpeaking = isSpeechVerse(speech, ui.book.id, ui.chapter, n),
                                        onClick = tap,
                                    ) else VerseRow(
                                        modifier = modifier,
                                        entry = entries[n],
                                        checked = checked,
                                        verse = verse,
                                        translation = comparisonText(ui, translations[n]),
                                        markedColor = vm.tools.color(ui.edition.code, verse),
                                        fontSize = vm.fontSize,
                                        fontFamily = vm.readingFont.family,
                                        isSelected = checked == true || selected?.verse == n || jumpVerse == n,
                                        isSpeaking = isSpeechVerse(speech, ui.book.id, ui.chapter, n),
                                        onClick = tap,
                                    )
                                }
                                item { Spacer(Modifier.height(120.dp)) }
                            }
                            val spoken = speech.verse
                            if (spoken != null && isSpeechVerse(speech, ui.book.id, ui.chapter, spoken)) {
                                key(ui.edition.id, ui.book.id, ui.chapter) {
                                    VerseLight(listState, spoken, verseHeights, Modifier.matchParentSize())
                                }
                            }
                            pendingRibbon?.let { verse ->
                                if (verse in ui.bookmarked) key(verse) {
                                    BookmarkRibbon(Modifier.align(Alignment.TopEnd).padding(end = 5.dp)) {
                                        pendingRibbon = null
                                    }
                                }
                            }
                        }
                        if (sideOpen) NotesColumn(
                            notes = notes,
                            focus = jumpVerse ?: visibleVerse,
                            modifier = Modifier.width(sideWidth).fillMaxHeight(),
                            onJump = { n ->
                                scope.launch {
                                    listState.animateScrollToItem(readerTargetItemIndex(ui, n))
                                    jumpVerse = n
                                    chromeVisible = true
                                }
                            },
                            onEdit = { n -> noteTarget = ui.primary.firstOrNull { it.verse == n } },
                        )
                    }
                }
            }
        }

        val current = selected
        if (current != null) {
            val marked = ui?.bookmarked?.contains(current.verse) == true
            val translation = translationFor(current)

            Box(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.3f))
                        .clickable { selected = null },
                )
                Surface(
                    modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth(),
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                ) {
                    Column(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .verticalScroll(rememberScrollState())
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) { /* consume taps so they do not reach the scrim */ }
                            .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 8.dp),
                    ) {
                        Text(
                            text = vm.reference(target.bookId, target.chapter, current.verse),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(6.dp))
                        if (edition?.primaryVersionId == 6) {
                            Text(
                                text = current.text,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = vm.readingFont.family,
                                    textDirection = TextDirection.Rtl,
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Right,
                            )
                            if (!translation.isNullOrBlank()) {
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = translation,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        } else {
                            Text(
                                text = current.text,
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = vm.readingFont.family),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            val playingHere = isSpeechVerse(speech, current.bookId, current.chapter, current.verse)
                            TextButton(onClick = { vm.speakVerse(current) }, enabled = readyToPlay) {
                                Icon(
                                    if (speech.playing && playingHere) {
                                        Icons.Filled.Pause
                                    } else {
                                        Icons.Filled.PlayArrow
                                    },
                                    contentDescription = null,
                                )
                                Text(stringResource(when {
                                    speech.playing && playingHere -> R.string.pause_speech
                                    speech.paused && playingHere -> R.string.resume_speech
                                    else -> R.string.listen_verse
                                }))
                            }
                            if (speech.playing || speech.paused) {
                                IconButton(onClick = { vm.stopSpeech() }) {
                                    Icon(Icons.Filled.Stop, contentDescription = stringResource(R.string.stop_speech))
                                }
                            }
                            TextButton(onClick = { selected = null }) {
                                Icon(Icons.Filled.Close, contentDescription = null)
                                Text(stringResource(R.string.close))
                            }
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            TextButton(onClick = {
                                pendingRibbon = if (marked) null else current.verse
                                vm.toggleBookmark(current)
                                selected = null
                            }) {
                                Text(stringResource(if (marked) R.string.remove_bookmark else R.string.bookmark))
                            }
                            TextButton(onClick = {
                                noteTarget = current
                                selected = null
                            }) {
                                Text(stringResource(R.string.note))
                            }
                            TextButton(onClick = {
                                copyText(formatted(current))
                                selected = null
                            }) {
                                Text(stringResource(R.string.copy))
                            }
                            TextButton(onClick = {
                                shareVerse(current)
                                selected = null
                            }) {
                                Text(stringResource(R.string.share))
                            }
                        }
                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceEvenly) {
                            TextButton({ pick = VersePick(current.verse); selected = null }) {
                                Text(stringResource(R.string.pick_verses))
                            }
                            TextButton({rangeStart=current;selected=null}) {Text(stringResource(R.string.mark_range))}
                            TextButton({panel=Panel.Study;selected=null}) {Text(stringResource(R.string.study))}
                        }
                    }
                }
            }
        }
    }

    val pendingNote = noteTarget
    if (pendingNote != null) {
        val existingNote = vm.bookmarkFor(target.bookId, target.chapter, pendingNote.verse)?.note
        var confirmDelete by remember(pendingNote) { mutableStateOf(false) }
        var note by remember(pendingNote) {
            mutableStateOf(vm.bookmarkFor(target.bookId, target.chapter, pendingNote.verse)?.note.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { noteTarget = null },
            title = { Text(stringResource(R.string.note) + " · " + vm.reference(target.bookId, target.chapter, pendingNote.verse)) },
            text = {
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text(stringResource(R.string.note_hint)) },
                    minLines = 3,
                )
            },
            confirmButton = {
                Row {
                    if (!existingNote.isNullOrBlank()) {
                        TextButton(onClick = { confirmDelete = true }) {
                            Text(stringResource(R.string.delete_note))
                        }
                    }
                    TextButton(onClick = {
                        if (note.isBlank() && !existingNote.isNullOrBlank()) {
                            confirmDelete = true
                        } else {
                            vm.saveNote(pendingNote, note)
                            noteTarget = null
                        }
                    }) {
                        Text(stringResource(R.string.save))
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { noteTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
        if (confirmDelete) {
            AlertDialog(
                onDismissRequest = { confirmDelete = false },
                title = { Text(stringResource(R.string.delete_note)) },
                text = {
                    Text(stringResource(if (vm.bookmarkFor(target.bookId, target.chapter, pendingNote.verse)?.bookmarked == true) {
                        R.string.delete_note_confirm
                    } else {
                        R.string.delete_note_confirm_empty
                    }))
                },
                confirmButton = {
                    TextButton(onClick = {
                        vm.saveNote(pendingNote, null)
                        noteTarget = null
                    }) { Text(stringResource(R.string.delete_note)) }
                },
                dismissButton = {
                    TextButton(onClick = { confirmDelete = false }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
    }

    if (showAudioMode) {
        AudioModeDialog(
            editionCode = ui?.edition?.code,
            selected = vm.audioMode,
            voices = vm.availableVoices,
            checking = vm.checkingVoices(ui?.edition?.code),
            onCheck = { ui?.edition?.let { vm.loadVoices(it.code, online = true) } },
            onSelect = {
                vm.selectAudioMode(it)
                showAudioMode = false
            },
            onDismiss = { showAudioMode = false },
        )
    }

    archived?.let { entry ->
        BookmarkDetailDialog(entry = entry, onDismiss = { archived = null })
    }
}

internal fun shareChooser(target: Intent): Intent =
    Intent.createChooser(target, null).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/**
 * LazyColumn item index for [focusVerse], accounting for the optional Bismillah header that
 * precedes the verses in the Arabic Quran reader. Missing focus falls back to the chapter top.
 */
internal fun readerTargetItemIndex(reader: ReaderUi, focusVerse: Int?): Int {
    val verseIndex = focusVerse?.let { focus -> reader.primary.indexOfFirst { it.verse == focus } } ?: -1
    if (verseIndex < 0) return 0
    return verseIndex + if (reader.bismillah != null) 1 else 0
}

internal fun readerVerseAtItemIndex(reader: ReaderUi, itemIndex: Int): Int? {
    val offset = if (reader.bismillah != null) 1 else 0
    return reader.primary.getOrNull(itemIndex - offset)?.verse
}

internal fun isSpeechVerse(state: SpeechState, bookId: Int, chapter: Int, verse: Int): Boolean =
    (state.playing || state.paused) && state.bookId == bookId && state.chapter == chapter && state.verse == verse

private fun Modifier.chapterSwipeGesture(
    key: String,
    enabled: Boolean,
    onHold: (Float) -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
): Modifier = pointerInput(key, enabled) {
    if (!enabled) return@pointerInput
    val triggerDistance = 56.dp.toPx()
    val slop = viewConfiguration.touchSlop
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val held = awaitLongPressOrCancellation(down.id) ?: return@awaitEachGesture
        var moved = false
        // Intercept only after a hold. An ordinary tap still belongs to the verse button.
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.singleOrNull { it.id == held.id } ?: break
            if (change.isConsumed || event.changes.size > 1) break
            change.consume()
            val delta = change.position - held.position
            if (delta.getDistance() > slop) moved = true
            if (!change.pressed) {
                if (abs(delta.x) >= triggerDistance && abs(delta.x) > abs(delta.y) * 1.2f) {
                    if (delta.x < 0) onNext() else onPrevious()
                } else if (!moved) {
                    onHold(held.position.y)
                }
                break
            }
        }
    }
}

@Composable
private fun Bismillah(text: String, fontSize: Int, fontFamily: FontFamily) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp)) {
        Text(
            text = text,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = fontFamily,
                fontSize = (fontSize + 4).sp,
                lineHeight = ((fontSize + 4) * 1.8f).sp,
                textDirection = TextDirection.Rtl,
            ),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
    }
}

/** Keep a fixed gutter so following playback never reflows the text. */
@Composable
private fun Modifier.verseHighlight(speaking: Boolean, selected: Boolean): Modifier {
    if (!speaking && !selected) return this
    val colors = MaterialTheme.colorScheme
    if (speaking) return background(colors.tertiaryContainer, RoundedCornerShape(8.dp))
    val mark = colors.primary
    return background(colors.primaryContainer, RoundedCornerShape(8.dp)).drawBehind {
        val inset = 2.dp.toPx()
        val x = if (layoutDirection == LayoutDirection.Rtl) size.width - inset else inset
        val y = minOf(8.dp.toPx(), size.height / 4)
        drawLine(mark, Offset(x, y), Offset(x, size.height - y), 3.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
private fun numberGutter(fontSize: Int): Dp = with(LocalDensity.current) {
    // Leave room for three digits even at a large system font scale.
    maxOf(verseNumberColumnWidth(fontSize).dp, (verseNumberFontSize(fontSize) * 2f).sp.toDp() + 5.dp)
}

@Composable
private fun VerseNumber(number: Int, fontSize: Int, modifier: Modifier, entry: Bookmark?, checked: Boolean?) {
    Column(modifier) {
        VerseNumberLabel(number, fontSize)
        if (checked != null) {
            Icon(
                if (checked) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                null, Modifier.size(17.dp), tint = MaterialTheme.colorScheme.primary,
            )
        } else if (entry != null) {
            SavedGlyphs(entry.bookmarked, !entry.note.isNullOrBlank())
        }
    }
}

@Composable
private fun VerseNumberLabel(number: Int, fontSize: Int) {
    val size = verseNumberFontSize(fontSize)
    Text(
        text = number.toString(),
        style = MaterialTheme.typography.labelSmall.copy(
            fontFamily = FontFamily.Serif,
            fontWeight = FontWeight.SemiBold,
            fontSize = size.sp,
            lineHeight = (size * 1.25f).sp,
        ),
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun QuranAyahRow(
    modifier: Modifier,
    entry: Bookmark?,
    checked: Boolean?,
    markedColor: Int,
    verse: Verse,
    translation: String?,
    fontSize: Int,
    fontFamily: FontFamily,
    isSelected: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
) {
    val numberWidth = numberGutter(fontSize)
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(markerColor(markedColor),RoundedCornerShape(8.dp))
            .verseHighlight(isSpeaking, isSelected)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            VerseNumber(
                entry = entry,
                checked = checked,
                number = verse.verse,
                fontSize = fontSize,
                modifier = Modifier.width(numberWidth).padding(top = (fontSize * 0.45f).dp),
            )
            Text(
                text = verse.text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = fontFamily,
                    fontSize = (fontSize + 6).sp,
                    lineHeight = ((fontSize + 6) * 1.9f).sp,
                    textDirection = TextDirection.Rtl,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Right,
            )
        }
        if (!translation.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            ParallelVerse(translation, fontSize, fontFamily, Modifier.padding(start = numberWidth, end = 4.dp))
        }
    }
}

@Composable
private fun ParallelVerse(text: String, fontSize: Int, family: FontFamily, modifier: Modifier = Modifier) {
    val rule = MaterialTheme.colorScheme.tertiary.copy(alpha = .45f)
    val sizeSp = (fontSize - 1).coerceAtLeast(13)
    Text(
        text = text,
        modifier = modifier.fillMaxWidth().drawBehind {
            val x = if (layoutDirection == LayoutDirection.Rtl) size.width else 0f
            val inset = 4.dp.toPx()
            drawLine(rule, Offset(x, inset), Offset(x, size.height - inset), 1.dp.toPx())
        }.padding(start = 10.dp, bottom = 4.dp),
        style = MaterialTheme.typography.bodyMedium.copy(
            textDirection = TextDirection.Content,
            fontFamily = family,
            fontSize = sizeSp.sp,
            lineHeight = (sizeSp * 1.62f).sp,
        ),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun VerseRow(
    modifier: Modifier,
    entry: Bookmark?,
    checked: Boolean?,
    translation: String?,
    markedColor: Int,
    verse: Verse,
    fontSize: Int,
    fontFamily: FontFamily,
    isSelected: Boolean,
    isSpeaking: Boolean,
    onClick: () -> Unit,
) {
    val numberWidth = numberGutter(fontSize)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(markerColor(markedColor),RoundedCornerShape(8.dp))
            .verseHighlight(isSpeaking, isSelected)
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = if (verse.paragraphStart) 10.dp else 4.dp),
    ) {
        VerseNumber(
            entry = entry,
            checked = checked,
            number = verse.verse,
            fontSize = fontSize,
            modifier = Modifier.width(numberWidth).padding(top = (fontSize * 0.22f).dp),
        )
        Column(Modifier.weight(1f)) {
            Text(
                text = verse.text,
                style = MaterialTheme.typography.bodyLarge.copy(
                    textDirection = TextDirection.Content,
                    fontFamily = fontFamily,
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.7f).sp,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Justify,
            )
            if (!translation.isNullOrBlank()) {
                Spacer(Modifier.height(6.dp))
                ParallelVerse(translation, fontSize, fontFamily)
            }
        }
    }
}

internal fun verseNumberFontSize(fontSize: Int): Float = (fontSize * 0.68f).coerceAtLeast(12f)

internal fun verseNumberColumnWidth(fontSize: Int): Float = (fontSize * 1.8f).coerceAtLeast(32f)

internal fun AudioPlaybackMode.label() = when (this) {
    AudioPlaybackMode.AUTO -> R.string.audio_auto
    AudioPlaybackMode.ROCK -> R.string.audio_rock
    AudioPlaybackMode.SHEPHERD -> R.string.audio_shepherd
    AudioPlaybackMode.MUSIC -> R.string.audio_music
    AudioPlaybackMode.KJV -> R.string.audio_kjv
    AudioPlaybackMode.KJV_MUSIC -> R.string.audio_kjv_music
    AudioPlaybackMode.WEB -> R.string.audio_web
    AudioPlaybackMode.GHAMDI -> R.string.audio_ghamdi
    AudioPlaybackMode.ZH_SERENA, AudioPlaybackMode.EN_SERENA -> R.string.audio_serena
    AudioPlaybackMode.ZH_UNCLEFU -> R.string.audio_unclefu
    AudioPlaybackMode.EN_AIDEN, AudioPlaybackMode.ASV -> R.string.audio_aiden
    AudioPlaybackMode.EN_RYAN, AudioPlaybackMode.YLT -> R.string.audio_ryan
    AudioPlaybackMode.DEVICE -> R.string.audio_device
}

@Composable
internal fun AudioModeDialog(
    editionCode: String?,
    selected: AudioPlaybackMode,
    voices: Set<QuranVoice>,
    checking: Boolean,
    onCheck: () -> Unit,
    onSelect: (AudioPlaybackMode) -> Unit,
    onDismiss: () -> Unit,
) {
    val translatedVoices = QuranVoice.entries.filter { it.edition == editionCode }
    val modes = when (editionCode) {
        "cuv" -> listOf(
            AudioPlaybackMode.AUTO,
            AudioPlaybackMode.ROCK,
            AudioPlaybackMode.SHEPHERD,
            AudioPlaybackMode.MUSIC,
            AudioPlaybackMode.DEVICE,
        )
        "kjv" -> listOf(
            AudioPlaybackMode.AUTO,
            AudioPlaybackMode.KJV,
            AudioPlaybackMode.KJV_MUSIC,
            AudioPlaybackMode.DEVICE,
        )
        "web" -> listOf(AudioPlaybackMode.AUTO, AudioPlaybackMode.WEB, AudioPlaybackMode.DEVICE)
        "asv" -> listOf(AudioPlaybackMode.ASV, AudioPlaybackMode.DEVICE)
        "ylt" -> listOf(AudioPlaybackMode.YLT, AudioPlaybackMode.DEVICE)
        "quran_ar", "quran_literal_zh", "quran_deepseek_zh", "quran_literal_en", "quran_ds_en" ->
            translatedVoices.filter { it in voices }.map { AudioPlaybackMode.fromId(it.key) } +
                listOf(AudioPlaybackMode.GHAMDI, AudioPlaybackMode.DEVICE)
        else -> listOf(AudioPlaybackMode.AUTO, AudioPlaybackMode.DEVICE)
    }
    val displayedSelection = selected.takeIf { it in modes } ?: AudioPlaybackMode.AUTO
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.choose_audio)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                modes.forEach { mode ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(mode) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        RadioButton(selected = displayedSelection == mode, onClick = { onSelect(mode) })
                        Text(stringResource(mode.label()))
                    }
                }
                if (translatedVoices.any { it !in voices }) {
                    TextButton(onClick = onCheck, enabled = !checking) {
                        Text(stringResource(if (checking) R.string.audio_checking else R.string.audio_check_voices))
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
private fun ReaderBottomBar(
    prev: ChapterRef?,
    next: ChapterRef?,
    chapterMode: Boolean,
    speechPlaying: Boolean,
    speechReady: Boolean,
    speechLoading: Boolean,
    audioStatus: String?,
    readingVerse: Int?,
    readingChapter: Int?,
    onListen: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onChooseAudio: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    Column(
        modifier = Modifier.fillMaxWidth().background(colors.surface).navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalDivider(color = colors.tertiary.copy(alpha = .42f))
        val readingStatus = readingVerse?.let {
            stringResource(R.string.now_reading, readingChapter ?: 1, it)
        }
        val status = when {
            audioStatus != null && readingStatus != null -> "$audioStatus · $readingStatus"
            else -> audioStatus ?: readingStatus
        }
        if (status != null) {
            Text(
                text = status,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 7.dp),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelMedium,
                color = colors.primary,
            )
        }
        Row(
            modifier = Modifier.widthIn(max = 660.dp).fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onPrev, enabled = prev != null, modifier = Modifier.weight(1f)) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                Text(
                    text = prev?.label ?: stringResource(R.string.previous_chapter),
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Surface(
                shape = CircleShape,
                color = colors.surfaceContainerLow,
                border = BorderStroke(1.dp, colors.tertiary.copy(alpha = .45f)),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (speechLoading) {
                        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                        }
                    } else {
                        FilledIconButton(onClick = onListen, enabled = speechReady) {
                            Icon(
                                when {
                                    chapterMode && speechPlaying -> Icons.Filled.Pause
                                    chapterMode -> Icons.Filled.PlayArrow
                                    else -> Icons.AutoMirrored.Filled.VolumeUp
                                },
                                contentDescription = stringResource(when {
                                    chapterMode && speechPlaying -> R.string.pause_speech
                                    chapterMode -> R.string.resume_speech
                                    else -> R.string.listen_chapter
                                }),
                            )
                        }
                    }
                    if (onChooseAudio != null) {
                        IconButton(onClick = onChooseAudio) {
                            Icon(
                                Icons.Filled.ArrowDropDown,
                                contentDescription = stringResource(R.string.choose_audio),
                                tint = colors.primary,
                            )
                        }
                    }
                }
            }
            TextButton(onClick = onNext, enabled = next != null, modifier = Modifier.weight(1f)) {
                Text(
                    text = next?.label ?: stringResource(R.string.next_chapter),
                    modifier = Modifier.weight(1f, fill = false),
                    maxLines = 2,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                )
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
            }
        }
    }
}
