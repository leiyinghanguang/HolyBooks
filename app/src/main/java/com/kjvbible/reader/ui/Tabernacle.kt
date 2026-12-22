package com.kjvbible.reader.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.imageResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import kotlin.math.sin
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kjvbible.reader.R
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.random.Random

private val Gold = Color(0xFFEFC376)
private val Flax = Color(0xFFFFEDC7)

// One deterministic tile for the page and both covers. No per-frame random noise.
internal val LinenTexture: Brush by lazy {
    val side = 128
    val seed = Random(26)
    val pixels = IntArray(side * side) { i ->
        val fibre = if ((i / side) % 4 == 0) 2 else 0
        val tint = seed.nextInt(-16, 11) + fibre
        if (tint > 0) (tint shl 24) or 0xFFF1CF else (-tint) shl 24
    }
    val bitmap = Bitmap.createBitmap(pixels, side, side, Bitmap.Config.ARGB_8888).asImageBitmap()
    ShaderBrush(ImageShader(bitmap, TileMode.Repeated, TileMode.Repeated))
}

/** A pair of diamonds, mirrored about the title in either reading direction. */
@Composable
internal fun ShelfFinial(modifier: Modifier, reverse: Boolean, color: Color) {
    Canvas(modifier.height(14.dp)) {
        val w = minOf(size.width, 96.dp.toPx())
        if (w < 14.dp.toPx()) return@Canvas
        val end = size.width
        val y = center.y
        val u = minOf(1.dp.toPx(), w / 32f)
        scale(if (reverse.xor(layoutDirection == LayoutDirection.Rtl)) -1f else 1f, 1f) {
            drawLine(
                Brush.horizontalGradient(listOf(color.copy(alpha = 0f), color), end - w, end - 7 * u),
                Offset(end - w, y), Offset(end - 4 * u, y), u,
            )
            val diamond = Path().apply {
                moveTo(end, y)
                lineTo(end - 3.5f * u, y - 5 * u)
                lineTo(end - 7 * u, y)
                lineTo(end - 3.5f * u, y + 5 * u)
                close()
                moveTo(end - 7 * u, y)
                lineTo(end - 12 * u, y - 2.2f * u)
                lineTo(end - 18 * u, y)
                lineTo(end - 12 * u, y + 2.2f * u)
                close()
            }
            drawPath(diamond, color)
        }
    }
}

/** Header and the first binding meet along a straight edge, like the web edition. */
@Composable
internal fun ShelfBanner(teal: Boolean, title: String, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth > 400.dp
        ClothPanel(teal, squareBottom = true, glint = !teal) {
            Row(
                modifier = Modifier.fillMaxWidth().heightIn(min = if (wide) 67.dp else 54.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val finial = if (wide) 48.dp else 34.dp
                val gold = Color(0xFFEFCB7F)
                // Equal weights leave the title its natural width and collapse the ornament first.
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterEnd) {
                    ShelfFinial(Modifier.size(finial, 14.dp), reverse = false, color = gold)
                }
                Text(
                    text = title,
                    modifier = Modifier.padding(horizontal = 10.dp),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = if (wide) 30.sp else 26.sp,
                        lineHeight = 34.sp,
                        shadow = Shadow(Color(0x7030000D), Offset(0f, 2f), 4f),
                    ),
                    color = Color(0xFFFFF2D0),
                    textAlign = TextAlign.Center,
                )
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    ShelfFinial(Modifier.size(finial, 14.dp), reverse = true, color = gold)
                }
            }
        }
    }
}

// The same 80-unit tile as rosette.svg in holybooks-web. The small hem is a
// second run of the pattern, so resizing the header never stretches the stars.
private val rosette by lazy {
    PathParser().parsePathString(
        "M0-36 10-24H24V-10L36 0 24 10V24H10L0 36-10 24H-24V10L-36 0-24-10V-24H-10Z" +
        "M0-23 16-16 23 0 16 16 0 23-16 16-23 0-16-16Z" +
        "M0-36 7-7 0 0-7-7ZM0 36 7 7 0 0-7 7ZM36 0 7 7 0 0 7-7ZM-36 0-7 7 0 0-7-7Z" +
        "M24-24 10 0 24 24 0 10-24 24-10 0-24-24 0-10Z" +
        "M-40-10-36 0-40 10M40-10 36 0 40 10M-10-40 0-36 10-40M-10 40 0 36 10 40" +
        "M-40-30-24-24-30-40M40-30 24-24 30-40M-40 30-24 24-30 40M40 30 24 24 30 40" +
        "M-40-17-24-10-10-24-17-40M40-17 24-10 10-24 17-40M-40 17-24 10-10 24-17 40M40 17 24 10 10 24 17 40",
    ).toPath()
}

