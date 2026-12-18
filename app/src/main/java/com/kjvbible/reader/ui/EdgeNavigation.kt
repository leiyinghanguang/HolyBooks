package com.kjvbible.reader.ui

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
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

private const val PAGE_ANIMATION_MS = 280

@Composable
fun EdgeNavigationHost(vm: BibleViewModel, allowForward: Boolean, content: @Composable (Screen) -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clipToBounds()
            .testTag("navigationRoot"),
    ) {
        AnimatedContent(
            targetState = vm.screen,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = { pageTransform(vm.navigationMotion) },
            label = "pageNavigation",
        ) { target ->
            content(target)
        }

        if (allowForward && vm.canGoForward) {
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .width(48.dp)
                    // Keep Android's right-edge Back gesture from winning over
                    // the app's Forward gesture. Left-edge Back stays native.
                    .systemGestureExclusion()
                    .testTag("forwardEdge")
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
