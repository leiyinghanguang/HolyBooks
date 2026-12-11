package com.kjvbible.reader.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun EmptyState(message: String) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = message,
            textAlign = TextAlign.Center,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

private val TOKEN_SPLIT = Regex("[^\\p{L}\\p{N}]+")

/** Bolds every occurrence of the searched tokens inside [text]. */
@Composable
fun rememberHighlighted(text: String, query: String): AnnotatedString {
    val color = MaterialTheme.colorScheme.primary
    return remember(text, query, color) {
        buildAnnotatedString {
            append(text)
            val lower = text.lowercase()
            val tokens = query.lowercase()
                .split(TOKEN_SPLIT)
                .filter { it.isNotBlank() }
                .distinct()
            for (token in tokens) {
                var index = lower.indexOf(token)
                while (index >= 0) {
                    addStyle(
                        style = SpanStyle(fontWeight = FontWeight.Bold, color = color),
                        start = index,
                        end = index + token.length,
                    )
                    index = lower.indexOf(token, index + token.length)
                }
            }
        }
    }
}
