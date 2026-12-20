package com.kjvbible.reader.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

/** Light at the centre of the page, with the binding kept outside the text column. */
@Composable
internal fun SacredBackdrop(content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < .5f
    Box(
        Modifier.fillMaxSize().drawWithCache {
            val edge = if (dark) Color.Black else Color(0xFFB8833E)
            val glaze = Brush.horizontalGradient(
                0f to edge.copy(alpha = if (dark) .22f else .13f),
                .08f to edge.copy(alpha = .025f),
                .5f to edge.copy(alpha = 0f),
                .92f to edge.copy(alpha = .025f),
                1f to edge.copy(alpha = if (dark) .22f else .13f),
            )
            val paper = Brush.verticalGradient(
                0f to colors.surfaceContainer,
                .18f to colors.background,
                .64f to colors.background,
                1f to colors.surfaceContainerLow,
            )
            val thread = Brush.verticalGradient(
                0f to Color.Transparent,
                .14f to colors.tertiary.copy(alpha = .32f),
                .8f to colors.tertiary.copy(alpha = .2f),
                1f to Color.Transparent,
            )
            onDrawBehind {
                drawRect(paper)
                drawRect(glaze)
                for (x in listOf(5.dp.toPx(), size.width - 5.dp.toPx())) {
                    drawLine(thread, Offset(x, 0f), Offset(x, size.height), .65f.dp.toPx())
                }
            }
        },
    ) { content() }
}
