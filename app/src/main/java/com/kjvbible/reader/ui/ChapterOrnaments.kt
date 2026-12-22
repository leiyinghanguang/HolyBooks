package com.kjvbible.reader.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import kotlin.math.PI

@Composable
internal fun ChapterOrnaments() {
    val description = stringResource(R.string.chapter_ornaments)
    val clock = rememberInfiniteTransition(label = "Chapter ornaments")
    val phase by clock.animateFloat(
        initialValue = 0f, targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9_600, easing = LinearEasing)),
        label = "Lamp flames and incense",
    )
    val flame = remember { Path() }
    // The red cloth is dark in both themes.
    val smoke = remember { IncenseSmoke(night = true) }
    Box(
        // Leave the woven circles and both pairs of columns clear.
        Modifier.widthIn(max = 250.dp).fillMaxWidth(.72f).height(13.dp)
            .semantics { contentDescription = description },
    ) {
        Canvas(Modifier.matchParentSize()) {
            inChapterRow { spacing ->
                translate(left = -spacing) { chapterLampstand() }
                // The table faces left, with its far end towards the center of the cloth.
                translate(spacing, 12f) {
                    scale(-.44f, .54f, Offset.Zero) {
                        translate(left = -158f) { showbreadTable() }
                    }
                }
            }
            inAltarFrame { goldAltar(night = true) }
        }
        // Only these two details need a new frame as the clock advances.
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            inChapterRow { spacing ->
                translate(left = -spacing) { drawFlames(phase * 2f, flame, sideView = true) }
            }
            inAltarFrame { smoke.draw(this, phase) }
        }
    }
}

// Keep the physical placement in RTL editions too. The lampstand uses a 104-unit square.
private inline fun DrawScope.inChapterRow(draw: DrawScope.(Float) -> Unit) {
    val unit = minOf(size.height / 104f, size.width / 520f)
    if (unit <= 0f) return
    val spacing = size.width / (3f * unit)
    translate(center.x, size.height - 104f * unit) {
        scale(unit, unit, Offset.Zero) { draw(spacing) }
    }
}

private val ink = Color(0xFF4B200F)
private val bronze = Color(0xFF904715)
private val honey = Color(0xFFE69A2C)
private val gold = Color(0xFFFFD473)
private val light = Color(0xFFFFF1B6)

private fun shape(data: String) = PathParser().parsePathString(data).toPath()

private fun DrawScope.outlined(path: Path, brush: Brush) {
    drawPath(path, brush)
    drawPath(path, ink, style = Stroke(1.1f))
}

/** Exodus 25:23–30 and Leviticus 24:5–7. The long sides recede by six degrees. */
private fun DrawScope.showbreadTable() {
    translate(87f, 61f) { legsAndPole() }
    translate(115f, 77f) { legsAndPole() }
    drawPath(tabletop, topGold)
    drawPath(tabletop, light, style = Stroke(1.5f))
    translate(133f, 64f) { breadStack() }
    translate(183f, 59f) { breadStack() }
    translate(115f, 77f) {
        outlined(sideRim, sideGold)
        for (i in 0 until 5) {
            val start = Offset(-28f + i * 5.6f, -16f + i * 3.2f)
            drawLine(bronze, start, start + Offset(0f, 9f), 1.3f)
            drawLine(gold, start + Offset(1f, 0f), start + Offset(1f, 9f), .8f)
        }
        rotate(-6f, Offset.Zero) { moulding() }
    }
}

private val shaft = shape("M-4 12 H4 L3 83 Q0 85 -3 83 Z")
private val shaftGold = Brush.horizontalGradient(listOf(bronze, light, gold, honey, bronze), -4f, 4f)
private val poleGold = Brush.verticalGradient(listOf(bronze, light, gold, bronze, ink), 22f, 29f)
private val ringGold = Brush.verticalGradient(listOf(light, gold, bronze, gold), 18f, 33f)

private fun DrawScope.legsAndPole() {
    for (i in 0..1) translate(4f + 106f * i, -11f * i) {
        drawOval(Color(0x6833070C), Offset(-10f, 80f), Size(22f, 6f))
        outlined(shaft, shaftGold)
        drawLine(light, Offset(-1f, 33f), Offset(-1f, 76f), .9f)
        for (y in listOf(16f, 33f, 77f)) {
            drawRect(ink, Offset(-5f, y), Size(10f, 5f))
            drawRect(shaftGold, Offset(-4.5f, y + .6f), Size(9f, 3.5f))
            drawLine(light, Offset(-4f, y + .8f), Offset(4f, y + .8f), .9f)
        }
    }
    rotate(-6f, Offset.Zero) {
        for (x in listOf(1f, 108f)) {
            drawCircle(ink, 8f, Offset(x, 25.5f))
            drawCircle(ringGold, 6f, Offset(x, 25.5f), style = Stroke(3f))
        }
        drawRect(poleGold, Offset(-85f, 22f), Size(279f, 7f))
        drawOval(gold, Offset(-86f, 22f), Size(3f, 7f))
        for (x in listOf(1f, 108f)) {
            drawArc(ink, 90f, 180f, false, Offset(x - 5f, 19.5f), Size(10f, 12f), style = Stroke(5f))
            drawArc(ringGold, 90f, 180f, false, Offset(x - 5f, 19.5f), Size(10f, 12f), style = Stroke(3f))
        }
    }
}

