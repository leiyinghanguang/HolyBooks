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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.data.Verse
import kotlin.math.PI
import kotlin.math.sin

// Anchor a passage once, including when two translations are displayed together.
internal fun Verse.hasIncenseAltarHeading(): Boolean = when (bookId) {
    2 -> chapter == 30 && verse == 1 // Instructions for the incense altar
    66 -> chapter == 8 && verse == 3 // The incense and the prayers of the saints
    else -> false
}

@Composable
internal fun IncenseAltarHeading() {
    val night = MaterialTheme.colorScheme.background.luminance() < .5f
    val clock = rememberInfiniteTransition(label = "Incense")
    val phase by clock.animateFloat(
        initialValue = 0f, targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(9_600, easing = LinearEasing)),
        label = "Rising smoke",
    )
    val smoke = remember { IncenseSmoke() }
    Box(Modifier.fillMaxWidth().padding(vertical = 4.dp).height(142.dp).testTag("incenseAltar")) {
        // Mask the woven panel inside its own layer, never the page or adjacent verses.
        Canvas(Modifier.matchParentSize().graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }) {
            inAltarFrame {
                veil()
                goldAltar(night)
            }
        }
        // Reading the clock here leaves the metalwork, embroidery and text still.
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            inAltarFrame { smoke.draw(this, phase) }
        }
    }
}

private inline fun DrawScope.inAltarFrame(block: DrawScope.() -> Unit) {
    val unit = minOf(size.width / 520f, size.height / 284f)
    translate(center.x - 260f * unit, center.y - 142f * unit) {
        scale(unit, unit, Offset.Zero) { block() }
    }
}

private val pale = Color(0xFFFFEEAF)
private val gold = Color(0xFFE8AD43)
private val umber = Color(0xFF74380C)
private val dark = Color(0xFF3A1B09)

private fun contour(data: String) = PathParser().parsePathString(data).toPath()

private fun DrawScope.veil() {
    val panel = Size(520f, 284f)
    val silk = Brush.horizontalGradient(
        0f to Color(0xFF38222F), .20f to Color(0xFF54203A), .32f to Color(0xFF922F34),
        .43f to Color(0xFF551F39), .50f to Color(0xFF351C2B), .57f to Color(0xFF541D35),
        .68f to Color(0xFF8E2C35), .80f to Color(0xFF512038), 1f to Color(0xFF38222F),
        endX = panel.width,
    )
    drawRect(silk, size = panel)
    for (i in 0..12) {
        val left = i * 40f
        val fold = Brush.horizontalGradient(
            listOf(Color(0x450C0616), Color.Transparent, Color(0x17F5A380), Color(0x450C0616)),
            left, left + 40f,
        )
        drawRect(fold, Offset(left, 0f), Size(40f, 284f))
    }
    // The same four-wing embroidery as the Bible shelf, edged in blue and purple.
    for (x in listOf(99, 139, 381, 421)) {
        for (sign in listOf(1f, -1f)) {
            fun thread(distance: Float, color: Color, width: Float) {
                val u = x + sign * distance
                drawLine(color, Offset(u, 0f), Offset(u, 284f), width)
            }
            thread(19f, Color(0xA2455F9F), 2.4f)
            thread(16f, Color(0xBF985091), 2f)
            thread(14f, Color(0xADA97843), 1.2f)
        }
        for (y in 6..268 step 30) {
            drawImage(wingTile, dstOffset = IntOffset(x - 13, y), dstSize = IntSize(26, 26),
                alpha = if (x == 139 || x == 381) .62f else .38f)
        }
    }
    drawRect(LinenTexture, size = panel)
    val mask = arrayOf(
        0f to Color.Transparent, .28f to Color.White, .72f to Color.White, 1f to Color.Transparent,
    )
    drawRect(Brush.horizontalGradient(*mask, endX = panel.width), size = panel, blendMode = BlendMode.DstIn)
    drawRect(Brush.verticalGradient(
        0f to Color.Transparent, .15f to Color.White, .79f to Color.White, .965f to Color.Transparent,
        endY = panel.height,
    ), size = panel, blendMode = BlendMode.DstIn)
}

private val brightFace = Brush.horizontalGradient(
    0f to umber, .05f to gold, .14f to pale, .24f to Color(0xFFFAD466),
    .54f to Color(0xFFBB7116), .76f to Color(0xFFEBAE31), .94f to pale, 1f to umber,
    startX = 214f, endX = 284f,
)
private val sideFace = Brush.horizontalGradient(
    listOf(dark, Color(0xFFA86112), Color(0xFFDF9C25), umber), 284f, 306f,
)
private val crown = Brush.horizontalGradient(
    listOf(umber, pale, gold, pale, Color(0xFFA46412), pale, gold, umber), 210f, 310f,
)

