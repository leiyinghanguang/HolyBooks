package com.kjvbible.reader.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.data.SearchHit
import com.kjvbible.reader.ui.theme.ScriptureFont

@Composable
fun SearchTab(vm: BibleViewModel) {
    val focusManager = LocalFocusManager.current
    val edition = vm.activeEdition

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

        Box(modifier = Modifier.fillMaxSize()) {
            when {
                vm.query.isBlank() -> EmptyState(stringResource(R.string.search_empty))

                vm.searching -> CircularProgressIndicator(
                    modifier = Modifier.align(Alignment.Center),
                )

                vm.results.isEmpty() -> EmptyState(stringResource(R.string.no_results))

                else -> LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(vm.results, key = { "${it.bookId}-${it.chapter}-${it.verse}" }) { hit ->
                        SearchRow(hit, vm.query, edition) {
                            focusManager.clearFocus()
                            vm.openChapter(hit.bookId, hit.chapter, hit.verse)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchRow(hit: SearchHit, query: String, edition: Edition?, onClick: () -> Unit) {
    val names = if (edition?.code == "quran_ds_en") {
        androidx.compose.ui.res.stringArrayResource(R.array.surah_names_english)
    } else {
        null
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
