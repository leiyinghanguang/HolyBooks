package com.kjvbible.reader.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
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
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.data.Edition

private val Foil = Color(0xFFFFD791)

/** The binding colours match the same editions on the web shelf. */
@Composable
internal fun EditionBinding(edition: Edition, modifier: Modifier) {
    val cloth = when (edition.code) {
        "asv" -> Color(0xFF304569)
        "web" -> Color(0xFF386152)
        "ylt" -> Color(0xFF5E3B58)
        "cuv" -> Color(0xFF974729)
        "quran_literal_zh" -> Color(0xFF71405C)
        "quran_deepseek_zh" -> Color(0xFF28506E)
        "quran_literal_en" -> Color(0xFF284E70)
        "quran_ds_en" -> Color(0xFF28503B)
        else -> if (edition.isQuran) Color(0xFF0C5354) else Color(0xFF752337)
    }
    // The foil letters form part of the illustration. Never abbreviate a long downloaded ID.
    val monogram = edition.shortName.takeIf { !edition.isQuran && it.length in 1..4 }
    val lettering = remember(monogram) {
        monogram?.let {
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                typeface = Typeface.create(Typeface.SERIF, Typeface.BOLD)
                color = Color(0xFFFFE4A4).toArgb()
                textAlign = Paint.Align.CENTER
                textSize = 11f
                textSize *= minOf(1f, 23.5f / measureText(it))
            }
        }
    }
    Canvas(modifier.size(40.dp, 52.dp)) {
        scale(size.width / 40f, size.height / 52f, Offset.Zero) {
            drawClothBinding(cloth)
            if (edition.isQuran) {
                drawCoverRosette()
            } else if (monogram != null && lettering != null) {
                drawTablets(cloth)
                drawContext.canvas.nativeCanvas.drawText(monogram, 22f, 34.5f, lettering)
                rotate(45f, Offset(22f, 38.5f)) {
                    drawRect(Foil, Offset(21f, 37.5f), Size(2f, 2f))
                }
            } else {
                translate(top = 8f) { drawTablets(cloth) }
            }
        }
    }
}

private fun DrawScope.drawClothBinding(cloth: Color) {
    val corner = CornerRadius(2.5f)
    drawRoundRect(Color(0xFF3F2412), Offset(0f, 1f), Size(40f, 51f), corner)
    drawRoundRect(Color(0xFFF9D99F), Offset(2f, 46f), Size(37f, 4.5f), CornerRadius(1.4f))
    drawRoundRect(cloth, Offset.Zero, Size(40f, 48f), corner)
    val light = Brush.linearGradient(
        listOf(Color(0x25FFFFFF), Color.Transparent, Color(0x50110700)),
        Offset.Zero, Offset(32f, 48f),
    )
    drawRoundRect(light, Offset.Zero, Size(40f, 48f), corner)
    val spine = Brush.horizontalGradient(
        listOf(Color(0x66160800), Color(0x40FFFFFF), Color(0x70240E00), Color.Transparent),
        endX = 6.6f,
    )
    drawRoundRect(spine, Offset.Zero, Size(40f, 48f), corner)
    for (y in listOf(6f, 9f, 39f, 42f)) drawLine(Foil, Offset(.6f, y), Offset(4.4f, y), .7f)
    drawRect(Color(0xFFEEC471), Offset(7f, 4f), Size(30f, 40f), style = Stroke(.9f))
    drawRect(Foil.copy(alpha = .56f), Offset(9f, 6f), Size(26f, 36f), style = Stroke(.55f))
}

/** Two arched tablets with five engraved lines each, centred above the edition mark. */
private fun DrawScope.drawTablets(ink: Color) {
    val gold = Brush.verticalGradient(listOf(Color(0xFFFFEDBA), Foil, Color(0xFFE2AC59)), 9f, 23f)
    for (x in listOf(14.75f, 22.75f)) {
        val tablet = Path().apply {
            moveTo(x, 23f)
            lineTo(x, 12f)
            cubicTo(x, 7.7f, x + 6.5f, 7.7f, x + 6.5f, 12f)
            lineTo(x + 6.5f, 23f)
            close()
        }
        drawPath(tablet, gold)
        repeat(5) { line ->
            val y = 12.6f + 2.1f * line
            drawLine(ink, Offset(x + 1.4f, y), Offset(x + 5.1f, y), 1f)
        }
    }
}

/** Repeat one quadrant of the web rosette at the centre of the binding. */
private fun DrawScope.drawCoverRosette() {
    val quadrant = Path().apply {
        moveTo(0f, -12f)
        lineTo(3.3f, -8f)
        lineTo(8f, -8f)
        lineTo(8f, -3.3f)
        lineTo(12f, 0f)
        moveTo(0f, -7.7f)
        lineTo(5.4f, -5.4f)
        lineTo(7.7f, 0f)
        moveTo(0f, -12f)
        lineTo(2.4f, -2.4f)
        lineTo(0f, 0f)
        lineTo(-2.4f, -2.4f)
        close()
        moveTo(0f, -3.3f)
        lineTo(8f, -8f)
        lineTo(3.3f, 0f)
        moveTo(8f, -8f)
        lineTo(12f, -11f)
        moveTo(8f, -8f)
        lineTo(11f, -13.5f)
    }
    translate(22f, 24f) {
        repeat(4) { i ->
            rotate(i * 90f, Offset.Zero) {
                drawPath(quadrant, Color(0xFFF0CE85), style = Stroke(.53f))
            }
        }
    }
}
