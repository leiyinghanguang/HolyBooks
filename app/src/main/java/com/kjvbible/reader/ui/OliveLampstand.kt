package com.kjvbible.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import kotlin.math.roundToInt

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

// A fine gold trunk runs from each lower corner to the crown on the cloth.
// Draw behind the scrolling rows so neither the text nor the touch targets move.
@Composable
internal fun OliveMargins(width: Dp, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.tertiary
    val paper = MaterialTheme.colorScheme.surface
    Canvas(modifier.testTag("oliveMargins")) {
        val unit = width.toPx() / 24f
        val height = size.height / unit
        val segments = ((height - 40f) / 120f).roundToInt().coerceAtLeast(1)
        val step = (height - 40f) / segments
        if (step <= 0f) return@Canvas
        fun DrawScope.margin() {
            scale(unit, unit, Offset.Zero) {
                drawPath(tip, ink, alpha = .76f)
                for (i in 0 until segments) {
                    translate(top = 20f + i * step) {
                        scale(if (i % 2 == 0) 1f else -1f, step / 120f, Offset(12f, 0f)) {
                            drawPath(stem, ink, alpha = .8f)
                            drawPath(grain, paper, alpha = .68f, style = Stroke(.85f))
                            drawPath(filaments, ink, alpha = .68f, style = Stroke(.85f))
                            drawPath(buds, ink, alpha = .8f)
                            drawOval(ink, Offset(5.2f, 36f), Size(3.4f, 4.6f), alpha = .82f)
                            drawOval(ink, Offset(15.4f, 86f), Size(3.4f, 4.6f), alpha = .82f)
                        }
                    }
                }
                translate(top = height - 20f) { drawPath(roots, ink, alpha = .8f) }
            }
        }
        margin()
        scale(-1f, 1f) { margin() }
    }
}

private val roots = contour(
    "M9.5 0 C10 9 8 14 1 16 Q8 16 10 14 L7 18 Q12 17 13 13 Q16 16 23 16 " +
        "Q15 12 15 9 L20 12 Q14 7 14.5 0Z M1 18.5H23V19.4H1Z",
)
private val tip = contour(
    "M9.5 20 Q10 12 5 8 Q10 10 12 15 Q15 10 19 10 Q14 13 14.5 20Z M12 13 Q8 7 12 2 Q16 7 12 13Z",
)
private val stem = contour(
    "M9.5 0 C10 22 14 36 9 55 C5 72 10 84 11 98 Q12 107 9.5 120 H14.5 " +
        "Q17 106 15 96 C12 79 10 72 14 55 C19 36 14 21 14.5 0Z",
)
private val grain = contour("M12 0 C12 22 17 36 11.5 55 C7 72 10 76 12 86 M13 96 Q15 107 12 120")
private val filaments = contour(
    "M12 54 Q3 41 7 21 M8 38 L3 29 M11 48 Q12 38 8 31 M11 62 Q21 51 19 37 " +
        "M12 100 Q22 85 17 68 M16 84 L20 76 M13 107 Q3 100 5 83",
)
private val buds = contour(
    "M7 26 Q3 19 9 10 Q10 19 7 26 M6 37 Q1 34 2 23 Q6 27 6 37 M9 33 Q6 26 10 23 Q13 29 9 33 " +
        "M19 43 Q16 35 20 27 Q23 35 19 43 M16 56 Q16 48 22 44 Q22 50 16 56 " +
        "M17 73 Q12 68 18 59 Q20 65 17 73 M18 83 Q17 73 22 70 Q23 78 18 83 " +
        "M6 88 Q1 80 6 72 Q9 80 6 88 M7 98 Q5 91 9 86 Q12 93 7 98 M9 104 Q2 102 2 92 Q7 97 9 104",
)

// The tree widens only above the title. Keep the lower boughs inside the
// reserved margins even when accessibility settings make the panel taller.
internal fun DrawScope.drawOliveCanopies(border: Float, inset: Float) {
    val width = minOf(inset * 2.05f, size.width * .31f)
    val xScale = width / 110f
    val yScale = minOf(size.height / 214f, 1.dp.toPx())
    val height = size.height / yScale
    fun DrawScope.crown() {
        translate(left = border / 2f - 12f * xScale) {
            scale(xScale, yScale, Offset.Zero) { drawCrown(height) }
        }
    }
    crown()
    scale(-1f, 1f) { crown() }
}

