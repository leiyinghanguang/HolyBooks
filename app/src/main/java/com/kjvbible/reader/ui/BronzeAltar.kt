package com.kjvbible.reader.ui

import android.graphics.Matrix
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.platform.testTag
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

// Exodus 27:1–8. The full illustration and the small launch ornament share the same perspective.
@Composable
internal fun BronzeAltar(modifier: Modifier = Modifier, compact: Boolean = false) {
    val night = MaterialTheme.colorScheme.background.luminance() < .5f
    val clock = rememberInfiniteTransition(label = "Altar")
    val phase by clock.animateFloat(
        initialValue = 0f, targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(6_400, easing = LinearEasing)),
        label = "Burning coals",
    )
    val flame = remember { Path() }
    Box(modifier.aspectRatio(4f / 3f).testTag("bronzeAltar")) {
        if (!compact) {
            // Fade only the courtyard into the page, leaving the surrounding linen untouched.
            Canvas(Modifier.matchParentSize().graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }) {
                inAltarSpace { courtyard(night) }
            }
        }
        Canvas(Modifier.matchParentSize()) {
            inAltarSpace { altarBody(compact) }
        }
        // Only this layer reads the clock. It disappears with the opening screen or the motto.
        Canvas(Modifier.matchParentSize().graphicsLayer()) {
            inAltarSpace { altarFire(phase, flame, compact) }
        }
        // The near horns rise in front of the flames.
        Canvas(Modifier.matchParentSize()) {
            inAltarSpace {
                horn(84f, 106f, -1f, 1.07f)
                horn(304f, 112f, 1f, .91f)
            }
        }
    }
}

private inline fun DrawScope.inAltarSpace(block: DrawScope.() -> Unit) {
    scale(size.width / 360f, size.height / 270f, Offset.Zero) { block() }
}

private fun outline(data: String) = PathParser().parsePathString(data).toPath()

private val ember = Color(0xFFFF8D30)
private val glint = Color(0xFFFFE7A3)
private val bronze = Color(0xFFC88A42)
private val shadow = Color(0xFF361D11)
private val clear = Color.Transparent

private fun DrawScope.courtyard(night: Boolean) {
    // The linen enclosure recedes towards the entrance behind the altar.
    val field = Size(360f, 270f)
    drawRect(Brush.verticalGradient(
        0f to Color(0xFF24181C), .41f to Color(0xFF77483A), .72f to Color(0xFF4D2618),
        1f to Color(0xFF2B1412), endY = 270f,
    ), size = field)
    val linen = Brush.horizontalGradient(
        0f to Color(0xFF4F2C2B), .15f to Color(0xFF926248), .4f to Color(0xFFAB7952),
        .65f to Color(0xFF784531), .84f to Color(0xFF9F6943), 1f to Color(0xFF4F2F20),
        startX = 0f, endX = 36f,
    )
    for (side in listOf(1f, -1f)) scale(side, 1f, Offset(180f, 0f)) {
        for (i in 0..4) {
            val left = i * 36f
            val top = 44f + i * 6f
            val foot = 179f - i * 13f
            translate(left, top) {
                val drape = Path().apply {
                    moveTo(0f, 0f)
                    quadraticTo(20f, 10f, 36f, 6f)
                    lineTo(36f, foot - top - 13f)
                    lineTo(0f, foot - top)
                    close()
                }
                drawPath(drape, linen)
                drawPath(drape, Color(0x77F1BA80), style = Stroke(.8f))
                drawRect(Color(0xFF4D261C), Offset(-2f, -4f), Size(4.6f, foot - top + 8f))
                drawLine(Color(0xFFDCAC71), Offset(1f, -4f), Offset(1f, foot - top + 3f), .9f)
                drawCircle(Color(0xFFE1B475), 2.6f, Offset(0f, -4f))
            }
        }
    }
    drawRect(Brush.radialGradient(
        listOf(Color(0x86F8A043), clear), Offset(179f, 144f), 162f,
    ), size = field)
    drawRect(LinenTexture, size = field)
    scale(1f, .63f, Offset(180f, 145f)) {
        drawRect(Brush.radialGradient(
            0f to Color.White, .52f to Color.White, 1f to clear,
            center = Offset(180f, 145f), radius = 181f,
        ), Offset(0f, -90f), Size(360f, 455f), alpha = if (night) .74f else .42f,
            blendMode = BlendMode.DstIn)
    }
}

