package com.kjvbible.reader.ui

import android.graphics.Rect
import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp

private const val PAGE_ANIMATION_MS = 280

@Composable
fun EdgeNavigationHost(vm: BibleViewModel, content: @Composable (Screen) -> Unit) {
    val view = LocalView.current
    val density = LocalDensity.current
    var size by remember { mutableStateOf(IntSize.Zero) }

    // Android normally treats both edges as Back. Exclude only the right edge
    // so the app can use it for Forward while the system left edge stays Back.
    DisposableEffect(view, size, density) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && size.width > 0 && size.height > 0) {
            val width = with(density) { 56.dp.roundToPx() }
            view.systemGestureExclusionRects = listOf(
                Rect((size.width - width).coerceAtLeast(0), 0, size.width, size.height),
            )
        }
        onDispose {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                view.systemGestureExclusionRects = emptyList()
            }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("navigationRoot")
            .onSizeChanged { size = it },
    ) {
        AnimatedContent(
            targetState = vm.screen,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { pageTransform(vm.navigationMotion) },
            label = "pageNavigation",
        ) { target ->
            content(target)
        }

        if (vm.canGoForward) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(48.dp)
                    .pointerInput(Unit) {
                        val triggerDistance = 56.dp.toPx()
                        var distance = 0f
                        var triggered = false
                        detectHorizontalDragGestures(
                            onDragStart = {
                                distance = 0f
                                triggered = false
                            },
                            onDragEnd = {
                                distance = 0f
                                triggered = false
                            },
                            onDragCancel = {
                                distance = 0f
                                triggered = false
                            },
                        ) { change, dragAmount ->
                            if (triggered) return@detectHorizontalDragGestures
                            distance += dragAmount
                            if (distance <= -triggerDistance) {
                                change.consume()
                                triggered = true
                                vm.forward()
                            }
                        }
                    },
            )
        }
    }
}

private fun pageTransform(motion: NavigationMotion): ContentTransform = when (motion) {
    NavigationMotion.BACK ->
        slideInHorizontally(animationSpec = tween(PAGE_ANIMATION_MS)) { -it } togetherWith
            slideOutHorizontally(animationSpec = tween(PAGE_ANIMATION_MS)) { it }

    NavigationMotion.FORWARD ->
        slideInHorizontally(animationSpec = tween(PAGE_ANIMATION_MS)) { it } togetherWith
            slideOutHorizontally(animationSpec = tween(PAGE_ANIMATION_MS)) { -it }
}
