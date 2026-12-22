package com.kjvbible.reader.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Zechariah 4:2–3. One lampstand, seven lights and an olive tree on either side. */
@Composable
internal fun GoldenLampstand() {
    val description = stringResource(R.string.olive_lampstand)
    val clock = rememberInfiniteTransition(label = "Oil lamps")
    val phase by clock.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4_800, easing = LinearEasing)),
        label = "Flame movement",
    )
    val flame = remember { Path() }
    Box(
        Modifier.widthIn(max = 96.dp).fillMaxWidth().aspectRatio(1f)
            .semantics { contentDescription = description },
    ) {
        Canvas(Modifier.matchParentSize()) {
            inLampSpace { lampBackdrop() }
        }
        // The light spreads across the wall behind each wick. Keep the chased
        // cups, stem and branches on an opaque layer in front of the reflection.
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            inLampSpace {
                for (lamp in -3..3) {
                    val flicker = lampBurn(phase, lamp * 2.4f)
                    translate(lamp * LampPitch, RimY - 6f) {
                        scale(1.12f, .66f, Offset.Zero) {
                            drawCircle(wallGlow, 21f, Offset.Zero, alpha = .46f + .23f * flicker)
                        }
                    }
                }
            }
        }
        Canvas(Modifier.matchParentSize()) {
            inLampSpace { lampstandBody() }
        }
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            inLampSpace { drawFlames(phase, flame) }
        }
    }
}

private inline fun DrawScope.inLampSpace(draw: DrawScope.() -> Unit) {
    scale(size.width / 104f, size.height / 104f, Offset.Zero) {
        translate(left = 52f) { draw() }
    }
}

private val ivory = Color(0xFFFFEDB1)
private val amber = Color(0xFFE9B65E)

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

// The front elevation keeps all seven lamps legible. The oil, rims and foot
// are seen slightly from above. Coordinates are relative to the central shaft.
private const val LampPitch = 13.3f
private const val RimY = 17f
private val umber = Color(0xFF692F11)
private val glint = Color(0xFFFFF4C0)
private val giltEdge = Color(0xFFEAB552)

private fun chasedGold(radius: Float) = Brush.horizontalGradient(
    0f to Color(0xFF975218), .13f to giltEdge, .31f to glint, .53f to Color(0xFFFFD77A),
    .75f to Color(0xFFAA5A15), .91f to Color(0xFFF1BA53), 1f to Color(0xFF8A4515),
    startX = -radius, endX = radius,
)

// Bake the wall on its own transparent surface, so its feathered edges cannot
// mask the surrounding cloth or the verse card. Both use the same 104-unit drawing.
private val lampWall by lazy {
    val bitmap = ImageBitmap(416, 416)
    CanvasDrawScope().draw(
        Density(1f), LayoutDirection.Ltr, GraphicsCanvas(bitmap), Size(416f, 416f),
    ) {
        scale(4f, 4f, Offset.Zero) { reflectedWall() }
        drawRect(LinenTexture)
        val edge = arrayOf(
            0f to Color.Transparent, .19f to Color.White, .81f to Color.White, 1f to Color.Transparent,
        )
        drawRect(Brush.horizontalGradient(*edge), blendMode = BlendMode.DstIn)
        // Follow the perspective of the boards as the gold fades into the cloth.
        drawRect(
            Brush.linearGradient(
                0f to Color.Transparent, .19f to Color.White, .66f to Color.White, .86f to Color.Transparent,
                start = Offset.Zero, end = Offset(24f, 416f),
            ),
            blendMode = BlendMode.DstIn,
        )
        drawRect(
            Brush.radialGradient(.65f to Color.White, 1f to Color.Transparent, radius = 260f),
            blendMode = BlendMode.DstIn,
        )
    }
    bitmap
}