private fun rosettes(
    width: Float,
    height: Float,
    step: Float,
    fade: Boolean,
): DrawScope.() -> Unit {
    if (width <= 0f || height <= 0f) return {}
    val columns = (width / step).roundToInt().coerceAtLeast(1)
    val tileScale = width / (columns * 80f)
    // Odd row counts keep a whole star centred vertically.
    val rows = ceil(height / (80f * tileScale)).toInt() or 1
    val firstY = height / (2 * tileScale) - (rows - 1) * 40f
    val tiles = Path().apply {
        repeat(rows) { j ->
            repeat(columns) { i -> addPath(rosette, Offset(40f + 80f * i, firstY + 80f * j)) }
        }
    }
    val ink = Color(0xFFF0CE85)
    val edge = ink.copy(alpha = .54f)
    val pattern = Brush.horizontalGradient(
        0f to edge, .44f to ink.copy(alpha = 0f), .56f to ink.copy(alpha = 0f), 1f to edge,
        endX = width / tileScale,
    )
    return {
        clipRect(0f, 0f, width, height) {
            scale(tileScale, tileScale, Offset.Zero) {
                if (fade) drawPath(tiles, pattern, style = Stroke(1f))
                else drawPath(tiles, ink.copy(alpha = .68f), style = Stroke(1.1f))
            }
        }
    }
}

// Whole repeats fit between the margins, even on a tablet or in split screen.
private fun hem(width: Float, height: Float): Path {
    val count = (width / (height * .72f)).roundToInt().coerceAtLeast(1)
    val step = width / count
    return Path().apply {
        repeat(count) { i ->
            val x = step * i
            moveTo(x + step * .12f, height)
            lineTo(x + step * .12f, 0f)
            lineTo(x + step * .88f, 0f)
            lineTo(x + step * .88f, height)
            moveTo(x + step * .5f, height)
            lineTo(x + step * .5f, height * .31f)
        }
    }
}

