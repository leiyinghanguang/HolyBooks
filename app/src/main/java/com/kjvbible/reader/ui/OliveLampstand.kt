package com.kjvbible.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R

/** Zechariah 4:2–3. One lampstand, seven lights and an olive tree on either side. */
@Composable
internal fun GoldenLampstand() {
    val description = stringResource(R.string.olive_lampstand)
    Canvas(
        Modifier.widthIn(max = 96.dp).fillMaxWidth().aspectRatio(1f)
            .semantics { contentDescription = description },
    ) {
        scale(size.width / 104f, size.height / 104f, Offset.Zero) {
            translate(left = 52f) { drawSevenLamps() }
        }
    }
}

private val ivory = Color(0xFFFFEDB1)
private val amber = Color(0xFFE9B65E)
private val bronze = Color(0xFFBD813D)
private val goldLeaf = Brush.verticalGradient(
    listOf(ivory, amber, ivory, amber), startY = 16f, endY = 92f,
)

private fun contour(data: String) = PathParser().parsePathString(data).toPath()

// A narrow slice of each tree is printed in the margin of the scrolling items.
// Use each row's real height (including wrapped text) instead of a scroll estimate.
internal fun Modifier.oliveTips(ink: Color, row: Int = 0, column: Int = 0, columns: Int = 1): Modifier {
    if (row >= 5 || row == 2) return this
    return drawBehind {
        val unit = 1.dp.toPx()
        val left = if (layoutDirection == LayoutDirection.Ltr) column else columns - 1 - column
        fun DrawScope.sprays() {
            clipRect(right = 10f * unit) {
                scale(unit, size.height / 54f, Offset.Zero) {
                    translate(top = -54f * row) {
                        drawPath(edgeTwigs, ink, alpha = .40f, style = Stroke(1.15f, cap = StrokeCap.Round))
                        drawPath(edgeLeaves, ink, alpha = .48f)
                    }
                }
            }
        }
        if (left == 0) sprays()
        if (left == columns - 1) scale(-1f, 1f) { sprays() }
    }
}

// The trunk and roots lie beyond the paper. Only two tapering sprays reach inside.
private val edgeTwigs = contour(
    "M-7 103 Q5 81 3 49 Q1 35 5 23 M2 79 Q1 66 8 58 M3 52 L-4 38 " +
        "M-8 254 Q3 235 2 212 Q1 194 6 180 M2 225 Q6 217 7 205 M2 208 L-5 192",
)
private val edgeLeaves = contour(
    "M4 28 Q1 16 9 9 Q10 18 4 28 M2 39 Q3 27 9 26 Q9 34 2 39 " +
        "M2 46 Q-5 40 -3 30 Q2 35 2 46 M4 67 Q3 55 10 49 Q10 60 4 67 " +
        "M2 82 Q4 70 9 69 Q10 77 2 82 M0 91 Q3 84 9 84 Q7 92 0 91 " +
        "M4 187 Q3 175 9 169 Q10 180 4 187 M2 200 Q4 189 10 187 Q9 197 2 200 " +
        "M1 206 Q-5 199 -2 190 Q2 196 1 206 M6 212 Q4 202 10 197 Q10 207 6 212 " +
        "M2 226 Q3 215 10 214 Q9 222 2 226 M0 235 Q2 227 8 226 Q6 234 0 235",
)

// Only the inner boughs of two much larger trees enter the cloth. Their reach
// is bounded by the available width and the space above the title.
internal fun DrawScope.drawOliveCanopies(inset: Float, height: Float) {
    val width = minOf(inset * 1.38f, size.width * .195f)
    val rise = minOf(height, 208.dp.toPx())
    fun DrawScope.crown() {
        clipRect(right = width, bottom = height) {
            scale(width / 86f, rise / 204f, Offset.Zero) {
                translate(left = -11f) { drawCrown() }
            }
        }
    }
    crown()
    scale(-1f, 1f) { crown() }
}

private val boughs = contour(
    "M-22 134 C-13 100 3 98 11 72 Q17 49 44 36 Q60 28 68 14 " +
        "Q63 30 45 39 C24 52 19 57 15 76 Q7 101 -6 120Z " +
        "M-12 91 C-3 74 26 83 48 62 C36 80 14 80 5 86 Q-4 90 -10 102Z " +
        "M-12 206 Q-9 160 12 142 Q25 131 27 114 Q28 133 14 145 Q-1 161 -3 198Z",
)
private val twigs = contour(
    "M10 79 Q15 59 2 35 M10 51 L13 26 M21 54 Q19 40 33 23 M39 42 Q47 32 47 18 " +
        "M54 31 Q67 29 73 23 M33 46 Q51 47 63 38 M11 80 Q36 63 38 51 " +
        "M37 70 Q52 59 64 58 M4 86 Q22 78 45 88 Q58 92 66 84 M1 88 Q20 88 30 105 " +
        "M-10 125 Q4 102 20 101 M-9 187 Q-3 159 7 129 M7 148 Q8 138 18 128 " +
        "M-6 173 Q8 154 26 153 M-8 194 Q-3 179 12 174 " +
        "M26 27 L22 34 M47 24 L53 29 M35 46 L39 53 M52 62 Q57 68 55 75 " +
        "M35 70 L30 76 M11 105 L21 114 M13 145 L19 149",
)
private val leaf = contour("M0 0 C-6 -7 -5 -15 1 -21 Q7 -10 0 0Z")
private val leafHighlight = contour("M0 0 C-6 -7 -5 -15 1 -21 Q-2 -11 0 0Z")