// The front corner is closest to the viewer. The two walls share the same waist and foot.
private val flameArea = outline("M44 0 H304 V112 L84 106 L44 95 Z")
private val polished = Brush.horizontalGradient(
    0f to Color(0xFF875025), .08f to glint, .24f to Color(0xFFAE7333), .51f to Color(0xFFB28542),
    .78f to Color(0xFF96612D), .94f to Color(0xFFD5AD67), 1f to Color(0xFF855027),
    startX = 0f, endX = 220f,
)
private val band = Brush.verticalGradient(
    0f to glint, .15f to Color(0xFFDAA050), .5f to Color(0xFF90612F),
    .82f to Color(0xFF633617), 1f to Color(0xFFC1823C), startY = 0f, endY = 1f,
)

private fun DrawScope.altarBody(compact: Boolean) {
    val ground = Offset(183f, 229f)
    scale(1f, .19f, ground) {
        drawCircle(Brush.radialGradient(
            0f to Color(0xEE200C08), .60f to Color(0x91291108), 1f to clear,
            center = ground, radius = 171f,
        ), 171f, ground)
    }
    drawPath(outline("M44 95 L255 96 304 112 84 106 Z"), Color(0xFF632803))
    drawLine(bronze, Offset(44f, 95f), Offset(255f, 96f), 4f)
    if (!compact) {
        // A line of char and coals just behind the rim.
        val seed = Random(40)
        repeat(52) {
            val x = 68f + seed.nextFloat() * 205f
            val y = 99f + (x - 68f) * .03f + seed.nextFloat() * 3f
            drawLine(shadow, Offset(x, y), Offset(x + 7f, y - seed.nextFloat() * 5f),
                seed.nextFloat() * 5f + 1f, StrokeCap.Round)
        }
    }
    horn(44f, 95f, -1f, .72f)
    horn(255f, 96f, 1f, .79f)
    wall(72f, floatArrayOf(44f, 95f, 84f, 106f, 84f, 243f, 44f, 213f), compact, side = true)
    wall(220f, floatArrayOf(84f, 106f, 304f, 112f, 304f, 224f, 84f, 243f), compact, side = false)
    if (!compact) utensils()
}

// Project rails, lattice and metalwork together, so the diamonds narrow towards the far post.
private fun DrawScope.wall(width: Float, corners: FloatArray, compact: Boolean, side: Boolean) {
    val plane = floatArrayOf(0f, 0f, width, 0f, width, 136f, 0f, 136f)
    val projection = Matrix().apply { setPolyToPoly(plane, 0, corners, 0, 4) }
    val canvas = drawContext.canvas.nativeCanvas
    val save = canvas.save()
    canvas.concat(projection)
    try {
        val sheet = Size(width, 136f)
        drawRect(polished, size = sheet)
        drawRect(Brush.verticalGradient(
            0f to Color(0x8860260A), .2f to Color(0x4D5B2609), .26f to clear,
            .75f to Color(0x3CD9B264), 1f to Color(0x702A1206), endY = 65f,
        ), size = Size(width, 65f))
        lattice(width, compact)
        fun rail(y: Float, thickness: Float) {
            translate(0f, y) {
                scale(1f, thickness, Offset.Zero) {
                    drawRect(band, size = Size(width, 1f), alpha = .79f)
                }
            }
            drawLine(shadow, Offset(0f, y + thickness), Offset(width, y + thickness), 1f)
        }
        rail(0f, 9f)
        rail(12f, 4.5f)
        rail(18f, 2f)
        rail(60f, 5f)
        rail(122f, 3.5f)
        rail(126f, 9f)
        val trim = Brush.horizontalGradient(
            listOf(shadow, bronze, glint, Color(0xFFAD692A), shadow), 0f, 7f,
        )
        for (x in listOf(0f, width - 7f)) translate(x, 0f) {
            drawRect(trim, size = Size(7f, 136f))
            for (y in listOf(12f, 58f, 127f)) {
                drawCircle(shadow, 1.8f, Offset(3.6f, y))
                drawCircle(glint, 1.25f, Offset(3.6f, y - .6f))
            }
        }
        if (!compact) {
            // Flecks of oxidation and fine tooling on the hammered bronze.
            val seed = Random(27)
            repeat(width.toInt()) {
                val x = seed.nextFloat() * (width - 5)
                val y = 4f + seed.nextFloat() * 55f
                val tint = if (seed.nextBoolean()) Color(0x36533D23) else Color(0x35FFF2AF)
                drawLine(tint, Offset(x, y), Offset(x + seed.nextFloat() * 4f, y - .7f),
                    seed.nextFloat() * 1.7f + .22f, StrokeCap.Round)
            }
            drawRect(LinenTexture, alpha = .98f, size = sheet)
        }
        if (side) {
            drawRect(Color(0x663A1607), size = sheet)
        } else {
            for (x in listOf(12f, width - 12f)) translate(x, 59f) {
                drawOval(Color(0xAE261109), Offset(-7f, -3f), Size(17f, 19f))
                drawOval(shadow, Offset(-8f, -9f), Size(16f, 19f), style = Stroke(4.8f))
                val ring = Brush.linearGradient(
                    listOf(bronze, glint, Color(0xFF905122), glint, bronze), Offset(-7f, -7f), Offset(7f, 10f),
                )
                drawOval(ring, Offset(-8f, -9f), Size(16f, 19f), style = Stroke(3.3f))
            }
        }
    } finally {
        canvas.restoreToCount(save)
    }
}

