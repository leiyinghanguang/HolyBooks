package com.kjvbible.reader.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.kjvbible.reader.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChaptersScreen(vm: BibleViewModel, bookId: Int) {
    val book = vm.books.firstOrNull { it.id == bookId }
    val chapters = (1..(book?.chapters ?: 0)).toList()
    val edition = vm.activeEdition
    val saved = remember(vm.bookmarks, edition?.code, bookId) {
        vm.bookmarks.filter { it.editionCode == edition?.code && it.bookId == bookId }
    }
    val marks = remember(edition?.code, bookId, vm.tools.markRevision) {
        vm.tools.markedChapters(edition?.code.orEmpty(), bookId)
    }
    val totals = saved.counts(marks.values.sum())
    val byChapter = remember(saved, marks) {
        val entries = saved.groupBy { it.chapter }
        (entries.keys + marks.keys).associateWith { n -> entries[n].orEmpty().counts(marks[n] ?: 0) }
    }
    val stories = if (edition?.isQuran == false) bibleStoriesForBook(bookId) else emptyList()
    val storyLanguage = edition?.language
    var zoomedStory by remember { mutableStateOf<BibleStory?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            IndexTopBar {
                TopAppBar(
                    title = {
                        Text(
                            text = edition?.displayName.orEmpty(),
                            style = MaterialTheme.typography.titleLarge.copy(fontSize = 19.sp, fontWeight = FontWeight.Bold),
                            maxLines = 2, overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = { vm.back() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.primary,
                        navigationIconContentColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ) {
                Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
                    Button(
                        onClick = { vm.searchInBook(bookId) },
                        enabled = book != null,
                        modifier = Modifier.widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp),
                    ) {
                        Icon(Icons.Filled.Search, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.search_this_book))
                    }
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            IndexPaper {
                val scale = LocalDensity.current.fontScale.coerceAtLeast(1f)
                val bible = edition?.isQuran == false
                val curtainWidth = if (!bible) 0.dp else if (maxWidth >= 704.dp) 18.dp else 12.dp
                val frame = if (bible) Modifier.bibleCurtains(curtainWidth) else Modifier
                // Keep the usual column count where the 5 dp gutters still leave
                // a full-size touch target on either side of each number.
                val columns = minOf(
                    maxWidth / (66.dp * scale),
                    (maxWidth - curtainWidth * 2) / (60.dp * scale),
                ).toInt().coerceIn(1, 10)
                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("chapterList"),
                    contentPadding = PaddingValues(bottom = 18.dp),
                ) {
                    item(key = "chapter-heading") {
                        ClothPanel(edition?.isQuran == true, Modifier.testTag("chapterBanner"), squareBottom = true) {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(
                                    if (bible) PaddingValues(top = 6.dp) else PaddingValues(vertical = 12.dp),
                                ),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                            ) {
                                Text(
                                    text = book?.let(vm::bookName).orEmpty(),
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = pluralStringResource(R.plurals.chapter_count, chapters.size, chapters.size),
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center,
                                )
                                if (bible) ChapterOrnaments()
                            }
                        }
                    }
                    if (totals.any) item(key = "chapter-legend") { ChapterLegend(totals, frame) }
                    items(chapters.chunked(columns), key = { it.first() }) { row ->
                        // Keep the spacing inside the cloth, including the last partial row.
                        val bottom = if (row.last() == chapters.size) 9.dp else 0.dp
                        Row(frame.fillMaxWidth().padding(top = 9.dp, bottom = bottom)) {
                            row.forEach { chapter ->
                                val opening = vm.screen as? Screen.Reader
                                ChapterNumber(chapter, Modifier.weight(1f), opening?.bookId == bookId && opening.chapter == chapter, byChapter[chapter]) {
                                    if (vm.screen == Screen.Chapters(bookId)) vm.openChapter(bookId, chapter)
                                }
                            }
                            val empty = columns - row.size
                            if (empty > 0) Spacer(Modifier.weight(empty.toFloat()))
                        }
                    }
                    if (bible && chapters.isNotEmpty()) {
                        item(key = "chapter-hem") { WovenEdge(Modifier.fillMaxWidth(), teal = false) }
                    }
                    if (stories.isNotEmpty()) {
                        item(key = "story-gallery-heading") {
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(start = 14.dp, end = 14.dp, top = 22.dp, bottom = 4.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.bible_story_gallery),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                                GiltRule(Modifier.fillMaxWidth().padding(top = 2.dp))
                            }
                        }
                        items(
                            items = stories,
                            key = { story -> "story-${story.id}" },
                        ) { story ->
                            BibleStoryCard(
                                story = story,
                                language = storyLanguage,
                                onClick = { zoomedStory = story },
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp).padding(top = 9.dp),
                            )
                        }
                    }
                }
            }
        }
    }
    zoomedStory?.let { story ->
        StoryFullScreen(
            story = story,
            language = storyLanguage,
            onDismiss = { zoomedStory = null },
        )
    }
}