private fun DrawScope.drawCrown() {
    drawPath(boughs, branchGold)
    drawPath(twigs, branchGold, style = Stroke(1.45f, cap = StrokeCap.Round))
    fun sprig(x: Int, y: Int, angle: Int, length: Float = 1f) {
        translate(x.toFloat(), y.toFloat()) {
            rotate(angle.toFloat(), Offset.Zero) {
                scale(length, length, Offset.Zero) {
                    drawPath(leaf, Color(0xFFB98942))
                    drawPath(leafHighlight, Color(0xFFEEC780))
                }
            }
        }
    }
    sprig(13, 29, 8)
    sprig(12, 49, 11, .77f)
    sprig(27, 31, 21)
    sprig(32, 44, 29, .86f)
    sprig(46, 23, 7, .82f)
    sprig(60, 26, 25, 1.06f)
    sprig(66, 27, 63, .95f)
    sprig(59, 40, 67)
    sprig(45, 44, 80, .84f)
    sprig(25, 57, 58, .91f)
    sprig(24, 70, 35, .9f)
    sprig(34, 71, 68, .85f)
    sprig(46, 64, 36, .78f)
    sprig(60, 59, 57)
    sprig(32, 84, 71)
    sprig(65, 85, 53, .94f)
    sprig(55, 89, 92)
    sprig(44, 88, 114, .88f)
    sprig(21, 93, 81)
    sprig(25, 99, 124)
    sprig(15, 100, 52, .8f)
    sprig(13, 134, 22, .8f)
    sprig(23, 131, 13, .88f)
    sprig(12, 143, 66)
    sprig(20, 154, 63)
    sprig(10, 158, 101, .87f)
    sprig(6, 176, 64, .82f)
    fun olive(x: Int, y: Int, tilt: Float) {
        translate(x.toFloat(), y.toFloat()) {
            rotate(tilt, Offset.Zero) {
                drawOval(amber, Offset(-3.6f, -5f), Size(7.2f, 10f))
                drawOval(Color(0xFF946022), Offset(-2.6f, -4f), Size(5.2f, 7.9f))
                drawOval(ivory, Offset(-2.1f, -3.6f), Size(2.8f, 4.6f))
            }
        }
    }
    olive(22, 34, 17f)
    olive(53, 29, 22f)
    olive(39, 53, 28f)
    olive(55, 75, 26f)
    olive(30, 76, 35f)
    olive(21, 114, 16f)
    olive(19, 149, 24f)
}

private val branchGold = Brush.verticalGradient(
    listOf(Color(0xFFD8AC67), Color(0xFFE8BE78), Color(0xFFBD8848)), startY = 20f, endY = 190f,
)

private val flame = contour("M0 -2 C-6 -5 -1 -9 0 -14 C1 -9 6 -6 0 -2Z")
private val cup = contour("M-5 0 H5 Q4 5 0 6 Q-4 5 -5 0Z")
private val plinth = contour("M-3 78 H3 Q3 86 13 89 H-13 Q-3 86 -3 78Z")
private val arms = Path().apply {
    for (branch in 1..3) {
        val x = branch * 13f
        val y = 35f + branch * 12f
        moveTo(0f, y)
        cubicTo(x * .62f, y, x, y - x * .49f, x, 30f)
    }
}

internal fun DrawScope.drawSevenLamps() {
    val glow = Offset(0f, 28f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0x48FFC457), Color.Transparent), glow, 53f),
        radius = 53f, center = glow,
    )
    fun bar(halfWidth: Float, y: Float, width: Float) {
        drawLine(goldLeaf, Offset(-halfWidth, y), Offset(halfWidth, y), width, StrokeCap.Round)
    }
    for (side in listOf(-1f, 1f)) {
        scale(side, 1f, Offset.Zero) {
            drawPath(arms, bronze, style = Stroke(3.9f))
            drawPath(arms, goldLeaf, style = Stroke(2.6f))
        }
    }
    drawLine(goldLeaf, Offset(0f, 22f), Offset(0f, 82f), 4f)
    for (joint in 0..3) {
        val y = 35f + 12 * joint
        drawCircle(amber, 3.9f, Offset(0f, y))
        bar(3.3f, y - 1f, 1.6f)
    }
    drawPath(plinth, goldLeaf)
    bar(5f, 80f, 2.4f)
    bar(14f, 89f, 2.6f)
    bar(19f, 94f, 3.5f)
    for (lamp in -3..3) {
        translate(lamp * 13f, if (lamp == 0) 17f else 25f) {
            drawCircle(Color(0x35FFD269), 6.5f, Offset(0f, -7f))
            drawPath(flame, Color(0xFFFFF2BF))
            drawPath(cup, amber)
            drawLine(ivory, Offset(-5f, 0f), Offset(5f, 0f), 1.9f, StrokeCap.Round)
            drawCircle(ivory, 1.8f, Offset(0f, 6f))
        }
    }
}