private fun DrawScope.lattice(width: Float, compact: Boolean) {
    // A diamond screen fills the lower half, with a dark recess visible between the strands.
    val pitch = if (compact) 28f else 16f
    clipRect(0f, 64f, width, 124f) {
        drawRect(Brush.verticalGradient(
            listOf(Color(0xFF200F09), Color(0xFF5C2C17), Color(0xFF36170D)), 63f, 124f,
        ), size = Size(width, 124f))
        val mesh = Path()
        var x = -64f
        while (x < width + 64f) {
            mesh.moveTo(x, 64f)
            mesh.lineTo(x + 64f, 128f)
            mesh.moveTo(x, 64f)
            mesh.lineTo(x - 64f, 128f)
            x += pitch
        }
        val weight = if (compact) 5f else 2.7f
        translate(0f, 1.7f) { drawPath(mesh, Color(0xAA170E08), style = Stroke(weight + 1f)) }
        drawPath(mesh, polished, alpha = if (compact) 1f else .76f, style = Stroke(weight))
        translate(0f, -.8f) { drawPath(mesh, Color(0x88FFE6A6), style = Stroke(.75f)) }
        if (!compact) {
            for (row in 1..7) {
                var u = if (row % 2 == 0) 0f else pitch / 2
                while (u < width) {
                    val point = Offset(u, 64f + row * pitch / 2)
                    drawCircle(Color(0xFF905524), 1.8f, point)
                    drawCircle(Color(0xFFDAB376), .92f, point - Offset(.3f, .5f))
                    u += pitch
                }
            }
        }
    }
}

private fun DrawScope.horn(x: Float, y: Float, direction: Float, height: Float) {
    translate(x, y) {
        scale(direction, height, Offset.Zero) {
            // The raised corner curves into the rim, with a bright inner face.
            val corner = outline("M-12 -1 Q2 -8 7 -22 Q8 -7 0 8 Z")
            drawPath(corner, Brush.horizontalGradient(
                listOf(Color(0xFFFFD079), Color(0xFFAD6925), shadow, bronze), -12f, 8f,
            ))
            drawPath(outline("M-12 -1 Q2 -8 7 -22 Q4 -9 0 0 Z"), Brush.verticalGradient(
                listOf(bronze, glint, Color(0xFFCB8636)), -22f, 0f,
            ))
            drawPath(outline("M0 7 Q7 -3 7 -22 Q2 -8 -12 -1"),
                Color(0xFFFFDC88), style = Stroke(.95f))
        }
    }
}

private fun DrawScope.utensils() {
    val metal = Brush.horizontalGradient(listOf(shadow, bronze, glint, bronze, shadow), -2.4f, 2.4f)
    // A fork and a scoop rest against the rail. They belong to the large scene only.
    for (fork in listOf(true, false)) {
        translate(if (fork) 109f else 139f, 132f) {
            rotate(if (fork) -7f else -13f, Offset.Zero) {
                drawLine(Color(0x883C1908), Offset(3f, 2f), Offset(3f, 93f), 4f)
                drawLine(metal, Offset.Zero, Offset(0f, 94f), 4.8f, cap = StrokeCap.Round)
                drawOval(metal, Offset(-2.8f, -5f), Size(5.6f, 11f))
                if (fork) {
                    val tines = outline("M-7 117 V99 Q-7 93 0 93 Q7 93 7 99 V117 M0 93 V117")
                    drawPath(tines, shadow, style = Stroke(3.4f))
                    drawPath(tines, Color(0xFFEBC680), style = Stroke(1.8f))
                } else {
                    val scoop = outline("M-2 89 Q-14 99 -6 111 Q0 116 9 109 Q6 94 2 89 Z")
                    drawPath(scoop, Brush.horizontalGradient(
                        listOf(glint, Color(0xFF985F2A), shadow, bronze), -10f, 9f,
                    ))
                    drawPath(scoop, glint, style = Stroke(1.2f))
                }
            }
        }
    }
    translate(258f, 223f) {
        val bowl = outline("M-31 0 Q-30 15 -16 20 H16 Q30 15 31 0 Z")
        drawOval(Color(0x660F0802), Offset(-39f, 14f), Size(78f, 10f))
        drawPath(bowl, Brush.horizontalGradient(
            listOf(shadow, glint, bronze, Color(0xFF68401A), Color(0xFFB97831), shadow), -32f, 32f,
        ))
        drawPath(bowl, bronze, style = Stroke(1.4f))
        drawOval(shadow, Offset(-31f, -6f), Size(62f, 12f))
        drawOval(glint, Offset(-31f, -6f), Size(62f, 12f), style = Stroke(1.6f))
        drawLine(bronze, Offset(-17f, 20f), Offset(17f, 20f), 3f, StrokeCap.Round)
        drawLine(glint, Offset(-16f, 19f), Offset(16f, 19f), .9f)
    }
}

