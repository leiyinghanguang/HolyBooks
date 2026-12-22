package com.kjvbible.reader.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import kotlinx.coroutines.delay

internal const val FOIL_MS = 144

@Composable
internal fun Modifier.revealMotto(): Modifier {
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(Unit) { reveal.animateTo(1f, tween(680)) }
    return graphicsLayer { alpha = reveal.value }
}

@Composable
internal fun Modifier.liftBinding(opening: Boolean): Modifier {
    val lift by animateFloatAsState(if (opening) 1f else 0f, tween(FOIL_MS), label = "Binding")
    return graphicsLayer { translationY = -3.dp.toPx() * lift }.drawWithCache {
        val rim = Offset(7.dp.toPx(), 4.dp.toPx())
        val face = Size(30.dp.toPx(), 40.dp.toPx())
        val line = Stroke(1.35.dp.toPx())
        val haze = Stroke(4.dp.toPx())
        onDrawWithContent {
            drawContent()
            if (lift > 0f) {
                drawRect(Color(0xFFFFBA37), rim, face, alpha = .28f * lift, style = haze)
                drawRect(Color(0xFFFFF9CB), rim, face, alpha = lift, style = line)
            }
        }
    }
}

@Composable
internal fun Modifier.traceChapterEdge(opening: Boolean): Modifier {
    if (!opening) return this
    val stroke = remember { Animatable(0f) }
    LaunchedEffect(Unit) { stroke.animateTo(1f, tween(FOIL_MS, easing = LinearEasing)) }
    return drawWithCache {
        val r = 2.dp.toPx()
        val outline = Path().apply { addRoundRect(RoundRect(0f, 0f, size.width, size.height, r, r)) }
        val edge = PathMeasure().apply { setPath(outline, true) }
        val line = Path()
        val nib = Stroke(1.45.dp.toPx(), cap = StrokeCap.Round)
        val glow = Stroke(3.6.dp.toPx())
        onDrawWithContent {
            drawContent()
            line.reset()
            edge.getSegment(0f, edge.length * stroke.value, line, true)
            drawPath(line, Color(0x4DFFBA35), style = glow)
            drawPath(line, Color(0xFFFFDA82), style = nib)
        }
    }
}

// A lazy item can include an illustration before its text. Measure only the row at
// its foot. Both endpoints move with the list, including during automatic scrolling.
@Composable
internal fun VerseLight(list: LazyListState, verse: Int, heights: Map<Int, Int>, modifier: Modifier) {
    var previous by remember { mutableIntStateOf(verse) }
    val travel = remember(verse) { Animatable(if (previous == verse) 1f else 0f) }
    LaunchedEffect(verse) {
        if (previous != verse) {
            travel.animateTo(1f, tween(225))
            previous = verse
        }
    }
    Canvas(modifier.clipToBounds().graphicsLayer().testTag("verseLight")) {
        val layout = list.layoutInfo
        val current = layout.visibleItemsInfo.firstOrNull { it.key == verse } ?: return@Canvas
        val h = heights[verse]?.toFloat() ?: return@Canvas
        val bottom = (current.offset + current.size + layout.beforeContentPadding).toFloat()
        val from = layout.visibleItemsInfo.firstOrNull { it.key == previous }
        val start = if (from == null) bottom else (from.offset + from.size + layout.beforeContentPadding).toFloat()
        val progress = if (from == null) 1f else travel.value
        val end = lerp(start, bottom, progress)
        val height = lerp(heights[previous]?.toFloat() ?: h, h, progress)
        val inset = minOf(8.dp.toPx(), height * .24f)
        val a = Offset(13.dp.toPx(), end - height + inset)
        val b = Offset(a.x, end - inset)
        val aura = 8.dp.toPx()
        drawLine(
            Brush.horizontalGradient(
                listOf(Color.Transparent, Color(0x80FFC24C), Color.Transparent), a.x - aura, a.x + aura,
            ), a, b, aura * 2f, StrokeCap.Round,
        )
        drawLine(Brush.verticalGradient(
            listOf(Color(0xFFC58B34), Color(0xFFFFE599), Color(0xFFBE8028)), a.y, b.y,
        ), a, b, 3.dp.toPx(), StrokeCap.Round)
    }
}

@Composable
internal fun BookmarkRibbon(modifier: Modifier, onFinished: () -> Unit) {
    val drop = remember { Animatable(0f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        drop.animateTo(1f, tween(460))
        delay(540)
        fade.animateTo(0f, tween(280))
        onFinished()
    }
    Canvas(modifier.size(15.dp, 38.dp).clipToBounds().graphicsLayer {
        translationY = (drop.value - 1f) * size.height
        alpha = fade.value
    }.testTag("bookmarkRibbon")) {
        val w = size.width
        val h = size.height
        val ribbon = Path().apply {
            moveTo(0f, 0f); lineTo(w, 0f); lineTo(w, h)
            lineTo(w / 2f, h * .81f); lineTo(0f, h); close()
        }
        drawPath(ribbon, Brush.horizontalGradient(listOf(
            Color(0xFF99601E), Color(0xFFFFDB79), Color(0xFFE2A841), Color(0xFFFFE7A6), Color(0xFF96541B),
        )))
        drawPath(ribbon, Color(0xFFFFE6A5), style = Stroke(1.dp.toPx()))
    }
}
