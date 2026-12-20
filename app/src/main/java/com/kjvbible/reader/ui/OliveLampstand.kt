package com.kjvbible.reader.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R

/** Zechariah 4:2–3. One lampstand, seven lights and an olive tree on either side. */
@Composable
internal fun OliveLampstand() {
    val description = stringResource(R.string.olive_lampstand)
    Canvas(
        Modifier.widthIn(max = 300.dp).fillMaxWidth().aspectRatio(300f / 104f)
            .semantics { contentDescription = description },
    ) {
        // Keep the entire engraving in the same 300 × 104 coordinate space on narrow phones.
        scale(size.width / 300f, size.height / 104f, Offset.Zero) {
            drawOliveTree()
            scale(-1f, 1f, Offset(150f, 52f)) { drawOliveTree() }
            translate(left = 150f) { drawSevenLamps() }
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

// The twisting trunk, spreading roots and fine branch tips are a single silhouette.
private val trunk = contour(
    "M26 92 Q44 90 47 81 Q51 71 42 61 Q36 52 35 42 " +
        "Q40 52 49 58 Q56 63 55 73 Q62 63 58 51 Q55 42 60 32 " +
        "Q59 45 64 53 Q69 60 61 74 Q56 86 69 89 L82 92 " +
        "Q64 92 55 89 L47 93 L48 90 Z",
)
private val twigs = contour(
    "M49 65 Q44 49 18 46 M31 49 Q23 41 22 31 M25 40 L12 33 " +
        "M46 59 Q31 45 38 25 M37 37 Q33 27 26 22 M38 45 L50 33 " +
        "M50 62 Q55 51 49 32 Q47 23 54 14 M48 29 L39 17 " +
        "M58 67 Q69 52 80 50 Q88 48 94 37 M73 53 Q82 42 80 30 " +
        "M63 56 Q58 43 70 33 L74 22 M59 41 Q56 26 66 16 " +
        "M57 77 Q65 64 79 63 L90 56 M46 68 Q35 60 24 61 L15 56",
)
private val bark = contour("M39 91 Q57 87 51 69 Q49 61 43 57 M62 90 Q52 85 57 74 Q64 65 62 57")
private val leaf = contour("M0 0 Q-5 -7 0 -13 Q5 -7 0 0Z")
private val leafHighlight = contour("M0 0 Q-5 -7 0 -13 Q-1 -8 0 0Z")

private fun DrawScope.drawOliveTree() {
    drawPath(trunk, goldLeaf)
    drawPath(twigs, amber, style = Stroke(1.6f, cap = StrokeCap.Round))
    drawPath(bark, Color(0xFF914820), style = Stroke(1.2f))
    // Alternating leaf angles leave small gaps of burgundy between the sprays.
    fun sprig(x: Int, y: Int, angle: Int, length: Float = 1f) {
        translate(x.toFloat(), y.toFloat()) {
            rotate(angle.toFloat(), Offset.Zero) {
                scale(length, length, Offset.Zero) {
                    drawPath(leaf, Color(0xFFBCA054))
                    drawPath(leafHighlight, Color(0xFFFFDE8A))
                }
            }
        }
    }
    sprig(18, 46, -80)
    sprig(18, 46, -122, .8f)
    sprig(13, 34, -42, .94f)
    sprig(22, 38, -88, .8f)
    sprig(22, 32, -19)
    sprig(26, 43, 13, .86f)
    sprig(30, 50, -112, .83f)
    sprig(27, 24, -45)
    sprig(35, 29, -7, .85f)
    sprig(37, 39, -38, .79f)
    sprig(39, 43, 30)
    sprig(39, 19, -25)
    sprig(47, 28, 12, .75f)
    sprig(49, 37, 35, .9f)
    sprig(53, 17, -10)
    sprig(54, 17, 47, .77f)
    sprig(60, 33, 65)
    sprig(64, 20, 15, 1.1f)
    sprig(60, 45, -25, .92f)
    sprig(65, 50, 37)
    sprig(74, 24, 36, 1.1f)
    sprig(73, 33, -11, .77f)
    sprig(80, 31, 57)
    sprig(80, 42, -19, .74f)
    sprig(82, 43, 39, .87f)
    sprig(94, 38, 31)
    sprig(88, 47, 72)
    sprig(79, 51, 102, .83f)
    sprig(71, 56, 83, .77f)
    sprig(89, 58, 64, .82f)
    sprig(79, 63, 107, .93f)
    sprig(68, 67, 132)
    sprig(25, 61, -124, .96f)
    sprig(34, 62, -59, .82f)
    sprig(38, 65, -135, .94f)
    fun olive(x: Float, y: Float) {
        drawOval(amber, Offset(x, y), Size(4.5f, 6f))
        drawCircle(ivory, .9f, Offset(x + 1.7f, y + 1.6f))
    }
    olive(18f, 35f)
    olive(29f, 51f)
    olive(40f, 44f)
    olive(53f, 22f)
    olive(69f, 36f)
    olive(84f, 57f)
    olive(71f, 68f)
    drawLine(amber, Offset(14f, 95f), Offset(91f, 95f), .8f, StrokeCap.Round)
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
