package com.kjvbible.reader.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Bookmark
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.ui.theme.ScriptureFont

@Composable
fun BookmarksTab(vm: BibleViewModel) {
    var detail by remember { mutableStateOf<Bookmark?>(null) }
    var deletingNote by remember { mutableStateOf<Bookmark?>(null) }
    if (vm.bookmarks.isEmpty()) {
        EmptyState(stringResource(R.string.no_bookmarks))
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(vm.bookmarks, key = { it.id }) { bookmark ->
            val savedEdition = bookmark.editionCode?.let { code -> vm.editions.firstOrNull { it.code == code } }
            val isArabic = savedEdition?.primaryVersionId == 6 || bookmark.text.any { it in '\u0600'..'\u06FF' }
            val revised = savedEdition != null && bookmark.currentText != null && bookmark.currentText != bookmark.text
            BookmarkRow(
                bookmark = bookmark,
                installedEdition = savedEdition,
                reference = vm.referenceFor(bookmark),
                isArabic = isArabic,
                revised = revised,
                onClick = { if (savedEdition != null) vm.openBookmark(bookmark) else detail = bookmark },
                onViewSaved = { detail = bookmark },
                onDeleteBookmark = if (bookmark.bookmarked) {
                    { vm.deleteBookmark(bookmark.id) }
                } else null,
                onDeleteNote = if (!bookmark.note.isNullOrBlank()) {
                    { deletingNote = bookmark }
                } else null,
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
        }
    }

    deletingNote?.let { entry ->
        AlertDialog(
            onDismissRequest = { deletingNote = null },
            title = { Text(stringResource(R.string.delete_note)) },
            text = {
                Text(stringResource(if (entry.bookmarked) R.string.delete_note_confirm else R.string.delete_note_confirm_empty))
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.deleteNote(entry.id)
                    deletingNote = null
                }) { Text(stringResource(R.string.delete_note)) }
            },
            dismissButton = {
                TextButton(onClick = { deletingNote = null }) { Text(stringResource(R.string.cancel)) }
            },
        )
    }

    detail?.let { entry ->
        val installed = entry.editionCode?.let { code -> vm.editions.firstOrNull { it.code == code } }
        BookmarkDetailDialog(
            entry = entry,
            installedEditionName = installed?.shortName,
            onDismiss = { detail = null },
            onOpenCurrent = {
                detail = null
                vm.openCurrentVerse(entry.bookId, entry.chapter, entry.verse)
            },
        )
    }
}

@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    installedEdition: Edition?,
    reference: String,
    isArabic: Boolean,
    revised: Boolean,
    onClick: () -> Unit,
    onViewSaved: () -> Unit,
    onDeleteBookmark: (() -> Unit)?,
    onDeleteNote: (() -> Unit)?,
) {
    val editionName = installedEdition?.shortName ?: when (bookmark.editionCode) {
        "quran_ds_zh" -> "DS V4 Pro"
        else -> ""
    }
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (editionName.isBlank()) reference else "$editionName · $reference",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            if (installedEdition == null) {
                Text(
                    text = stringResource(R.string.historical_edition),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Spacer(Modifier.height(3.dp))
            Text(
                text = bookmark.text,
                modifier = Modifier.fillMaxWidth(),
                style = if (isArabic) {
                    MaterialTheme.typography.bodyMedium.copy(fontFamily = ScriptureFont, textDirection = TextDirection.Rtl)
                } else {
                    MaterialTheme.typography.bodyMedium.copy(textDirection = TextDirection.Content)
                },
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                textAlign = if (isArabic) TextAlign.Right else TextAlign.Start,
            )
            bookmark.secondaryText?.let { secondary ->
                Spacer(Modifier.height(3.dp))
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!bookmark.note.isNullOrBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${stringResource(R.string.note)}: ${bookmark.note}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (revised) {
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = onViewSaved, contentPadding = PaddingValues(0.dp)) {
                    Text(stringResource(R.string.revised_since_saved) + " · " + stringResource(R.string.view_saved_text))
                }
            }
        }
        if (onDeleteBookmark != null) {
            IconButton(onClick = onDeleteBookmark) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.remove_bookmark))
            }
        }
        if (onDeleteNote != null) {
            TextButton(onClick = onDeleteNote) { Text(stringResource(R.string.delete_note)) }
        }
    }
}

@Composable
internal fun BookmarkDetailDialog(
    entry: Bookmark,
    installedEditionName: String? = "",
    onDismiss: () -> Unit,
    onOpenCurrent: (() -> Unit)? = null,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.saved_original_text)) },
        text = {
            Column {
                if (installedEditionName == null) {
                    Text(
                        text = if (entry.editionCode == null) {
                            stringResource(R.string.historical_edition)
                        } else {
                            stringResource(R.string.edition_not_installed)
                        },
                        color = MaterialTheme.colorScheme.error,
                    )
                    Spacer(Modifier.height(8.dp))
                }
                Text(entry.text)
                entry.contentRevision?.let { revision ->
                    Spacer(Modifier.height(8.dp))
                    Text(revision, style = MaterialTheme.typography.labelSmall)
                }
                if (!entry.note.isNullOrBlank()) {
                    Spacer(Modifier.height(10.dp))
                    Text("${stringResource(R.string.note)}: ${entry.note}", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            if (onOpenCurrent != null && installedEditionName == null) {
                TextButton(onClick = onOpenCurrent) { Text(stringResource(R.string.view_current_verse)) }
            } else {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        },
        dismissButton = {
            if (onOpenCurrent != null && installedEditionName == null) {
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.close)) }
            }
        },
    )
}
