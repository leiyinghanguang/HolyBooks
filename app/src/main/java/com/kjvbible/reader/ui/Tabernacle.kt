package com.kjvbible.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

private val Gold = Color(0xFFEFC376)
private val Flax = Color(0xFFFFEDC7)

// Whole repeats fit between the margins, even on a tablet or in split screen.
private fun hem(width: Float, height: Float, teal: Boolean): Path {
    val count = (width / (height * if (teal) 1.45f else .72f)).roundToInt().coerceAtLeast(1)
    val step = width / count
    return Path().apply {
        repeat(count) { i ->
            val x = step * i
            if (teal) {
                moveTo(x, height / 2)
                lineTo(x + step / 2, 0f)
                lineTo(x + step, height / 2)
                lineTo(x + step / 2, height)
                close()
            } else {
                moveTo(x + step * .12f, height)
                lineTo(x + step * .12f, 0f)
                lineTo(x + step * .88f, 0f)
                lineTo(x + step * .88f, height)
                moveTo(x + step * .5f, height)
                lineTo(x + step * .5f, height * .31f)
            }
        }
    }
}

@Composable
internal fun WovenEdge(modifier: Modifier) {
    val gold = MaterialTheme.colorScheme.tertiary
    Box(modifier.height(12.dp).drawWithCache {
        val band = hem(size.width, 7.dp.toPx(), teal = false)
        val shading = Brush.horizontalGradient(
            listOf(gold.copy(alpha = .22f), gold.copy(alpha = .65f), gold.copy(alpha = .22f)),
        )
        onDrawBehind {
            drawLine(shading, Offset.Zero, Offset(size.width, 0f), 1.5.dp.toPx())
            translate(top = 2.5.dp.toPx()) { drawPath(band, shading, style = Stroke(.8.dp.toPx())) }
        }
    })
}

/** A woven panel used for library headings and edition covers. Decoration stays in the margins. */
@Composable
internal fun ClothPanel(teal: Boolean, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    Box(
        modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).drawWithCache {
            val width = size.width
            val height = size.height
            val shade = if (teal) Color(0xFF082E35) else Color(0xFF390D1D)
            val cloth = if (teal) Color(0xFF145259) else Color(0xFF702338)
            val light = if (teal) Color(0xFF1F6565) else Color(0xFF893444)
            val velvet = Brush.horizontalGradient(
                0f to shade, .09f to cloth, .16f to shade, .28f to cloth, .49f to light,
                .72f to cloth, .84f to shade, .91f to cloth, 1f to shade,
            )
            val glaze = Brush.verticalGradient(
                0f to Color.Black.copy(alpha = .24f),
                .28f to Color.Transparent,
                .64f to Color.Transparent,
                1f to Color.Black.copy(alpha = .34f),
            )
            val foldWidth = width / (width / 28.dp.toPx()).roundToInt().coerceAtLeast(1)
            val folds = Brush.horizontalGradient(
                0f to Color.Black.copy(alpha = .10f),
                .24f to Flax.copy(alpha = .045f),
                .47f to Color.Transparent,
                1f to Color.Black.copy(alpha = .10f),
                endX = foldWidth,
                tileMode = androidx.compose.ui.graphics.TileMode.Repeated,
            )
            val threads = Path().apply {
                var y = 0f
                while (y < height) {
                    moveTo(0f, y)
                    lineTo(width, y)
                    y += 1.5.dp.toPx()
                }
            }
            val borderH = 10.dp.toPx()
            val border = hem(width, borderH, teal)
            val gilt = Brush.horizontalGradient(listOf(Gold, Flax, Gold, Flax, Gold))
            val columns = listOf(10.dp.toPx(), 31.dp.toPx()).flatMap { listOf(it, width - it) }
            onDrawBehind {
                drawRect(velvet)
                drawRect(folds)
                drawPath(threads, Flax.copy(alpha = .038f), style = Stroke(.5.dp.toPx()))
                drawRect(glaze)
                for (y in listOf(2.dp.toPx(), height - 15.dp.toPx(), height - 1.dp.toPx())) {
                    drawLine(gilt, Offset(0f, y), Offset(width, y), .8.dp.toPx(), alpha = .8f)
                }
                translate(top = height - 12.dp.toPx()) {
                    drawPath(border, gilt, alpha = .75f, style = Stroke(.94.dp.toPx()))
                }
                if (!teal) {
                    columns.forEach { post(it) }
                } else {
                    for (x in columns) {
                        drawLine(gilt, Offset(x, 0f), Offset(x, height), .65.dp.toPx(), alpha = .6f)
                        val mid = Offset(x, (height - 12.dp.toPx()) / 2)
                        for (angle in listOf(0f, 45f)) {
                            rotate(angle, mid) {
                                drawRect(Gold, mid - Offset(5.dp.toPx(), 5.dp.toPx()),
                                    Size(10.dp.toPx(), 10.dp.toPx()), style = Stroke(.85.dp.toPx()))
                            }
                        }
                    }
                }
            }
        }.padding(start = 42.dp, end = 42.dp, top = 6.dp, bottom = 18.dp),
    ) {
        CompositionLocalProvider(LocalContentColor provides Flax) { content() }
    }
}