private fun DrawScope.goldAltar(night: Boolean) {
    val edging = if (night) Color(0xFFF0C170) else Color(0xFFA86A22)
    val base = Offset(260f, 270f)
    scale(1f, .12f, base) {
        drawCircle(Brush.radialGradient(listOf(Color(0x96522008), Color.Transparent), base, 88f), 88f, base)
    }
    for (sign in listOf(1f, -1f)) scale(sign, 1f, base) {
        drawLine(Brush.horizontalGradient(listOf(Color.Transparent, edging), 20f, 191f),
            Offset(20f, 271f), Offset(199f, 271f), 1.5f)
        drawPath(contour("M180 271 L190 267 200 271 190 275 Z"), edging)
        drawPath(contour("M197 271 L202 265 207 271 202 277 Z"), edging)
    }

    // A square top and a body two cubits high, viewed slightly from the right.
    fun metal(shape: String, fill: Brush) {
        val path = contour(shape)
        drawPath(path, fill)
        drawPath(path, LinenTexture)
        drawPath(path, dark, style = Stroke(1.1f))
    }
    metal("M214 125 L284 133 V273 L214 265 Z", brightFace)
    metal("M284 133 L306 121 V261 L284 273 Z", sideFace)
    drawPath(contour("M216 173 L282 152 V176 L216 197 Z M216 204 L282 183 V186 L216 207 Z"),
        Color(0x30FFF3C2))
    drawPath(contour("M219 148 L279 155 V261 L219 254 Z"), Color(0x805B2A06), style = Stroke(1.8f))
    drawPath(contour("M221 150 L277 157 V259 L221 252 Z"), Color(0xA2FFF1B7), style = Stroke(1f))
    drawLine(pale, Offset(283f, 133f), Offset(283f, 270f), 1.5f)
    fun rail(drop: Float) = translate(0f, drop) {
        metal("M211 124 L284 132 309 119 V126 L284 139 211 131 Z", crown)
        drawPath(contour("M211 125 L284 133 309 120"), pale, style = Stroke(1.8f))
        drawPath(contour("M211 130 L284 138 309 125"), umber, style = Stroke(1f))
    }
    rail(134f)
    rail(11f)
    metal("M211 124 L236 111 309 119 284 132 Z", crown)
    drawPath(contour("M221 123 L238 114 299 120 282 129 Z"), dark)
    for (i in 0..9) {
        val x = 230f + i * 6.2f
        val y = 119f + i * .62f
        drawCircle(Color(0xFF9D4019), 2.6f, Offset(x, y))
        drawCircle(Color(0xFFFFB341), 1.5f, Offset(x + 3f, y - 1f))
    }
    rail(0f)
    // Cast edge and two rings for the carrying poles.
    for (i in 0..10) {
        val x = 214f + i * 6.4f
        val y = 132f + i * .72f
        drawLine(umber, Offset(x, y), Offset(x, y + 3.8f), 3.6f)
        drawLine(pale, Offset(x, y), Offset(x, y + 3f), 1.5f)
    }
    for ((x, y) in listOf(214f to 148f, 303f to 145f)) {
        drawCircle(umber, 4.5f, Offset(x, y))
        drawCircle(pale, 2.6f, Offset(x, y))
        val ring = Brush.verticalGradient(listOf(gold, pale, umber, pale, gold), y, y + 17f)
        val point = Offset(x - 6f, y + 1f)
        drawOval(dark, point, Size(12f, 16f), style = Stroke(5.5f))
        drawOval(ring, point, Size(12f, 16f), style = Stroke(3.6f))
    }
    fun horn(x: Float, y: Float, direction: Float) = translate(x, y) {
        scale(direction, 1f, Offset.Zero) {
            val tip = contour("M-9 0 Q1 -5 4 -19 Q7 -9 2 2 L0 5 Z")
            drawPath(tip, Brush.horizontalGradient(listOf(gold, pale, umber, gold), -9f, 5f))
            drawPath(tip, umber, style = Stroke(.8f))
            drawPath(contour("M-8 0 Q1 -5 4 -19"), pale, style = Stroke(1.4f))
        }
    }
    horn(236f, 112f, -1f)
    horn(307f, 120f, 1f)
    horn(213f, 125f, -1f)
    horn(284f, 133f, 1f)
}

// Height delays each eddy, so a curl travels up from the coals and dissipates.
// Multiple translucent edges give the plume a soft core without a blur filter.
private class IncenseSmoke {
    private val path = Path()
    private val x = FloatArray(45)
    private val radius = FloatArray(x.size)
    private val smoke = Brush.verticalGradient(
        0f to Color.Transparent, .22f to Color(0x85E1D5E0), .62f to Color(0xDAFFF5DA),
        .94f to Color(0xFFFFF3CB), 1f to Color.Transparent, startY = 2f, endY = 124f,
    )
    private val glow = Brush.radialGradient(
        listOf(Color(0x93FFC865), Color.Transparent), Offset(260f, 119f), 31f,
    )

    fun draw(scope: DrawScope, t: Float) = with(scope) {
        drawCircle(glow, 31f, Offset(260f, 119f), alpha = .81f + .13f * sin(4f * t))
        for (plume in -1..1) {
            for (i in x.indices) {
                val h = i.toFloat() / x.lastIndex
                val current = t - h * 3.9f
                val billow = sin(3f * current + 1.9f * plume)
                x[i] = 260f + plume * (8f + 9f * h) + h * (
                    22f * sin(2f * current) + 14f * billow + 6f * sin(5f * current + plume)
                )
                radius[i] = 1.4f + h * (10f + 5f * billow + 3f * sin(4f * current - plume))
            }
            for (layer in 1..5) {
                val spread = layer * .43f
                path.reset()
                path.moveTo(x[0], 124f)
                for (i in x.indices) path.lineTo(x[i] + spread * radius[i], 124f - i * 2.8f)
                for (i in x.lastIndex downTo 0) path.lineTo(x[i] - spread * radius[i], 124f - i * 2.8f)
                path.close()
                drawPath(path, smoke, alpha = (6 - layer) * if (plume == 0) .042f else .022f)
            }
        }
    }
}
