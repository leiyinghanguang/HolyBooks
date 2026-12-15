package com.kjvbible.reader.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.ChapterRef
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.data.Verse
import com.kjvbible.reader.tts.SpeechError
import com.kjvbible.reader.ui.theme.ScriptureFont

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReaderScreen(vm: BibleViewModel, target: Screen.Reader) {
    val ui = vm.reader
    val edition = ui?.edition ?: vm.activeEdition
    val book = vm.allBooks.firstOrNull { it.id == target.bookId }
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val speech by vm.speechState.collectAsState()

    var selected by remember(target.bookId, target.chapter) { mutableStateOf<Verse?>(null) }
    var noteTarget by remember(target.bookId, target.chapter) { mutableStateOf<Verse?>(null) }

    DisposableEffect(Unit) {
        onDispose { vm.stopSpeech() }
    }

    LaunchedEffect(target.bookId, target.chapter) {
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

    fun copyVerse(verse: Verse) {
        val manager = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        manager.setPrimaryClip(ClipData.newPlainText("Scripture", formatted(verse)))
        Toast.makeText(context, R.string.copied, Toast.LENGTH_SHORT).show()
    }

    fun shareVerse(verse: Verse) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, formatted(verse))
        }
        context.startActivity(Intent.createChooser(intent, null))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Scaffold(
            containerColor = MaterialTheme.colorScheme.background,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = book?.let(vm::bookName).orEmpty(),
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (edition?.primaryVersionId == 6) {
                                    stringResource(R.string.surah_number, book?.sort ?: 0)
                                } else if (edition?.isQuran == true) {
                                    stringResource(R.string.ayah_count, book?.verseCount ?: 0)
                                } else {
                                    stringResource(R.string.chapter_label, target.chapter)
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    textDirection = if (edition?.primaryVersionId == 6) {
                                        TextDirection.Rtl
                                    } else {
                                        TextDirection.Content
                                    },
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = { vm.back() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    actions = {
                        if (speech.playing || speech.paused) {
                            IconButton(onClick = { vm.stopSpeech() }) {
                                Icon(Icons.Filled.Stop, contentDescription = stringResource(R.string.stop_speech))
                            }
                        }
                        IconButton(onClick = { vm.decreaseFont() }) {
                            Text("A-", style = MaterialTheme.typography.labelLarge)
                        }
                        IconButton(onClick = { vm.increaseFont() }) {
                            Text("A+", style = MaterialTheme.typography.labelLarge)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            },
            bottomBar = {
                ReaderBottomBar(
                    prev = ui?.prev,
                    next = ui?.next,
                    chapterMode = speech.chapterMode && (speech.playing || speech.paused),
                    speechPlaying = speech.playing,
                    speechReady = speech.initialized,
                    readingVerse = speech.verse,
                    onListen = vm::speakChapter,
                    onPrev = { ui?.prev?.let { vm.replaceChapter(it.bookId, it.chapter) } },
                    onNext = { ui?.next?.let { vm.replaceChapter(it.bookId, it.chapter) } },
                )
            },
        ) { padding ->
            if (ui == null) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }
            } else if (ui.edition.isQuran && ui.edition.primaryVersionId == 6) {
                val translations = ui.secondary?.associateBy { it.verse }.orEmpty()
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 4.dp, bottom = 24.dp),
                ) {
                    ui.bismillah?.let { text ->
                        item(key = "bismillah") { Bismillah(text, vm.fontSize) }
                    }
                    items(ui.primary, key = { it.verse }) { verse ->
                        QuranAyahRow(
                            verse = verse,
                            translation = translations[verse.verse]?.text,
                            fontSize = vm.fontSize,
                            isSelected = selected?.verse == verse.verse,
                            onClick = {
                                selected = if (selected?.verse == verse.verse) null else verse
                            },
                        )
                    }
                    item { Spacer(Modifier.height(120.dp)) }
                }
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize().padding(padding),
                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 24.dp),
                ) {
                    items(ui.primary, key = { it.verse }) { verse ->
                        VerseRow(
                            verse = verse,
                            fontSize = vm.fontSize,
                            isSelected = selected?.verse == verse.verse,
                            onClick = {
                                selected = if (selected?.verse == verse.verse) null else verse
                            },
                        )
                    }
                    item { Spacer(Modifier.height(120.dp)) }
                }
            }
        }

        val current = selected
        if (current != null) {
            BackHandler { selected = null }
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
                                    fontFamily = ScriptureFont,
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
                                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = ScriptureFont),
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
                            TextButton(onClick = { vm.speakVerse(current) }, enabled = speech.initialized) {
                                Icon(
                                    if (speech.playing && !speech.chapterMode && speech.verse == current.verse) {
                                        Icons.Filled.Pause
                                    } else {
                                        Icons.Filled.PlayArrow
                                    },
                                    contentDescription = null,
                                )
                                Text(stringResource(when {
                                    speech.playing && !speech.chapterMode && speech.verse == current.verse -> R.string.pause_speech
                                    speech.paused && !speech.chapterMode && speech.verse == current.verse -> R.string.resume_speech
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
                                copyVerse(current)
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
                    }
                }
            }
        }
    }

    val pendingNote = noteTarget
    if (pendingNote != null) {
        var note by remember(pendingNote) {
            mutableStateOf(vm.bookmarkFor(target.bookId, target.chapter, pendingNote.verse)?.note.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { noteTarget = null },
            title = { Text(stringResource(R.string.note)) },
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
                TextButton(onClick = {
                    vm.saveNote(pendingNote, note)
                    noteTarget = null
                }) {
                    Text(stringResource(R.string.save))
                }
            },
            dismissButton = {
                TextButton(onClick = { noteTarget = null }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        )
    }
}

/**
 * LazyColumn item index for [focusVerse], accounting for the optional Bismillah header that
 * precedes the verses in the Arabic Quran reader. Missing focus falls back to the chapter top.
 */
internal fun readerTargetItemIndex(reader: ReaderUi, focusVerse: Int?): Int {
    val verseIndex = focusVerse?.let { focus -> reader.primary.indexOfFirst { it.verse == focus } } ?: -1
    if (verseIndex < 0) return 0
    return verseIndex + if (reader.bismillah != null) 1 else 0
}

@Composable
private fun Bismillah(text: String, fontSize: Int) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 2.dp)) {
        Text(
            text = text,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = ScriptureFont,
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

@Composable
private fun QuranAyahRow(
    verse: Verse,
    translation: String?,
    fontSize: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                RoundedCornerShape(10.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 10.dp),
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Text(
                text = verse.verse.toString(),
                modifier = Modifier.width(32.dp).padding(top = 9.dp),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = verse.text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontFamily = ScriptureFont,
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
            Text(
                text = translation,
                modifier = Modifier.padding(start = 32.dp, end = 4.dp),
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = fontSize.sp,
                    lineHeight = (fontSize * 1.6f).sp,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun VerseRow(
    verse: Verse,
    fontSize: Int,
    isSelected: Boolean,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.secondaryContainer else Color.Transparent,
                RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = if (verse.paragraphStart) 10.dp else 3.dp),
    ) {
        Text(
            text = verse.verse.toString(),
            modifier = Modifier.width(30.dp).padding(top = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = verse.text,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontFamily = ScriptureFont,
                fontSize = fontSize.sp,
                lineHeight = (fontSize * 1.55f).sp,
            ),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Justify,
        )
    }
}

@Composable
private fun ReaderBottomBar(
    prev: ChapterRef?,
    next: ChapterRef?,
    chapterMode: Boolean,
    speechPlaying: Boolean,
    speechReady: Boolean,
    readingVerse: Int?,
    onListen: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    Column {
        if (readingVerse != null) {
            Text(
                text = stringResource(R.string.now_reading, readingVerse),
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
        }
        Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(onClick = onPrev, enabled = prev != null) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = null)
                    Text(
                        text = prev?.label ?: stringResource(R.string.previous_chapter),
                        modifier = Modifier.widthIn(max = 140.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Spacer(Modifier.weight(1f))
                IconButton(onClick = onListen, enabled = speechReady) {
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
                Spacer(Modifier.weight(1f))
                TextButton(onClick = onNext, enabled = next != null) {
                    Text(
                        text = next?.label ?: stringResource(R.string.next_chapter),
                        modifier = Modifier.widthIn(max = 140.dp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
                }
            }
        }
    }
}