@Composable
internal fun WovenEdge(modifier: Modifier, teal: Boolean) {
    Box(modifier.height(12.dp).drawWithCache {
        val gold = Color(0xFFE9C37F)
        val cloth = if (teal) Color(0xFF104247) else Color(0xFF702338)
        val trim = if (teal) null else hem(size.width, 8.dp.toPx())
        val lace = if (teal) rosettes(size.width, size.height, 18.dp.toPx(), fade = false) else null
        onDrawBehind {
            drawRect(cloth)
            lace?.invoke(this)
            if (trim != null) {
                translate(top = 2.5.dp.toPx()) { drawPath(trim, gold, style = Stroke(.8.dp.toPx())) }
            }
            for (y in listOf(.5.dp.toPx(), size.height - .5.dp.toPx())) {
                drawLine(gold, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
            }
        }
    })
}

/** Frame the rows below the continuous horizontal trim of the shelf banner. */
@Composable
internal fun Modifier.bibleCurtains(width: Dp = 18.dp, moving: Boolean = false): Modifier {
    val cloth = ImageBitmap.imageResource(R.drawable.bible_curtain)
    val breeze = if (moving) rememberInfiniteTransition(label = "Silk").animateFloat(
        0f, 6.2831855f, infiniteRepeatable(tween(8200, easing = LinearEasing)), label = "Silk folds",
    ) else null
    return drawWithCache {
        val rail = width.roundToPx()
        val height = size.height.roundToInt()
        // One whole wing between the joins in the 550 x 688 original.
        val origin = IntOffset(58, 9)
        val motif = IntSize(204, 610)
        val repeats = (height / (rail * 4f)).roundToInt().coerceAtLeast(1)
        val fold = Brush.horizontalGradient(
            0f to Color(0x9035050D), .24f to Color(0x14FFDE85),
            .58f to Color.Transparent, 1f to Color(0x8835050D),
            endX = rail.toFloat(),
        )
        val edge = .8.dp.toPx()
        onDrawBehind {
            repeat(2) { side ->
                scale(if (side == 0) 1f else -1f, 1f) {
                    clipRect(right = rail.toFloat()) {
                        for (i in 0 until repeats) {
                            val y = i * height / repeats
                            val swell = if (breeze == null) 1f else
                                1.034f + .033f * sin(breeze.value + side * .9f - i * .48f)
                            scale(swell, 1f, Offset.Zero) {
                                drawImage(
                                    cloth, srcOffset = origin, srcSize = motif,
                                    dstOffset = IntOffset(0, y),
                                    dstSize = IntSize(rail, (i + 1) * height / repeats - y),
                                )
                            }
                        }
                    }
                    drawRect(fold, size = Size(rail.toFloat(), size.height))
                    drawRect(Gold, Offset(rail - edge, 0f), Size(edge, size.height))
                }
            }
        }
    }.padding(horizontal = width)
}

/** The same woven fabric frames the picker, index and chapter selector. */
@Composable
internal fun ClothPanel(
    teal: Boolean,
    modifier: Modifier = Modifier,
    squareBottom: Boolean = false,
    oliveBranches: Boolean = false,
    glint: Boolean = false,
    content: @Composable BoxScope.() -> Unit,
) {
    BoxWithConstraints(modifier.fillMaxWidth()) {
        val wide = maxWidth > 400.dp
        val hemHeight = if (wide) 19.dp else 16.dp
        val inset = (maxWidth * .14f).coerceIn(46.dp, 72.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(if (squareBottom) RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp) else RoundedCornerShape(10.dp))
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val band = hemHeight.toPx()
                    val velvet = if (teal) {
                        listOf(Color(0xFF0B3339), Color(0xFF1C6063), Color(0xFF0B3339))
                    } else {
                        listOf(Color(0xFF531621), Color(0xFF98394B), Color(0xFF531621))
                    }
                    val fabric = Brush.horizontalGradient(velvet)
                    val shadow = Brush.verticalGradient(
                        listOf(Color.Black.copy(alpha = .28f), Color.Transparent, Color.Black.copy(alpha = .29f)),
                    )
                    val folds = Brush.horizontalGradient(
                        0f to Color(0x2531010B), .18f to Color(0x11FF8780),
                        .43f to Color(0x3833000C), .52f to Color(0x0AE58377), 1f to Color(0x2531010B),
                        endX = 70.dp.toPx(), tileMode = TileMode.Repeated,
                    )
                    val trim = if (teal) null else hem(w, band * .8f)
                    val field = if (teal) rosettes(w, h, 78.dp.toPx(), fade = true) else null
                    val lace = if (teal) rosettes(w, band, 22.dp.toPx(), fade = false) else null
                    val outer = outerPost(w)
                    val inner = innerPost(w)
                    val line = 1.dp.toPx()
                    onDrawBehind {
                        drawRect(fabric)
                        if (!teal) {
                            drawRect(folds)
                            drawWingBands(outer, inner, h - band, oliveBranches)
                        }
                        drawRect(shadow)
                        drawRect(LinenTexture)
                        if (field != null && lace != null) {
                            field(this)
                            drawRect(Color(0xFF0D4247), Offset(0f, h - band), Size(w, band))
                            translate(top = h - band) { lace(this) }
                        }
                        drawLine(Gold.copy(alpha = .75f), Offset(0f, h - band), Offset(w, h - band), line)
                        if (trim != null) {
                            translate(top = h - band * .8f) {
                                drawPath(trim, Flax, alpha = .8f, style = Stroke(1.05.dp.toPx()))
                            }
                            if (!oliveBranches) {
                                for (x in listOf(outer, inner, w - inner, w - outer)) post(x)
                            }
                        }
                        for (y in listOf(line / 2, h - line / 2)) {
                            drawLine(Color(0xFFBD924F), Offset(0f, y), Offset(w, y), line)
                        }
                    }
                },
        ) {
            if (oliveBranches && !teal) {
                val breeze by rememberInfiniteTransition(label = "Olives").animateFloat(
                    0f, 6.2831855f, infiniteRepeatable(tween(8800, easing = LinearEasing)), label = "Olive boughs",
                )
                Box(Modifier.matchParentSize().padding(bottom = hemHeight).clipToBounds()) {
                    Canvas(Modifier.matchParentSize().graphicsLayer {
                        transformOrigin = TransformOrigin(.5f, 1f)
                        rotationZ = .78f * sin(breeze) + .17f * sin(3f * breeze)
                    }) { drawOliveCanopies(inset.toPx(), size.height) }
                }
            } else if (glint) {
                PillarGlint(Modifier.matchParentSize())
            }
            Box(Modifier.fillMaxWidth().padding(start = inset, end = inset, top = 7.dp, bottom = 7.dp + hemHeight)) {
                CompositionLocalProvider(LocalContentColor provides Flax) { content() }
            }
        }
    }
}

