package com.kjvbible.reader.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.LibrarySetup
import com.kjvbible.reader.ui.theme.ScriptureFont
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

@Composable
internal fun LibraryOpening(stage: LibrarySetup) {
    val colors = MaterialTheme.colorScheme
    val gold = colors.tertiary
    Box(Modifier.fillMaxSize().safeDrawingPadding().testTag("librarySetup"), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 360.dp).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TurningBook()
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                ShelfFinial(Modifier.weight(1f), reverse = false, color = gold)
                Text(
                    stringResource(R.string.picker_library),
                    modifier = Modifier.padding(horizontal = 14.dp),
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold,
                    ),
                    color = colors.primary,
                )
                ShelfFinial(Modifier.weight(1f), reverse = true, color = gold)
            }
            Text(
                text = stringResource(R.string.launch_motto),
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = ScriptureFont, fontSize = 18.sp, lineHeight = 27.sp,
                    lineBreak = LineBreak.Heading,
                ),
                color = gold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            val bar = Modifier.fillMaxWidth(.76f).height(3.dp)
            val track = gold.copy(alpha = .18f)
            val message = when (stage) {
                is LibrarySetup.Unpacking -> {
                    LinearProgressIndicator(
                        progress = { stage.percent / 100f }, modifier = bar,
                        color = gold, trackColor = track, drawStopIndicator = {},
                    )
                    stringResource(R.string.library_unpacking, stage.percent)
                }
                LibrarySetup.Indexing -> {
                    LinearProgressIndicator(modifier = bar, color = gold, trackColor = track)
                    stringResource(R.string.library_indexing)
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                message, style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center, color = colors.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun TurningBook() {
    // Only the canvas reads the frame value. Leaving setup disposes the transition immediately.
    val clock = rememberInfiniteTransition(label = "Book")
    val phase by clock.animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing)),
        label = "Page turn",
    )
    Canvas(Modifier.widthIn(max = 236.dp).fillMaxWidth().aspectRatio(264f / 184f)) {
        val unit = size.width / 264f
        val direction = if (layoutDirection == LayoutDirection.Rtl) -1f else 1f
        translate(left = center.x) {
            scale(unit * direction, unit, pivot = Offset.Zero) {
                scale(1f, .16f, pivot = Offset(0f, 146f)) {
                    drawCircle(
                        Brush.radialGradient(listOf(Color(0x66311A0B), Color.Transparent), Offset(0f, 146f), 123f),
                        radius = 123f, center = Offset(0f, 146f),
                    )
                }
                drawBinding()
                scale(-1f, 1f, pivot = Offset.Zero) { drawBinding() }
                drawPage()
                scale(-1f, 1f, pivot = Offset.Zero) { drawPage() }
                // Ribbon emerges between the stacked pages.
                drawPath(Path().apply {
                    moveTo(-58f, 127f)
                    lineTo(-62f, 167f)
                    lineTo(-54f, 161f)
                    lineTo(-48f, 168f)
                    lineTo(-44f, 127f)
                    close()
                }, Brush.horizontalGradient(listOf(Color(0xFF64152C), Color(0xFFB43E44), Color(0xFF6E1A27)), -62f, -44f))
                drawLine(Color(0xB2E2AB56), Offset(-56.5f, 129f), Offset(-60f, 163f), .65f)
                drawLine(Color(0xB2E2AB56), Offset(-46f, 129f), Offset(-49.5f, 164f), .65f)
                val turn = (phase * 1.24f).coerceAtMost(1f) * PI
                val width = cos(turn).toFloat()
                val lift = sin(turn).toFloat()
                if (lift > .001f && abs(width) > .005f) {
                    scale(width, 1f, pivot = Offset.Zero) {
                        val shade = Brush.horizontalGradient(
                            listOf(Color(0xFF613814).copy(alpha = lift * .32f), Color.Transparent),
                            0f, 108f,
                        )
                        drawPath(pageOutline(0f), shade)
                        drawPage(lift)
                    }
                }
            }
        }
    }
}

private fun DrawScope.drawBinding() {
    val cover = Path().apply {
        moveTo(0f, 70f)
        lineTo(105f, 48f)
        lineTo(117f, 131f)
        quadraticTo(118f, 137f, 112f, 138f)
        cubicTo(76f, 148f, 38f, 134f, 10f, 152f)
        quadraticTo(8f, 158f, 0f, 158f)
        close()
    }
    drawPath(cover, Color(0xFF691F32))
    drawPath(cover, Color(0xFFCB914B), style = Stroke(1.6f))
    // Gilded fore-edge and the narrow lines between the signatures.
    drawPath(Path().apply {
        moveTo(0f, 65f)
        lineTo(97f, 42f)
        lineTo(111f, 131f)
        cubicTo(79f, 145f, 37f, 125f, 0f, 149f)
        close()
    }, Brush.horizontalGradient(
        listOf(Color(0xFF8D4E1D), Color(0xFFFFDB84), Color(0xFFB17731), Color(0xFFFFDD8D)), 0f, 110f,
    ))
    for (dy in 0..6 step 3) {
        drawPath(Path().apply {
            moveTo(0f, 147f - dy)
            cubicTo(36f, 123f - dy, 76f, 143f - dy, 110f - dy, 129f - dy)
        }, Color(0xAA783917), style = Stroke(.8f))
    }
}

// Keep the spine still as the fore-edge lifts, curls and settles onto the opposite stack.
private fun pageOutline(curl: Float) = Path().apply {
    moveTo(0f, 61f)
    cubicTo(25f, 39f - curl, 65f, 54f - curl, 97f, 40f - curl * .84f)
    lineTo(106f, 120f - curl * .84f)
    cubicTo(74f, 134f - curl, 34f, 114f - curl, 0f, 138f)
    close()
}

private fun DrawScope.drawPage(lift: Float = 0f) {
    val curl = 38f * lift
    val paper = pageOutline(curl)
    drawPath(paper, Brush.horizontalGradient(
        0f to Color(0xFFB88041), .05f to Color(0xFFE4BE83), .24f to Color(0xFFFFFADE),
        .72f to Color(0xFFFFEDC4), 1f to Color(0xFFFFF4D4), startX = 0f, endX = 106f,
    ))
    drawPath(paper, Color(0xFFA86F31), style = Stroke(1f))
    for (i in 0..7) {
        val y = 64f + i * 7.5f
        val inset = if (i == 0 || i == 7) 14f else 0f
        val accent = i == 0
        val rule = Path().apply {
            moveTo(13f + inset, y - 6f - curl * (if (accent || i == 7) .67f else .42f))
            cubicTo(
                35f, y - 14f - curl * .85f, 62f, y - 5f - curl,
                83f + i - inset, y - 10f - curl * .9f,
            )
        }
        drawPath(rule, if (accent) Color(0xFF993B32) else Color(0x996B4832), style = Stroke(if (accent) 2f else 1.15f))
    }
}
