package com.kjvbible.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

private val Foil = Color(0xFFFFD791)

@Composable
internal fun TitleFinial(modifier: Modifier, reverse: Boolean) {
    Canvas(modifier.height(16.dp)) {
        val u = 1.dp.toPx()
        val span = minOf(size.width, 64 * u)
        if (span < 18 * u) return@Canvas
        scale(if (reverse.xor(layoutDirection == LayoutDirection.Rtl)) -1f else 1f, 1f) {
            val end = Offset(size.width - 6 * u, center.y)
            val start = Offset(size.width - span, center.y)
            drawLine(Brush.horizontalGradient(listOf(Foil.copy(alpha = 0f), Foil), start.x, end.x),
                start, end, u)
            rotate(45f, end) {
                drawRect(Foil, end - Offset(3 * u, 3 * u), Size(6 * u, 6 * u), style = Stroke(u))
            }
            drawCircle(Foil, 1.5f * u, end - Offset(10 * u, 0f))
        }
    }
}

/** Miniature cloth binding with foil tooling, a ribbed spine and a visible page block. */
@Composable
internal fun EditionBinding(teal: Boolean, modifier: Modifier) {
    Canvas(modifier.size(27.dp, 34.dp)) {
        val palette = if (teal) listOf(Color(0xFF0A3236), Color(0xFF266968), Color(0xFF103F47))
            else listOf(Color(0xFF431328), Color(0xFF8A3441), Color(0xFF5F172E))
        scale(size.width / 27f, size.height / 34f, Offset.Zero) {
            drawRoundRect(palette.first(), Offset(1f, 1f), Size(25f, 33f), CornerRadius(2.5f))
            drawRoundRect(Color(0xFFF5DDAA), Offset(3f, 28f), Size(22f, 4.7f), CornerRadius(1.5f))
            drawRoundRect(Brush.horizontalGradient(palette, 0f, 26f), Offset(1f, 0f),
                Size(25f, 30.5f), CornerRadius(2f))
            drawLine(palette.first(), Offset(5f, 0f), Offset(5f, 30f), 1.1f)
            for (y in listOf(4f, 6f, 24f, 26f)) drawLine(Foil, Offset(1f, y), Offset(4f, y), .7f)
            drawRect(Foil.copy(alpha = .8f), Offset(7.5f, 2.5f), Size(16f, 25f), style = Stroke(.6f))
            val mid = Offset(15.5f, 15f)
            if (teal) {
                for (angle in listOf(0f, 45f)) rotate(angle, mid) {
                    drawRect(Foil, mid - Offset(4f, 4f), Size(8f, 8f), style = Stroke(.8f))
                }
                drawCircle(Foil, 1.2f, mid)
            } else {
                for (side in listOf(-1f, 1f)) scale(side, 1f, mid) {
                    drawPath(Path().apply {
                        moveTo(15.5f, 12.5f)
                        quadraticTo(18f, 10.5f, 21f, 11.3f)
                        lineTo(21f, 18.1f)
                        quadraticTo(18f, 17.4f, 15.5f, 19.4f)
                        close()
                    }, Foil, style = Stroke(.95f))
                }
            }
        }
    }
}

/** Letterpress corner marks on chapter tiles. */
@Composable
internal fun Modifier.chapterCorners(): Modifier {
    val ink = MaterialTheme.colorScheme.tertiary.copy(alpha = .7f)
    return drawBehind {
        val u = 1.dp.toPx()
        for (x in listOf(1f, -1f)) for (y in listOf(1f, -1f)) scale(x, y) {
            val corner = Offset(5 * u, 5 * u)
            drawLine(ink, corner, Offset(12 * u, 5 * u), .85f * u)
            drawLine(ink, corner, Offset(5 * u, 12 * u), .85f * u)
        }
    }
}
