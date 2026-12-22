package com.kjvbible.reader.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Bookmark
import com.kjvbible.reader.data.Verse

/** A range includes only verses present in this edition. Tapping again edits individual choices. */
internal data class VersePick(val ids: Set<Int>, val anchor: Int?) {
    constructor(first: Int) : this(setOf(first), first)

    fun tap(n: Int, rows: List<Verse>): VersePick? {
        if (anchor != null && n != anchor) {
            val range = minOf(anchor, n)..maxOf(anchor, n)
            val inRange = rows.filter { it.verse in range }.map { it.verse }
            return VersePick((ids + inRange - n) + n, null)
        }
        val next = if (n in ids) ids - n else ids + n
        return if (next.isEmpty()) null else VersePick(next, null)
    }
}

internal data class AnnotationCounts(val saved: Int, val notes: Int, val marked: Int = 0) {
    val any get() = saved + notes + marked > 0
}

internal fun List<Bookmark>.counts(marked: Int = 0) =
    AnnotationCounts(count { it.bookmarked }, count { !it.note.isNullOrBlank() }, marked)

@Composable
private fun gold() = if (MaterialTheme.colorScheme.surface.luminance() < .5f) Color(0xFFF3CB7B) else Color(0xFF885308)

@Composable
private fun teal() = if (MaterialTheme.colorScheme.surface.luminance() < .5f) Color(0xFF84D9C5) else Color(0xFF126958)

@Composable
internal fun ChapterLegend(counts: AnnotationCounts, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterHorizontally),
    ) {
        for ((n, label, icon) in listOf(
            Triple(counts.saved, R.string.bookmarks_total, Icons.Default.Bookmark),
            Triple(counts.notes, R.string.notes_total, Icons.Default.Edit),
            Triple(counts.marked, R.string.marks_label, Icons.Default.Brush),
        )) if (n > 0) {
            val tint = when (label) {
                R.string.bookmarks_total -> gold()
                R.string.notes_total -> teal()
                else -> MaterialTheme.colorScheme.primary
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, null, Modifier.size(15.dp), tint = tint)
                Text(" " + stringResource(label) + " " + n, style = MaterialTheme.typography.labelMedium, color = tint)
            }
        }
    }
}

@Composable
internal fun BoxScope.ChapterBadges(chapter: Int, count: AnnotationCounts) {
    if (count.saved > 0) Icon(
        Icons.Default.Bookmark, stringResource(R.string.bookmarks_total),
        Modifier.align(Alignment.TopEnd).size(14.dp).testTag("chapterBookmark-$chapter"), tint = gold(),
    )
    if (count.notes > 0) Icon(
        Icons.Default.Edit, stringResource(R.string.notes_total),
        Modifier.align(Alignment.TopStart).padding(2.dp).size(11.dp).testTag("chapterNote-$chapter"), tint = teal(),
    )
    if (count.marked > 0) Box(
        Modifier.align(Alignment.BottomCenter).padding(bottom = 2.dp)
            .size(14.dp, 2.dp).background(MaterialTheme.colorScheme.primary, CircleShape)
            .testTag("chapterMark-$chapter"),
    )
}

@Composable
internal fun SavedGlyphs(saved: Boolean, note: Boolean, modifier: Modifier = Modifier) {
    if (!saved && !note) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(1.dp)) {
        if (saved) Icon(Icons.Default.Bookmark, stringResource(R.string.bookmarks_total), Modifier.size(13.dp), tint = gold())
        if (note) Icon(Icons.Default.Edit, stringResource(R.string.notes_total), Modifier.size(13.dp), tint = teal())
    }
}

@Composable
internal fun QuickMarkBar(
    pick: VersePick,
    onPick: (VersePick?) -> Unit,
    onColor: (Int) -> Unit,
    onBookmark: () -> Unit,
    onCopy: () -> Unit,
) {
    Column(Modifier.statusBarsPadding().fillMaxWidth().testTag("quickMark")) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton({ onPick(null) }) { Icon(Icons.Default.Close, stringResource(R.string.cancel)) }
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(stringResource(R.string.picked_total, pick.ids.size), style = MaterialTheme.typography.labelLarge)
                FilterChip(pick.anchor != null, { onPick(pick.copy(anchor = pick.ids.last())) }, {
                    Text(stringResource(if (pick.anchor == null) R.string.pick_span else R.string.pick_end))
                }, Modifier.testTag("pickSpan"))
                FilterChip(pick.anchor == null, { onPick(pick.copy(anchor = null)) }, {
                    Text(stringResource(R.string.pick_each))
                }, Modifier.testTag("pickEach"))
            }
            IconButton(onBookmark, Modifier.testTag("savePicked")) {
                Icon(Icons.Default.BookmarkAdd, stringResource(R.string.save_picked), tint = gold())
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            markerPalette.forEachIndexed { index, color ->
                IconButton({ onColor(index + 1) }, Modifier.testTag("quickColor-${index + 1}")) {
                    Icon(Icons.Default.Circle, stringResource(R.string.color_label, index + 1), Modifier.size(29.dp), color)
                }
            }
            IconButton({ onColor(0) }, Modifier.testTag("quickClear")) {
                Icon(Icons.Default.FormatColorReset, stringResource(R.string.clear_color))
            }
            IconButton(onCopy) { Icon(Icons.Default.ContentCopy, stringResource(R.string.copy)) }
        }
        HorizontalDivider()
    }
}

@Composable
internal fun NotesToggle(count: Int, open: Boolean, onToggle: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.End) {
        TextButton(onClick = onToggle, modifier = Modifier.testTag("notesToggle")) {
            Icon(Icons.Default.Edit, null, Modifier.size(16.dp), tint = teal())
            Spacer(Modifier.width(6.dp))
            Text(if (open) stringResource(R.string.notes_hide) else stringResource(R.string.notes_show, count))
            Icon(if (open) Icons.Default.ExpandLess else Icons.Default.ExpandMore, null)
        }
    }
}

@Composable
internal fun NotesColumn(
    notes: List<Bookmark>,
    focus: Int?,
    modifier: Modifier,
    onJump: (Int) -> Unit,
    onEdit: (Int) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(modifier.testTag("notesColumn"), color = colors.surfaceVariant.copy(alpha = .48f)) {
        Row {
            VerticalDivider(color = teal().copy(alpha = .45f))
            LazyColumn(Modifier.weight(1f), contentPadding = PaddingValues(5.dp)) {
                items(notes, key = { it.id }) { entry ->
                    val n = entry.verse
                    val current = n == focus
                    Column(
                        Modifier.fillMaxWidth()
                            .background(if (current) teal().copy(alpha = .14f) else Color.Transparent, RoundedCornerShape(6.dp))
                            .clickable(onClickLabel = stringResource(R.string.notes_jump, n)) { onJump(n) }
                            .testTag("noteJump-$n").padding(start = 6.dp, bottom = 10.dp),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                n.toString(), Modifier.weight(1f), color = teal(),
                                style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold,
                            )
                            IconButton({ onEdit(n) }, Modifier.testTag("noteEdit-$n")) {
                                Icon(Icons.Default.Edit, stringResource(R.string.notes_edit, n), Modifier.size(17.dp))
                            }
                        }
                        Text(
                            entry.note.orEmpty(), Modifier.padding(end = 6.dp),
                            style = MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content),
                            color = colors.onSurface,
                        )
                    }
                    HorizontalDivider(color = colors.outlineVariant)
                }
            }
        }
    }
}