private fun Density.outerPost(w: Float) = w * .04f + 6.dp.toPx()
private fun Density.innerPost(w: Float) =
    outerPost(w) + (w * .09f - 12.dp.toPx()).coerceIn(21.dp.toPx(), 44.dp.toPx())

@Composable
private fun PillarGlint(modifier: Modifier) {
    val sweep by rememberInfiniteTransition(label = "Gold").animateFloat(
        0f, 1f, infiniteRepeatable(tween(9800, easing = LinearEasing)), label = "Column reflection",
    )
    Spacer(modifier.graphicsLayer().drawWithCache {
        val w = size.width
        val columns = floatArrayOf(outerPost(w), innerPost(w), w - innerPost(w), w - outerPost(w))
        val r = 5.dp.toPx()
        val shine = Brush.linearGradient(
            listOf(Color.Transparent, Color(0x85FFFFCF), Color.Transparent), Offset(0f, -3 * r), Offset(r, 3 * r),
        )
        onDrawBehind {
            val t = sweep
            if (t in 0.15f..0.31f) {
                columns.forEachIndexed { i, x ->
                    val y = (t - .15f - i * .011f) * 8f * (size.height + 8 * r) - 4 * r
                    translate(x, y) { drawRect(shine, Offset(-r, -4 * r), Size(2 * r, 8 * r)) }
                }
            }
        }
    })
}

private fun DrawScope.post(x: Float) {
    val w = 10.dp.toPx()
    val h = size.height
    val left = x - w / 2
    val bronze = Color(0xFF885019)
    fun metal(palette: List<Color>) = Brush.horizontalGradient(palette, startX = left, endX = left + w)
    val gold = metal(listOf(bronze, Gold, Color(0xFFFFE6A0), Color(0xFFC88B38), bronze))
    val silver = metal(listOf(Color(0xFF78706B), Color(0xFFEAE2D1), Color(0xFF8C8784)))
    drawRect(Color.Black.copy(alpha = .24f), Offset(left - w / 4, 0f), Size(w * 1.5f, h))
    drawRect(gold, Offset(left, 0f), Size(w, h))
    // The paired columns on the library panel have two recessed panels and a silver foot.
    val goldEdge = Color(0xFFF8CF79)
    val groove = Color(0xFF8A5322)
    for ((start, end) in listOf(.1f to .33f, .48f to .86f)) {
        val top = Offset(x - w * .2f, h * start)
        val slot = Size(w * .4f, h * (end - start))
        drawRect(groove, top, slot, style = Stroke(.7.dp.toPx()))
        drawLine(goldEdge, top, top + Offset(0f, slot.height), .55.dp.toPx())
    }
    for (y in listOf(.012f, .38f, .9f)) {
        val top = Offset(left - w / 10, h * y)
        drawRect(gold, top, Size(w * 1.2f, h * .04f))
        drawLine(goldEdge, top, top + Offset(w * 1.2f, 0f), .75.dp.toPx())
        drawLine(groove, top + Offset(0f, h * .04f), top + Offset(w * 1.2f, h * .04f), .7.dp.toPx())
    }
    drawRect(silver, Offset(left - w / 6, h * .94f), Size(w * 1.33f, h * .06f))
    drawLine(Color(0xFF797276), Offset(x - w * .67f, h * .97f), Offset(x + w * .67f, h * .97f), .75.dp.toPx())
}