private val wood = Brush.verticalGradient(
    listOf(ivory, amber, Color(0xFFD29A47), ivory, amber), startY = 16f, endY = 214f,
)
private val trunk = contour(
    "M9 214 C10 187 18 177 13 153 Q14 143 20 131 C32 107 14 103 16 77 " +
        "Q18 93 26 101 C29 73 50 69 50 42 C55 66 33 80 32 103 " +
        "C34 127 20 133 21 157 C24 177 14 189 15 214Z",
)
private val boughs = contour(
    "M18 162 C23 137 42 142 42 106 Q45 131 30 143 Q19 155 21 176Z " +
        "M26 132 Q29 103 54 92 Q86 77 83 53 Q87 79 56 95 Q32 108 29 127Z " +
        "M32 88 C37 66 18 65 28 32 Q24 51 33 61 Q38 70 35 82Z " +
        "M43 67 C57 44 81 47 90 22 Q88 38 68 46 Q54 52 43 73Z",
)
private val bark = contour(
    "M12 214 C11 189 25 181 17 155 Q16 150 23 137 Q32 123 29 105 Q26 91 43 70 " +
        "M17 163 Q20 177 14 190 M23 137 Q16 154 16 164",
)
private val twigs = contour(
    "M16 171 Q6 156 9 137 M25 124 Q9 113 10 98 M30 141 Q30 128 36 121 " +
        "M42 118 Q41 110 47 104 M17 87 Q17 67 9 58 M24 101 Q23 89 26 82 " +
        "M49 100 Q66 92 73 95 M61 89 Q62 69 77 61 M69 82 Q85 77 95 66 " +
        "M46 100 Q45 82 58 73 M36 66 Q31 52 36 43 M30 59 Q14 47 16 36 " +
        "M50 50 Q45 38 57 25 M50 50 Q64 39 74 25 M47 62 Q60 58 71 54 " +
        "M80 38 Q93 34 99 25 M27 46 Q24 34 33 24 M70 45 Q85 43 92 48",
)
private val leaf = contour("M0 0 C-4 -5 -4 -12 1 -18 Q6 -7 0 0Z")
private val leafHighlight = contour("M0 0 C-4 -5 -4 -12 1 -18 Q-1 -11 0 0Z")

private fun DrawScope.drawCrown(height: Float) {
    // Scale just the bare wood below the last branch for multiline buttons or titles.
    fun DrawScope.drawWood() {
        drawPath(trunk, wood)
        drawPath(bark, Color(0xFF904321), style = Stroke(1.15f))
    }
    clipRect(right = 110f, bottom = 170f) { drawWood() }
    clipRect(top = 170f, right = 110f, bottom = height) {
        scale(1f, (height - 170f) / 44f, Offset(12f, 170f)) { drawWood() }
    }
    drawPath(boughs, wood)
    drawPath(twigs, wood, style = Stroke(1.45f, cap = StrokeCap.Round))

    fun sprig(x: Int, y: Int, angle: Int, length: Float = 1f) {
        translate(x.toFloat(), y.toFloat()) {
            rotate(angle.toFloat(), Offset.Zero) {
                scale(length, length, Offset.Zero) {
                    drawPath(leaf, Color(0xFFD0A148))
                    drawPath(leafHighlight, Color(0xFFFFE7A3))
                }
            }
        }
    }
    sprig(10, 154, -23, .82f)
    sprig(9, 139, 6, .92f)
    sprig(11, 148, 26, .73f)
    sprig(21, 157, 60)
    sprig(30, 142, 69, .82f)
    sprig(31, 133, 3, .76f)
    sprig(40, 125, 44, .8f)
    sprig(43, 113, 18, .83f)
    sprig(16, 115, -12)
    sprig(12, 109, -31, .85f)
    sprig(10, 99, -8, .87f)
    sprig(17, 88, -15)
    sprig(15, 75, -47, .8f)
    sprig(10, 60, -12, .77f)
    sprig(24, 92, -9)
    sprig(26, 84, -36, .88f)
    sprig(32, 68, -48)
    sprig(30, 60, -70, .8f)
    sprig(19, 45, -46)
    sprig(16, 37, -13)
    sprig(27, 40, -23)
    sprig(33, 25, 12)
    sprig(36, 48, -6, .9f)
    sprig(37, 56, 23, .86f)
    sprig(43, 70, 7, .8f)
    sprig(49, 40, -20, .8f)
    sprig(56, 26, 9)
    sprig(59, 40, 5, .81f)
    sprig(73, 26, 16, 1.04f)
    sprig(76, 40, -7, .8f)
    sprig(88, 30, 13)
    sprig(97, 28, 41, .92f)
    sprig(87, 36, 83, .94f)
    sprig(91, 47, 81, .85f)
    sprig(66, 47, 75, .9f)
    sprig(53, 61, 33)
    sprig(68, 56, 68)
    sprig(52, 62, 86, .77f)
    sprig(40, 89, 18)
    sprig(51, 81, 47, .89f)
    sprig(45, 91, 65, .88f)
    sprig(61, 86, 17, .88f)
    sprig(75, 64, 29, .79f)
    sprig(71, 78, 17, .73f)
    sprig(83, 66, 9, .87f)
    sprig(93, 68, 38)
    sprig(86, 75, 73, .96f)
    sprig(77, 79, 96)
    sprig(65, 87, 87)
    sprig(72, 95, 88, .96f)
    sprig(58, 95, 109)
    fun olive(x: Int, y: Int, tilt: Float) {
        translate(x.toFloat(), y.toFloat()) {
            rotate(tilt, Offset.Zero) {
                drawOval(amber, Offset(-3.3f, -4.5f), Size(6.6f, 9f))
                drawOval(Color(0xFF99601B), Offset(-2.25f, -3.5f), Size(4.5f, 6.8f))
                drawOval(ivory, Offset(-1.9f, -3.4f), Size(2.6f, 4.2f))
            }
        }
    }
    olive(33, 150, 30f)
    olive(18, 124, -21f)
    olive(37, 119, 10f)
    olive(21, 68, -34f)
    olive(38, 34, 19f)
    olive(45, 48, -8f)
    olive(66, 34, 30f)
    olive(87, 43, 29f)
    olive(64, 69, 15f)
    olive(53, 87, 42f)
    olive(89, 87, 28f)
    olive(56, 104, 12f)
}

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

private fun DrawScope.drawSevenLamps() {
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