private fun DrawScope.reflectedWall() {
    val wall = Size(104f, 104f)
    val light = Color(0xFFFFE581)
    val shadow = Color(0xFF4A200A)
    drawRect(
        Brush.linearGradient(
            0f to Color(0xFFFFD348), .26f to Color(0xFFF4BA31),
            .60f to Color(0xFFAD741A), 1f to Color(0xFF582409),
            start = Offset(18f, 3f), end = Offset(96f, 69f),
        ),
        size = wall,
    )

    // The seams converge towards the bright end of the room on the left.
    for (row in 0..12) {
        val y = 4f + row * 4.4f
        val far = Offset(0f, y)
        val near = Offset(104f, y * 1.53f + 1.2f)
        drawLine(shadow, far, near, .8f, alpha = .35f)
        translate(top = .65f) { drawLine(light, far, near, .54f, alpha = .53f) }
    }
    val uprights = floatArrayOf(2f, 12f, 23f, 36f, 51f, 69f, 90f)
    for ((index, x) in uprights.withIndex()) {
        val width = 5.6f + index * .8f
        drawRect(
            Brush.horizontalGradient(
                0f to Color(0x863C1704), .15f to Color(0xFFF6C452),
                .26f to Color(0xFFFFE184), .68f to Color(0xFFC4831D),
                .80f to Color(0xFF864207), 1f to Color(0x353D1E08),
                startX = x, endX = x + width,
            ),
            topLeft = Offset(x, 0f), size = Size(width, wall.height), alpha = .86f,
        )
    }
    drawRect(
        Brush.radialGradient(
            listOf(Color(0xF4FFF686), Color(0xA1FFE033), Color.Transparent),
            center = Offset(19f, 22f), radius = 49f,
        ),
        size = wall,
    )
    drawRect(
        Brush.verticalGradient(
            0f to Color.Transparent, .57f to Color(0x37442007),
            .88f to Color(0x7EFFE065), 1f to Color(0xC7A05E12),
            startY = 20f, endY = 71f,
        ),
        topLeft = Offset(0f, 20f), size = Size(104f, wall.height - 20f),
    )

    // Broken highlights on the gilding, strongest where the boards meet the sill.
    for (x in floatArrayOf(22f, 38f, 68f)) {
        val spot = Offset(x, 61f - .08f * x)
        scale(1.12f, .57f, spot) {
            drawCircle(
                Brush.radialGradient(listOf(Color(0xD1FFFF96), Color.Transparent), spot, 14f),
                14f, spot,
            )
        }
    }

    val grain = Random(37)
    repeat(2) { layer ->
        val flecks = Path().apply {
            repeat(650) {
                val x = grain.nextFloat() * 104f
                val y = grain.nextFloat() * 86f
                moveTo(x, y)
                relativeLineTo(grain.nextFloat() * 1.45f, grain.nextFloat() * .8f)
            }
        }
        drawPath(flecks, if (layer == 0) Color(0x39FFF5C0) else Color(0x310E0904), style = Stroke(.52f))
    }
    drawRect(
        Brush.radialGradient(
            listOf(Color.Transparent, Color(0x2A552305), Color(0x87431809)),
            center = Offset(49f, 48f), radius = 71f,
        ),
        size = wall,
    )
}

private val armMetal = Brush.verticalGradient(
    listOf(giltEdge, glint, Color(0xFFCB862E), glint, giltEdge, glint),
    startY = 22f, endY = 68f,
)
private val branches = Path().apply {
    for (i in 1..3) {
        val x = LampPitch * i
        val y = 31f + 12f * i
        moveTo(0f, y)
        cubicTo(x * .68f, y, x, y - .43f * (y - 23f), x, 23f)
    }
}
private val almond = contour(
    "M0 3.5 C-2 2.5 -2.4 -.9 -2.8 -3 Q0 -.7 0 1 Q0 -.7 2.8 -3 C2.4 -.9 2 2.5 0 3.5Z",
)
private val petal = contour("M0 2.2 Q-2.6 0 0 -4 Q2.7 -.1 0 2.2Z")
private val blossomGold = chasedGold(2.5f)

private fun DrawScope.blossom(x: Float, y: Float, angle: Float, length: Float) {
    translate(x, y) {
        rotate(angle, Offset.Zero) {
            scale(length, length, Offset.Zero) {
                drawPath(almond, umber, style = Stroke(.94f))
                drawPath(almond, giltEdge)
                drawPath(petal, umber, style = Stroke(.72f))
                drawPath(petal, blossomGold)
                drawLine(glint, Offset(-.8f, -.6f), Offset(0f, -2.9f), .62f, StrokeCap.Round)
            }
        }
    }
}