// Gradients use local flame height. The foot of each tongue dissolves into the fuel.
private val outerFire = Brush.verticalGradient(
    0f to Color(0x60FF9118), .36f to Color(0xDBFF6415), .7f to Color(0xFDFFAF14),
    .92f to Color(0xA4FF5910), 1f to Color(0x00FF4908), startY = -1f, endY = 0f,
)
private val innerFire = Brush.verticalGradient(
    0f to Color(0x74FF9421), .45f to Color(0xEEFFCE4A), .74f to Color(0xFFFFF5A0),
    .92f to Color(0xC9FFDF5D), 1f to Color(0x00FF790B), startY = -1f, endY = 0f,
)
private val halo = Brush.radialGradient(
    0f to Color(0xCEFFF293), .4f to Color(0x8CFF9226), 1f to clear,
    center = Offset(170f, 94f), radius = 122f,
)
private val heart = Brush.radialGradient(
    0f to Color(0xFFFFEE86), .43f to Color(0xFFFFD155), .78f to Color(0xABFF7C16), 1f to clear,
    center = Offset(170f, 101f), radius = 106f,
)

private fun DrawScope.altarFire(t: Float, path: Path, compact: Boolean) {
    val light = .77f + .11f * sin(t * 9) + .07f * sin(t * 21) + .05f * sin(t * 13)
    val center = Offset(170f, 101f)
    scale(1f, .75f, Offset(170f, 94f)) {
        drawCircle(halo, 122f, Offset(170f, 94f), alpha = light)
    }
    clipPath(flameArea) {
        rotate(1.7f, center) {
            scale(1f, .26f, center) { drawCircle(heart, 106f, center, alpha = light) }
        }
        // The faster eddies move independently, while all tips follow the same draft.
        // Integer frequencies keep wind and light continuous across the end of a cycle.
        for (layer in 0..1) {
            for (i in -6..6) {
                if (compact && i % 2 != 0) continue
                val angle = i * 3.7f + layer * 2.2f
                val x = 170f + i * 11.9f + layer * 2f
                val y = 110f + i * .35f + layer * 1.8f + 5f * sin(angle)
                val height = (72f - i * i * 1.12f + 8f * sin(i * 1.43f)) *
                    (.81f + .21f * sin(t * 13 + angle) + .17f * sin(t * (21 + i) - angle))
                val lift = if (layer == 0) height else height * .68f
                val wind = 10f * sin(t * 4 - i * .25f) + 6f * sin(t * 11 + angle)
                val twist = .84f * sin(t * (16 + i) + angle) + .26f * sin(t * 27 - angle)
                val width = (if (layer == 0) 18f else 11f) + 2f * sin(t * 19 + angle)
                val tip = wind / width + twist
                path.reset()
                path.moveTo(0f, 0f)
                path.cubicTo(-1.65f, -.03f, -.72f, -.26f, twist - .48f, -.49f)
                path.cubicTo(twist - .24f, -.66f, tip - .62f, -.76f, tip, -1f)
                path.cubicTo(tip - .38f, -.75f, twist + .57f, -.64f, twist + .38f, -.49f)
                path.cubicTo(twist + .18f, -.31f, 1.8f, -.06f, 0f, 0f)
                translate(x, y) {
                    scale(width, lift, Offset.Zero) {
                        drawPath(path, if (layer == 0) outerFire else innerFire)
                    }
                }
            }
        }
        rotate(1.7f, center) {
            scale(1f, .15f, center) { drawCircle(heart, 106f, center, alpha = .24f) }
        }
    }
    // Two or three full ascents per loop. Each coal dies out before it wraps.
    for (i in 1..(if (compact) 6 else 15)) {
        val age = (t * (2 + i % 2) / (2 * PI).toFloat() + i * .618f) % 1f
        val x = 96f + (i * 47 % 148) + age * 12f * sin(t * 2 + i)
        val y = 100f - age * (52f + i % 5 * 10f)
        drawLine(
            if (i % 3 == 0) glint else ember, Offset(x, y), Offset(x + .8f, y - 1.8f),
            strokeWidth = if (compact) 5f else 1.9f, cap = StrokeCap.Round, alpha = sin(age * PI.toFloat()),
        )
    }
}
