package com.kjvbible.reader.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

// A single quarter of a round repeat. The feathers sweep around the outer edge.
// Their shafts continue into a two-strand plait at the centre.
private fun stitch(data: String): Path = PathParser().parsePathString(data).toPath()

private val flight = stitch(
    "M-56,0 C-54,-33 -33,-54 -1,-56 Q-15,-46 -33,-37 " +
        "Q-23,-40 -7,-49 Q-17,-35 -36,-28 " +
        "Q-27,-29 -14,-36 Q-22,-22 -40,-18 " +
        "Q-33,-18 -27,-20 Q-36,-4 -56,0 Z"
)
private val blue = stitch("M-54,-4 Q-47,-41 -6,-54 Q-41,-41 -54,-4Z")
private val purple = stitch("M-50,-5 Q-45,-29 -13,-45 Q-40,-28 -50,-5Z")
private val vanes = stitch(
    "M-48,-6 Q-42,-21 -17,-34 Q-39,-19 -48,-6Z " +
        "M-45,-6 Q-39,-14 -29,-18 Q-35,-13 -45,-6Z"
)
private val knot = stitch(
    "M-31,0 C-31,-14 -19,-20 -9,-14 L14,9 C22,17 14,31 0,31 " +
        "C-14,31 -22,17 -14,9 L9,-14 C19,-20 31,-14 31,0 " +
        "C31,14 19,20 9,14 L-14,-9 C-22,-17 -14,-31 0,-31 " +
        "C14,-31 22,-17 14,-9 L-9,14 C-19,20 -31,14 -31,0Z"
)
private val over = stitch("M-7,-12 L12,7 M7,12 L-12,-7")

private fun DrawScope.wingRound() {
    val honey = Color(0xFFE2AE64)
    val linen = Color(0xFFFFE0A1)
    val shade = Color(0xFF672119)
    val thread = Brush.linearGradient(listOf(honey, linen, honey), Offset(-49f, 0f), Offset(0f, -45f))
    fun braid(path: Path) {
        drawPath(path, shade, style = Stroke(8f))
        drawPath(path, honey, style = Stroke(5f))
        drawPath(path, linen, style = Stroke(1.9f))
    }
    translate(center.x, center.y) {
        scale(size.width / 118f, size.height / 118f, Offset.Zero) {
            repeat(4) { i ->
                scale(if (i % 2 == 0) 1f else -1f, if (i < 2) 1f else -1f, Offset.Zero) {
                    drawPath(flight, thread)
                    drawPath(blue, Color(0xFF243E88))
                    drawPath(purple, Color(0xFF772B75))
                    drawPath(vanes, shade)
                }
            }
            braid(knot)
            braid(over)
        }
    }
}

internal val wingTile by lazy {
    val tile = ImageBitmap(192, 192)
    CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(tile), Size(192f, 192f)) { wingRound() }
    tile
}

/** One complete four-wing unit per small circle, woven in vertical strips. */
internal fun DrawScope.drawWingBands(outer: Float, inner: Float, height: Float, oliveBranches: Boolean) {
    val gap = inner - outer
    // The lampstand panel is much taller. Keep the small circles close together
    // and mute the stitching underneath the olive leaves.
    val count = if (oliveBranches) (height / gap).roundToInt().coerceAtLeast(4) else 4
    val pitch = height / count
    val diameter = minOf(pitch, inner - outer - 7.dp.toPx())
    val blue = Color(0xFF396498)
    val purple = Color(0xFF955596)
    val gold = Color(0xFFD79D5A)
    val thread = .8.dp.toPx()
    val first = (outer + inner) * .5f
    val field = minOf(size.width * .32f, inner + gap * 3f)
    val warp = Brush.horizontalGradient(
        0f to Color(0xFF51171A), .18f to Color(0xFF902417),
        .46f to Color(0xFFA93920), .73f to Color(0xFF872119), 1f to Color(0xFF51171A),
        endX = gap,
    )
    val pixels = diameter.roundToInt()
    repeat(2) { side ->
        scale(if (side == 0) 1f else -1f, 1f) {
            var x = first - gap
            clipRect(0f, 0f, field, height) {
                while (x < field) {
                    val row = ((x - first) / gap).roundToInt()
                    val intensity = when (row) {
                        0 -> 1f
                        1 -> .90f
                        2 -> .45f
                        else -> .62f
                    }
                    translate(x - gap * .5f) {
                        drawRect(warp, size = Size(gap, height))
                        fun selvedge(pos: Float, tint: Color) {
                            drawLine(tint, Offset(pos, 0f), Offset(pos, height), thread)
                        }
                        selvedge(thread * 2, blue)
                        selvedge(gap - thread * 2, purple)
                        selvedge(thread * 3.6f, gold)
                        selvedge(gap - thread * 3.6f, gold)
                        repeat(count) { i ->
                            val y = (i + .5f) * pitch
                            drawImage(
                                wingTile, dstOffset = IntOffset(((gap - diameter) / 2).roundToInt(), (y - diameter / 2).roundToInt()),
                                dstSize = IntSize(pixels, pixels),
                                alpha = if (oliveBranches) intensity * .55f else intensity,
                            )
                        }
                    }
                    x += gap
                }
                if (oliveBranches) {
                    drawRect(Brush.horizontalGradient(
                        listOf(Color(0xA7440A1C), Color(0x80440A1C), Color.Transparent), endX = field,
                    ))
                }
                drawRect(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0xFF772434)),
                        startX = field - gap * .95f, endX = field,
                    ),
                )
            }
        }
    }
}
