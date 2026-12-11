package com.kjvbible.reader.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Bookmark
import com.kjvbible.reader.ui.theme.ScriptureFont

@Composable
fun BookmarksTab(vm: BibleViewModel) {
    if (vm.bookmarks.isEmpty()) {
        EmptyState(stringResource(R.string.no_bookmarks))
        return
    }

    LazyColumn(modifier = Modifier.fillMaxSize()) {
        items(vm.bookmarks, key = { it.id }) { bookmark ->
            BookmarkRow(
                bookmark = bookmark,
                editionName = vm.editionFor(bookmark.editionId)?.shortName.orEmpty(),
                reference = vm.referenceFor(bookmark),
                isArabic = vm.editionFor(bookmark.editionId)?.primaryVersionId == 6,
                onClick = { vm.openBookmark(bookmark) },
                onDelete = { vm.deleteBookmark(bookmark.id) },
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.15f))
        }
    }
}

@Composable
private fun BookmarkRow(
    bookmark: Bookmark,
    editionName: String,
    reference: String,
    isArabic: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 16.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (editionName.isBlank()) reference else "$editionName · $reference",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = bookmark.text,
                modifier = Modifier.fillMaxWidth(),
                style = if (isArabic) {
                    MaterialTheme.typography.bodyMedium.copy(
                        fontFamily = ScriptureFont,
                        textDirection = TextDirection.Rtl,
                    )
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
        }
        IconButton(onClick = onDelete) {
            Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.delete))
        }
    }
}
