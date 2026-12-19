package com.kjvbible.reader.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChaptersScreen(vm: BibleViewModel, bookId: Int) {
    val book = vm.books.firstOrNull { it.id == bookId }
    val chapters = (1..(book?.chapters ?: 0)).toList()
    var expandedChapter by remember(bookId) { mutableStateOf<Int?>(null) }

    Scaffold(
        containerColor = Color.Transparent,
        topBar = {
            TopAppBar(
                title = { Text(book?.let(vm::bookName).orEmpty()) },
                navigationIcon = {
                    IconButton(onClick = { vm.back() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = .96f), tonalElevation = 3.dp) {
                Button(
                    onClick = { vm.searchInBook(bookId) },
                    enabled = book != null,
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Icon(Icons.Filled.Search, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.search_this_book))
                }
            }
        },
    ) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            HolyBackdrop()
            LazyVerticalGrid(
                columns = GridCells.Adaptive(148.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = stringResource(R.string.choose_chapter),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "每一章都留下一幅受造世界的凝视",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        GiltRule(Modifier.fillMaxWidth())
                    }
                }
                items(
                    items = chapters,
                    key = { it },
                    span = { chapter -> if (expandedChapter == chapter) GridItemSpan(maxLineSpan) else GridItemSpan(1) },
                ) { chapter ->
                    ChapterCard(
                        bookId = bookId,
                        chapter = chapter,
                        expanded = expandedChapter == chapter,
                        onExpand = { expandedChapter = if (expandedChapter == chapter) null else chapter },
                        onOpen = { vm.openChapter(bookId, chapter) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ChapterCard(
    bookId: Int,
    chapter: Int,
    expanded: Boolean,
    onExpand: () -> Unit,
    onOpen: () -> Unit,
) {
    val artwork = chapterArtwork(bookId, chapter)
    Card(
        onClick = onExpand,
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .95f)),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = .55f)),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 8.dp else 2.dp),
    ) {
        Column {
            Box {
                ChapterOilPainting(
                    artwork = artwork,
                    modifier = Modifier.fillMaxWidth().aspectRatio(if (expanded) 1.75f else 1.38f),
                )
                Row(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .clip(MaterialTheme.shapes.small)
                        .background(Color(0xD9161118))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.AutoStories, contentDescription = null, tint = Color(0xFFF0C36C))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = stringResource(R.string.chapter_label, chapter),
                        color = Color(0xFFFFE9C0),
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
            if (expanded) {
                Column(Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Text(
                        text = artwork.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = artwork.description,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                    Button(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Filled.AutoStories, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.choose_chapter))
                    }
                }
            }
        }
    }
}

private data class ChapterArtwork(
    val image: Int,
    val title: String,
    val description: String,
)

private fun chapterArtwork(bookId: Int, chapter: Int): ChapterArtwork {
    return when {
        bookId == 1 && chapter == 1 -> ChapterArtwork(R.drawable.chapter_art_new_jerusalem, "光从黑暗中显明", "以晨光、深水与新生的天地表现创造秩序，不描绘上帝本体。")
        bookId == 1 && chapter == 3 -> ChapterArtwork(R.drawable.chapter_art_expulsion, "离开园子的那一刻", "园门、人的羞惭与失落组成堕落之后的叙事意象。")
        bookId == 1 && chapter in 6..9 -> ChapterArtwork(R.drawable.chapter_art_ark, "洪水与方舟", "风暴压境，方舟承载受造物，画面聚焦审判中的保存。")
        bookId == 2 && chapter == 14 -> ChapterArtwork(R.drawable.chapter_art_red_sea, "海中开出道路", "人群、旷野与分开的海水表现出埃及记十四章的紧张与盼望。")
        bookId == 66 -> ChapterArtwork(R.drawable.chapter_art_new_jerusalem, "圣城在光中", "城与光的意象来自启示录末后的盼望，画面不描绘上帝。")
        else -> when ((bookId + chapter) % 4) {
            0 -> ChapterArtwork(R.drawable.chapter_art_ark, "在风暴中守望", "以方舟与远方的天光表现这一章的坚忍与盼望。")
            1 -> ChapterArtwork(R.drawable.chapter_art_red_sea, "旷野中的道路", "以海、山与行路的人群表现被带领的旅程。")
            2 -> ChapterArtwork(R.drawable.chapter_art_expulsion, "园门与选择", "以园门、人物与光影表现人面对选择后的方向。")
            else -> ChapterArtwork(R.drawable.chapter_art_deluge, "洪水之上的天光", "以巨浪、乌云与穿透云层的光表现危难中的盼望。")
        }
    }
}

@Composable
private fun ChapterOilPainting(artwork: ChapterArtwork, modifier: Modifier) {
    Image(
        painter = painterResource(artwork.image),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(MaterialTheme.shapes.large),
    )
}
