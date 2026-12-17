package com.kjvbible.reader.ui

import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.os.Build
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp

/** One lightweight orbiting highlight; only the selected edition runs this animation. */
@Composable
internal fun Modifier.selectedEditionGlow(selected: Boolean, color: Color): Modifier {
    if (!selected) return this
    val transition = rememberInfiniteTransition(label = "selectedEditionGlow")
    val progress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3_600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "selectedEditionGlowProgress",
    )
    return drawBehind {
        val inset = 3.dp.toPx()
        val corner = 14.dp.toPx()
        val rect = RectF(inset, inset, size.width - inset, size.height - inset)
        val path = Path().apply { addRoundRect(rect, corner, corner, Path.Direction.CW) }
        val measure = PathMeasure(path, false)
        val perimeter = measure.length
        if (perimeter <= 0f) return@drawBehind

        drawRoundRect(
            color = color.copy(alpha = 0.25f),
            topLeft = Offset(rect.left, rect.top),
            size = Size(rect.width(), rect.height()),
            cornerRadius = CornerRadius(corner),
            style = Stroke(width = 1.dp.toPx()),
        )
        val position = FloatArray(2)
        val glowRadius = 11.dp.toPx()
        repeat(7) { tail ->
            val tailProgress = (progress - tail * 0.012f + 1f) % 1f
            if (measure.getPosTan(perimeter * tailProgress, position, null)) {
                val center = Offset(position[0], position[1])
                val strength = 1f - tail / 7f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(color.copy(alpha = 0.5f * strength), Color.Transparent),
                        center = center,
                        radius = glowRadius * (0.65f + strength * 0.35f),
                    ),
                    radius = glowRadius,
                    center = center,
                )
            }
        }
        if (measure.getPosTan(perimeter * progress, position, null)) {
            drawCircle(
                color = color.copy(alpha = 0.95f),
                radius = 1.8.dp.toPx(),
                center = Offset(position[0], position[1]),
            )
        }
    }
}

/** Hidden names recede slightly while remaining readable; the containing card stays clickable. */
@Composable
internal fun Modifier.hiddenEditionMist(visible: Boolean): Modifier {
    val alpha by animateFloatAsState(targetValue = if (visible) 1f else 0.76f, label = "editionVisibilityAlpha")
    val scale by animateFloatAsState(targetValue = if (visible) 1f else 0.995f, label = "editionVisibilityScale")
    val blurRadius by animateDpAsState(targetValue = if (visible) 0.dp else 0.6.dp, label = "editionVisibilityBlur")
    val transformed = graphicsLayer {
        this.alpha = alpha
        scaleX = scale
        scaleY = scale
    }
    return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) transformed.blur(blurRadius) else transformed
}
