package com.kjvbible.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R

/** A single, labelled affordance for choosing both the edition and interface language. */
@Composable
fun EditionLanguageButton(onClick: () -> Unit) {
    OrnateButton(
        onClick = onClick,
        text = stringResource(R.string.switch_edition),
        backgroundRes = R.drawable.button_violet,
        modifier = Modifier.height(52.dp).widthIn(min = 224.dp),
        leadingIcon = {
            Icon(
                imageVector = Icons.Filled.Translate,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
            )
        },
    )
}

@Composable
internal fun OrnateButton(
    onClick: () -> Unit,
    text: String,
    backgroundRes: Int,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentColor: Color = Color(0xFFFFF1D5),
    leadingIcon: (@Composable () -> Unit)? = null,
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(16.dp),
        color = Color.Transparent,
        contentColor = contentColor,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(backgroundRes),
                contentDescription = null,
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.matchParentSize().alpha(if (enabled) 1f else .45f),
            )
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                leadingIcon?.invoke()
                if (leadingIcon != null) Spacer(Modifier.width(8.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun EmptyState(message: String) {
    Box(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Horizon(Modifier.padding(bottom = 12.dp))
            Text(message, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            GiltRule(Modifier.width(130.dp).padding(top = 12.dp))
        }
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

@Composable
internal fun GiltRule(modifier: Modifier) {
    Box(modifier.height(22.dp), contentAlignment = Alignment.Center) {
        Image(
            painter = painterResource(R.drawable.ornate_line),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxWidth().height(12.dp).alpha(.68f),
        )
        Image(
            painter = painterResource(R.drawable.ornate_diamond),
            contentDescription = null,
            modifier = Modifier.size(24.dp),
        )
    }
}

@Composable
internal fun SacredRule(modifier: Modifier) {
    Image(
        painter = painterResource(R.drawable.sacred_gilded_line),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.height(16.dp).alpha(.72f),
    )
}

@Composable
internal fun Horizon(modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.primary
    val gold = MaterialTheme.colorScheme.tertiary
    Canvas(modifier.width(88.dp).height(60.dp)) {
        val w = size.width
        val h = size.height
        val sun = Offset(w * .58f, h * .38f)
        drawCircle(gold.copy(alpha = .14f), .25f * h, sun)
        drawCircle(gold.copy(alpha = .75f), .15f * h, sun)
        for (i in 0..2) {
            val y = h * (.54f + .12f * i)
            val slope = if (i == 1) -.34f * h else .29f * h
            drawPath(Path().apply {
                moveTo(0f, y)
                cubicTo(.35f * w, y - slope, .55f * w, y + slope, w, y - slope * .35f)
                quadraticTo(.54f * w, h * 1.10f, 0f, y)
                close()
            }, ink.copy(alpha = .19f + .14f * i))
        }
    }
}