private fun DrawScope.lampBranches() {
    drawPath(branches, umber, style = Stroke(3.1f))
    drawPath(branches, armMetal, style = Stroke(2.25f))
    translate(-.42f, -.42f) {
        drawPath(branches, glint, alpha = .9f, style = Stroke(.7f))
    }
    // Three almond cups on each branch, aligned with the local curve.
    blossom(5.4f, 41.8f, 63f, .67f)
    blossom(10.5f, 36.5f, 28f, .69f)
    blossom(13f, 29f, 9f, .75f)
    blossom(9.8f, 53.5f, 71f, .86f)
    blossom(20.6f, 45.1f, 35f, .87f)
    blossom(26.2f, 30.5f, 8f, .9f)
    blossom(14.2f, 65.1f, 74f, 1f)
    blossom(30.9f, 53.5f, 38f, 1f)
    blossom(39.2f, 32.6f, 9f, 1f)
}

private val shaftGold = chasedGold(1.95f)
private val dome = contour(
    "M-5 82 Q-13 85 -16 93 Q-14 100 0 100 Q14 100 16 93 Q13 85 5 82 Q0 84 -5 82Z",
)
private val footGold = chasedGold(16f)
private val rim = contour("M-16 93 C-15 99 15 99 16 93 M-6 83 Q0 86 6 83")

private val fluting = Path().apply {
    for (i in -7..7) {
        val f = i / 7f
        moveTo(f * 5f, 85f - f * f)
        quadraticTo(f * 12.4f, 89.6f - f * f, f * 14.5f, 96.7f - 2.8f * f * f)
    }
}

private fun DrawScope.lampBase() {
    drawOval(Color(0x5C391405), Offset(-18f, 93f), Size(36f, 9f))
    drawPath(dome, umber, style = Stroke(1.6f))
    drawPath(dome, footGold)
    drawPath(fluting, umber, alpha = .54f, style = Stroke(.72f))
    translate(.65f, 0f) { drawPath(fluting, glint, alpha = .72f, style = Stroke(.58f)) }
    drawPath(rim, umber, style = Stroke(1.2f))
    translate(top = .7f) { drawPath(rim, glint, style = Stroke(.65f)) }
    drawOval(umber, Offset(-6.2f, 79.6f), Size(12.4f, 4.4f))
    drawOval(giltEdge, Offset(-5.7f, 79.7f), Size(11.4f, 3.5f))
    drawOval(glint, Offset(-4.8f, 79.6f), Size(9.6f, 2f))
}

private val oilBowl = contour("M-5.1 0 Q-4.3 5.7 0 6.4 Q4.3 5.7 5.1 0 Q0 2.7 -5.1 0Z")
private val bowlGold = chasedGold(5.1f)
private val flameGlow = Brush.radialGradient(
    listOf(Color(0xFFFFCB40), Color(0x78FFAE2B), Color.Transparent),
    center = Offset.Zero, radius = 10.25f,
)
private val flameGold = Brush.verticalGradient(
    0f to Color(0xFFFF9820), .42f to Color(0xFFFFDD56),
    .76f to Color(0xFFFFF294), 1f to Color(0xFFFF9A22),
    startY = -13f, endY = 0f,
)

private val wallGlow = Brush.radialGradient(
    listOf(Color(0xFFFFEB96), Color(0x65FFC65C), Color.Transparent), center = Offset.Zero, radius = 21f,
)

private fun lampBurn(phase: Float, p: Float): Float =
    .48f * sin(7f * phase - p) + .32f * sin(13f * phase + 1.6f * p) + .20f * sin(23f * phase + .7f * p)

internal fun DrawScope.drawFlames(phase: Float, flame: Path, sideView: Boolean = false) {
    // A shared draft and different harmonics at each wick meet smoothly at 2π.
    val draft = .78f * sin(phase * 2f)
    for (lamp in -3..3) {
        val p = lamp * 2.4f
        val tip = draft + 1.55f * sin(5f * phase + p) + .9f * sin(11f * phase - 1.8f * p)
        val bend = .36f * tip + .7f * sin(8f * phase + 1.4f * p)
        val burn = lampBurn(phase, p)
        val h = 10.8f + 3f * burn
        val w = 2.85f - .36f * burn + .22f * sin(9f * phase + p)
        val wick = if (sideView) chapterWicks[lamp + 3] else Offset(lamp * LampPitch, RimY)
        translate(wick.x, wick.y) {
            translate(.35f * bend, -4.6f - .65f * burn) {
                scale(1f + .1f * burn, pivot = Offset.Zero) {
                    drawCircle(flameGlow, 10.25f, Offset.Zero, alpha = .78f + .2f * burn)
                }
            }
            drawOval(
                glint, Offset(-2.7f + .36f * bend, -.55f), Size(5.4f, 1.2f),
                alpha = .5f + .3f * burn,
            )

            // Both contours stay anchored at the wick while the tip trails the rising oil flame.
            flame.reset()
            flame.moveTo(0f, -.18f)
            flame.cubicTo(-1.3f * w, -.1f * h, bend - w, -.46f * h, bend - .58f * w, -.62f * h)
            flame.cubicTo(bend - .22f * w, -.76f * h, tip - .2f * w, -.86f * h, tip, -h)
            flame.cubicTo(tip + .16f * w, -.84f * h, bend + .22f * w, -.76f * h, bend + .58f * w, -.62f * h)
            flame.cubicTo(bend + w, -.46f * h, 1.3f * w, -.1f * h, 0f, -.18f)
            flame.close()
            drawPath(flame, flameGold)

            flame.reset()
            flame.moveTo(0f, -.18f)
            flame.cubicTo(-.75f * w, -.12f * h, -.4f * w, -.34f * h, bend, -.62f * h)
            flame.cubicTo(.4f * w, -.34f * h, .75f * w, -.12f * h, 0f, -.18f)
            flame.close()
            drawPath(flame, Color(0xFFFFFFEE))
        }
    }
}