private fun DrawScope.post(x: Float) {
    val w = 8.dp.toPx()
    val h = size.height
    val left = x - w / 2
    val bronze = Color(0xFF885019)
    fun metal(palette: List<Color>) = Brush.horizontalGradient(palette, startX = left, endX = left + w)
    val gold = metal(listOf(bronze, Gold, Color(0xFFFFE6A0), Color(0xFFC88B38), bronze))
    val silver = metal(listOf(Color(0xFF78706B), Color(0xFFEAE2D1), Color(0xFF8C8784)))
    drawRect(Color.Black.copy(alpha = .24f), Offset(left - w / 4, 0f), Size(w * 1.5f, h))
    drawRect(gold, Offset(left, 0f), Size(w, h))
    val band = h - 23.dp.toPx()
    drawRect(bronze.copy(alpha = .6f), Offset(left + .2f * w, 6.dp.toPx()),
        Size(w * .6f, band - 10.dp.toPx()), style = Stroke(.8.dp.toPx()))
    for (y in listOf(2.dp.toPx(), band, h - 6.dp.toPx())) {
        drawRect(bronze, Offset(left - w / 8, y), Size(w * 1.25f, 2.5.dp.toPx()))
        drawRect(gold, Offset(left - w / 8, y), Size(w * 1.25f, 1.7.dp.toPx()))
    }
    drawRect(silver, Offset(left - w / 6, h - 4.dp.toPx()), Size(w * 1.33f, 4.dp.toPx()))
}

// Exodus 25:31-37: paired branches, almond blossoms, seven lamps.
@Composable
internal fun Lampstand(modifier: Modifier) {
    Canvas(modifier.size(76.dp, 70.dp)) {
        val u = size.minDimension / 88f
        fun at(x: Float, y: Float) = Offset(center.x + x * u, y * u)
        fun bar(a: Offset, b: Offset, width: Float) = drawLine(Gold, a, b, u * width, StrokeCap.Round)
        drawCircle(Gold.copy(alpha = .07f), 40 * u, center)
        drawCircle(Gold.copy(alpha = .32f), 39 * u, center, style = Stroke(u))
        bar(at(0f, 19f), at(0f, 72f), 3f)
        for (i in 1..3) {
            val y = (28 + 11 * i)*u
            for (side in listOf(-1, 1)) {
                val x = center.x + side * i * 11 * u
                drawPath(Path().apply {
                    moveTo(center.x, y)
                    quadraticTo(x, y, x, 21 * u)
                }, Gold, style = Stroke(2.3f * u))
            }
            drawCircle(Flax, 2.6f * u, Offset(center.x, y))
        }
        for (i in -3..3) {
            val x = i * 11f
            bar(at(x - 3f, 19f), at(x + 3f, 19f), 2f)
            for (j in -1..1) bar(at(x, 24f), at(x + 3f * j, 20f), 1.8f)
            val flame = at(x, 13f)
            drawCircle(Gold.copy(alpha = .14f), 5 * u, flame)
            drawPath(Path().apply {
                moveTo(flame.x, 8 * u)
                relativeCubicTo(-2 * u, 4 * u, -4 * u, 7 * u, 0f, 9 * u)
                relativeCubicTo(4 * u, -2 * u, 2 * u, -5 * u, 0f, -9 * u)
            }, Flax)
        }
        bar(at(-6f, 70f), at(6f, 70f), 2f)
        bar(at(-11f, 74f), at(11f, 74f), 2.8f)
    }
}