private val tabletop = shape("M87 61 L201 49 L229 65 L115 77 Z")
private val topGold = Brush.verticalGradient(listOf(honey, bronze, light), 49f, 77f)
private val sideRim = shape("M0 0 L-28 -16 V1 L0 17 Z")
private val sideGold = Brush.horizontalGradient(listOf(honey, bronze, honey, bronze), -28f, 0f)
private val frontGold = Brush.horizontalGradient(
    listOf(honey, light, gold, honey, bronze, honey, light, honey), 0f, 115f,
)
private val crown = Path().apply {
    moveTo(0f, 16f)
    for (i in 0 until 16) {
        val x = i * 7.16f
        lineTo(x, 0f)
        lineTo(x + 3.58f, -4f)
        lineTo(x + 7.16f, 0f)
    }
    lineTo(114.56f, 16f)
    close()
}

private fun DrawScope.moulding() {
    outlined(crown, frontGold)
    for (i in 0 until 16) {
        val x = i * 7.16f
        drawLine(bronze, Offset(x, 0f), Offset(x, 9f), 1f)
        drawLine(light, Offset(x + 1.4f, 0f), Offset(x + 1.4f, 9f), 1f)
        drawCircle(light, 1f, Offset(x + 3.6f, .2f))
    }
    for (y in listOf(9f, 14f)) {
        drawLine(bronze, Offset(0f, y + 1f), Offset(115f, y + 1f), 2f)
        drawLine(light, Offset(0f, y), Offset(115f, y), 1.3f)
        drawLine(gold, Offset(0f, y), Offset(-26f, y - 19f), 1.4f)
    }
}

private val loaf = shape("M-22 0 C-22 -9 20 -9 22 -1 Q23 4 17 6 C12 8 -5 9 -13 7 Q-23 5 -22 0 Z")
private val crust = Brush.horizontalGradient(
    listOf(Color(0xFF713313), Color(0xFFD3894A), Color(0xFFA55A2B), Color(0xFF532312)), -22f, 22f,
)
private val loafTop = Brush.verticalGradient(listOf(Color(0xFF92401D), Color(0xFFFFCA82)), -7f, 3f)
private val flour = shape("M-19 1 Q-16 4 -8 4 L-12 5 Q-18 4 -19 1 M-6 5 L0 4 L-3 5.5 Z M6 4 L9 3 L8 4 Z")
private val dish = shape("M14 -11 Q13 -5 3 -4 L2 -2 L6 0 Q0 3 -6 0 L-2 -2 V-4 Q-13 -5 -14 -11 Z")
private val bowlGold = Brush.horizontalGradient(listOf(bronze, light, honey, bronze, light, honey), -14f, 14f)

private fun DrawScope.breadStack() {
    drawOval(Color(0x90351607), Offset(-23f, -3f), Size(49f, 13f))
    for (i in 0 until 6) translate(if (i % 2 == 0) -.5f else .5f, -7.5f * i) {
        outlined(loaf, crust)
        drawOval(loafTop, Offset(-21f, -6.5f), Size(42f, 10f))
        drawPath(flour, Color(0xBFFFF1C2))
        drawPath(loaf, LinenTexture)
    }
    translate(top = -39f) {
        for (x in listOf(-14f, 14f)) {
            drawCircle(ink, 4.4f, Offset(x, -9f), style = Stroke(3.4f))
            drawCircle(gold, 4.4f, Offset(x, -9f), style = Stroke(1.8f))
        }
        outlined(dish, bowlGold)
        drawOval(bronze, Offset(-14f, -14f), Size(28f, 6f))
        drawOval(gold, Offset(-14f, -14f), Size(28f, 6f), style = Stroke(1.5f))
        drawCircle(gold, 3f, Offset(0f, -14f))
        drawCircle(light, 2.6f, Offset(-4f, -12f))
        drawCircle(Color(0xFFFFF9E2), 2.4f, Offset(2f, -13f))
        drawCircle(light, 1.8f, Offset(6f, -12f))
    }
}