private fun DrawScope.oilLamp() {
    drawPath(oilBowl, umber, style = Stroke(1f))
    drawPath(oilBowl, bowlGold)
    drawOval(glint, Offset(-5.35f, -1.65f), Size(10.7f, 3.3f))
    drawOval(Color(0xFF944213), Offset(-4.3f, -.96f), Size(8.6f, 1.96f))
    drawLine(glint, Offset(-2.1f, 5.9f), Offset(2.1f, 5.9f), .92f, StrokeCap.Round)
}

// Exported verse cards use a single, repeatable frame.
internal fun DrawScope.drawSevenLamps() {
    lampBackdrop()
    lampstandBody()
    drawFlames(0f, Path())
}

private fun DrawScope.lampBackdrop() {
    val glow = Offset(0f, 28f)
    drawCircle(
        Brush.radialGradient(listOf(Color(0x48FFC457), Color.Transparent), glow, 53f),
        radius = 53f, center = glow,
    )
    drawImage(lampWall, dstOffset = IntOffset(-52, 0), dstSize = IntSize(104, 104))
}

private fun DrawScope.lampstandBody() {
    lampBase()
    drawLine(umber, Offset(0f, 22f), Offset(0f, 81f), 4.2f)
    drawLine(shaftGold, Offset(0f, 22f), Offset(0f, 81f), 3.4f)
    lampBranches()
    scale(-1f, 1f, Offset.Zero) { lampBranches() }
    blossom(0f, 31f, 0f, 1.15f)
    for (joint in 0..2) {
        val y = 43f + joint * 12f
        drawCircle(umber, 3.1f, Offset(0f, y))
        drawCircle(blossomGold, 2.7f, Offset(0f, y))
        drawCircle(glint, .9f, Offset(-.8f, y - .8f))
        blossom(0f, y + 5.8f, 0f, 1.05f)
    }
    for (lamp in -3..3) {
        translate(lamp * LampPitch, RimY) { oilLamp() }
    }
}

// Seen from the entrance, the right-hand cups recede into the room.
// Use the same projected positions for the branches, cups and upright flames.
private val chapterWicks = (-3..3).map { lamp ->
    val depth = lamp / (1f + lamp * .04f)
    Offset(10.5f * depth, 25f - 3.7f * depth)
}

private val chapterArms = Path().apply {
    for (i in 1..3) {
        val y = 34f + i * 11f
        for (direction in listOf(-1, 1)) {
            val rim = chapterWicks[3 + direction * i]
            moveTo(0f, y)
            cubicTo(rim.x * .7f, y + (rim.y - 25f) * .7f, rim.x, rim.y + 19f, rim.x, rim.y + 5f)
        }
    }
}

internal fun DrawScope.chapterLampstand() {
    lampBase()
    drawLine(shaftGold, chapterWicks[3], Offset(0f, 81f), 5f)
    drawPath(chapterArms, armMetal, style = Stroke(3.6f))
    for (i in 1..3) drawCircle(blossomGold, 3.9f, Offset(0f, 34f + i * 11f))
    for (i in 3 downTo -3) {
        val wick = chapterWicks[i + 3]
        translate(wick.x, wick.y) {
            scale(1f / (1f + i * .04f), pivot = Offset.Zero) { oilLamp() }
        }
    }
}