@Composable
private fun ChapterNumber(chapter: Int, modifier: Modifier, opening: Boolean, marks: AnnotationCounts?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = modifier.padding(horizontal = 5.dp).testTag("chapterNumber-$chapter"),
        shape = RoundedCornerShape(5.dp),
        color = if (marks == null) colors.surface else colors.tertiaryContainer.copy(alpha = .66f),
        border = BorderStroke(1.dp, if (marks == null) colors.outline else colors.tertiary),
        shadowElevation = 1.dp,
    ) {
        Box(
            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).padding(3.dp)
                .border(1.dp, colors.outlineVariant, RoundedCornerShape(2.dp))
                .traceChapterEdge(opening),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = chapter.toString(),
                modifier = Modifier.padding(vertical = 9.dp),
                style = MaterialTheme.typography.titleLarge.copy(fontSize = 21.sp, fontWeight = FontWeight.Bold),
                color = colors.primary,
            )
            if (marks != null) ChapterBadges(chapter, marks)
        }
    }
}

@Composable
internal fun BibleStoryCard(
    story: BibleStory,
    language: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val title = story.title(language)
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        tonalElevation = 1.dp,
    ) {
        Column {
            StoryArtwork(
                story = story,
                title = title,
                modifier = Modifier.fillMaxWidth(),
            )
            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 13.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.chapter_reference, story.chapters),
                    modifier = Modifier.padding(top = 5.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun StoryArtwork(
    story: BibleStory,
    title: String,
    modifier: Modifier = Modifier,
) {
    val image = rememberStoryImage(story)
    Box(
        modifier = modifier
            .aspectRatio(story.aspectRatio)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        image?.let { bitmap ->
            Image(
                bitmap = bitmap,
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp)),
            )
        }
    }
}

@Composable
private fun rememberStoryImage(story: BibleStory): ImageBitmap? {
    val context = LocalContext.current
    val image by produceState<ImageBitmap?>(
        initialValue = StoryImageCache.get(story.assetPath)?.asImageBitmap(),
        key1 = story.assetPath,
    ) {
        if (value == null) {
            value = withContext(Dispatchers.IO) {
                val cached = StoryImageCache.get(story.assetPath)
                if (cached != null) {
                    cached.asImageBitmap()
                } else {
                    runCatching {
                        context.assets.open(story.assetPath).use { stream ->
                            BitmapFactory.decodeStream(stream)?.also { bitmap ->
                                StoryImageCache.put(story.assetPath, bitmap)
                            }?.asImageBitmap()
                        }
                    }.getOrNull()
                }
            }
        }
    }
    return image
}

@Composable
internal fun StoryFullScreen(
    story: BibleStory,
    language: String?,
    onDismiss: () -> Unit,
) {
    val title = story.title(language)
    val reference = stringResource(R.string.chapter_reference, story.chapters)
    val image = rememberStoryImage(story)
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
            if (image != null) {
                ZoomableStoryImage(
                    image = image,
                    contentDescription = title,
                    aspectRatio = story.aspectRatio,
                )
            } else {
                androidx.compose.material3.CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                    color = Color.White,
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = .58f))
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(R.string.close),
                        tint = Color.White,
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        color = Color.White,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = reference,
                        color = Color.White.copy(alpha = .72f),
                        style = MaterialTheme.typography.labelSmall,
                    )
                }
            }
            Text(
                text = stringResource(R.string.zoom_hint),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 18.dp)
                    .background(Color.Black.copy(alpha = .56f), RoundedCornerShape(20.dp))
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                color = Color.White.copy(alpha = .86f),
                style = MaterialTheme.typography.labelSmall,
            )
        }
    }
}

@Composable
private fun ZoomableStoryImage(
    image: ImageBitmap,
    contentDescription: String,
    aspectRatio: Float,
) {
    var scale by remember(image) { mutableFloatStateOf(1f) }
    var offset by remember(image) { mutableStateOf(Offset.Zero) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(image) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.01f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    },
                )
            }
            .pointerInput(image) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val newScale = (scale * zoom).coerceIn(1f, 5f)
                    if (newScale <= 1f) {
                        scale = 1f
                        offset = Offset.Zero
                    } else {
                        val fittedWidth = minOf(size.width.toFloat(), size.height.toFloat() * aspectRatio)
                        val fittedHeight = minOf(size.height.toFloat(), size.width.toFloat() / aspectRatio)
                        val maxX = maxOf(0f, (fittedWidth * newScale - size.width) / 2f)
                        val maxY = maxOf(0f, (fittedHeight * newScale - size.height) / 2f)
                        offset = Offset(
                            (offset.x + pan.x).coerceIn(-maxX, maxX),
                            (offset.y + pan.y).coerceIn(-maxY, maxY),
                        )
                        scale = newScale
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            bitmap = image,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
        )
    }
}

private object StoryImageCache : LruCache<String, Bitmap>(24 * 1024 * 1024) {
    override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
}
