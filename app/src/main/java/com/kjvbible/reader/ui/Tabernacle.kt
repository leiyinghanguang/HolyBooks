package com.kjvbible.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

private val Gold = Color(0xFFF1C77B)
private val Flax = Color(0xFFFFECCD)

// Exodus 26:1-6: two groups of five panels, blue loops and gold clasps.
@Composable
internal fun WovenEdge(modifier: Modifier) {
    val yarn = listOf(Color(0xFF397DB9), Color(0xFF81599A), Color(0xFFBE434F), Flax)
    Canvas(modifier.height(15.dp)) {
        val w = size.width / 10f
        val h = size.height
        val unit = minOf(h / 2, w / 3)
        repeat(10) { i ->
            val x = w * (i + .5f)
            val c = yarn[minOf(i, 9-i) % yarn.size]
            drawLine(c, Offset(i * w, h * .5f), Offset((i + 1)*w, h * .5f), h * .52f)
            for (side in listOf(-1, 1)) {
                val end = Offset(x + side * unit, h * .5f)
                drawLine(Gold, Offset(x, h * .14f), end, 1.dp.toPx())
                drawLine(Gold, Offset(x, h * .86f), end, 1.dp.toPx())
            }
        }
        for (y in listOf(h * .11f, h * .89f)) drawLine(Gold, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
        for (side in listOf(-1, 1)) {
            drawCircle(Color(0xFF72C5FF), unit * .6f, center + Offset(side * unit * .8f, 0f), style = Stroke(1.6.dp.toPx()))
        }
        drawLine(Gold, center - Offset(unit, 0f), center + Offset(unit, 0f), 2.dp.toPx(), StrokeCap.Round)
    }
}

// Exodus 25:31-37: paired branches, almond blossoms, seven lamps.
@Composable
internal fun Lampstand(modifier: Modifier) {
    Canvas(modifier.size(96.dp, 88.dp)) {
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
