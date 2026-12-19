package com.kjvbible.reader.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R

/** Quiet architectural framing inspired by the supplied sanctuary trim. */
@Composable
internal fun SacredBackdrop(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    listOf(Color(0xFF4A1826).copy(alpha = .16f), Color.Transparent, Color.Transparent),
                ),
            ),
        )
        Image(
            painter = painterResource(R.drawable.ornate_frame_bg),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize().alpha(.10f),
        )
        Image(
            painter = painterResource(R.drawable.ornate_dragon_medallion),
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(220.dp).align(Alignment.Center).alpha(.032f),
        )
        Image(
            painter = painterResource(R.drawable.sacred_gilded_line),
            modifier = Modifier.fillMaxWidth().height(18.dp).alpha(.38f),
            contentDescription = null,
        )
        Image(
            painter = painterResource(R.drawable.sacred_gilded_line),
            modifier = Modifier.fillMaxWidth().height(18.dp).align(Alignment.BottomCenter).alpha(.28f),
            contentDescription = null,
        )
        Box(modifier = Modifier.fillMaxSize()) { content() }
    }
}
