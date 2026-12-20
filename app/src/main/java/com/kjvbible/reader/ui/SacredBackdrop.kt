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

/** The cover fabric stays outside the text column, as on the web reader. */
@Composable
internal fun SacredBackdrop(reading: Boolean, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val night = colors.background.luminance() < .5f
    Box(
        Modifier.fillMaxSize().drawWithCache {
            val glaze = Brush.horizontalGradient(
                0f to Color(0x11AD7733),
                .28f to Color.Transparent, .72f to Color.Transparent,
                1f to Color(0x11AD7733),
            )
            val light = Brush.radialGradient(
                listOf(colors.surface, colors.surface.copy(alpha = 0f)),
                center = Offset(size.width * .5f, size.height * .1f),
                radius = maxOf(size.width * .65f, size.height * .8f, 1f),
            )
            onDrawBehind {
                drawRect(colors.background)
                drawRect(glaze)
                drawRect(light)
                drawRect(LinenTexture, alpha = if (night) .95f else .5f)
                if (reading) {
                    val width = minOf(800.dp.toPx(), size.width)
                    drawRect(colors.surface, Offset((size.width - width) / 2f, 0f),
                        androidx.compose.ui.geometry.Size(width, size.height))
                }
            }
        },
    ) { content() }
}
