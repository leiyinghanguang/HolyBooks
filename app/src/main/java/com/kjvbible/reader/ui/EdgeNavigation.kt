package com.kjvbible.reader.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlin.math.abs

private const val PAGE_ANIMATION_MS = 280

@Composable
fun EdgeNavigationHost(vm: BibleViewModel, allowForward: Boolean, content: @Composable (Screen) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("navigationRoot")
            .forwardFromRightEdge(vm, enabled = allowForward && vm.canGoForward),
    ) {
        AnimatedContent(
            targetState = vm.screen,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                // Start loading immediately. Leave the outgoing binding or number in place
                // for the short foil stroke before sliding the two pages together.
                val foil = (initialState == Screen.Picker && targetState == Screen.Home) ||
                    (initialState is Screen.Chapters && targetState is Screen.Reader)
                pageTransform(vm.navigationMotion, if (foil) FOIL_MS else 0)
            },
            label = "pageNavigation",
        ) { target ->
            content(target)
        }
    }
}

// Observe gestures on the parent. An overlay here would hide every button under the edge.
@Composable
private fun Modifier.forwardFromRightEdge(vm: BibleViewModel, enabled: Boolean): Modifier {
    if (!enabled) return this
    val edgeWidth = with(LocalDensity.current) { 48.dp.toPx() }
    return systemGestureExclusion { coordinates ->
        // Reserve only the right edge. Android still handles Back on the left.
        val right = coordinates.size.width.toFloat()
        Rect((right - edgeWidth).coerceAtLeast(0f), 0f, right, coordinates.size.height.toFloat())
    }.pointerInput(vm, vm.screen, edgeWidth) {
        val triggerDistance = 56.dp.toPx()
        awaitEachGesture {
            // Clickable children can consume down. Let them keep taps and let lists scroll.
            val down = awaitFirstDown(requireUnconsumed = false)
            if (down.position.x < size.width - edgeWidth) return@awaitEachGesture

            var dragging = false
            while (true) {
                val change = awaitPointerEvent().changes.singleOrNull() ?: break
                if (change.id != down.id || !change.pressed || change.isConsumed) break
                val delta = change.position - down.position
                if (!dragging) {
                    if (delta.getDistance() <= viewConfiguration.touchSlop) continue
                    if (-delta.x <= abs(delta.y)) break
                    dragging = true
                }
                change.consume()
                if (-delta.x >= triggerDistance) {
                    vm.forward()
                    break
                }
            }
        }
    }
}

private fun pageTransform(motion: NavigationMotion, hold: Int): ContentTransform = when (motion) {
    NavigationMotion.BACK ->
        slideInHorizontally(animationSpec = tween(PAGE_ANIMATION_MS)) { -it } togetherWith
            slideOutHorizontally(animationSpec = tween(PAGE_ANIMATION_MS)) { it }

    NavigationMotion.FORWARD ->
        slideInHorizontally(animationSpec = tween(PAGE_ANIMATION_MS, delayMillis = hold)) { it } togetherWith
            slideOutHorizontally(animationSpec = tween(PAGE_ANIMATION_MS, delayMillis = hold)) { -it }
}
