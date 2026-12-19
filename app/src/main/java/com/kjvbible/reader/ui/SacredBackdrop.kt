package com.kjvbible.reader.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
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
            painter = painterResource(R.drawable.sacred_architecture_trim),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.fillMaxWidth().height(106.dp).alpha(.12f),
        )
        Image(
            painter = painterResource(R.drawable.sacred_gilded_line),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(18.dp).alpha(.38f),
        )
        Image(
            painter = painterResource(R.drawable.sacred_gilded_line),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().height(18.dp).align(androidx.compose.ui.Alignment.BottomCenter).alpha(.28f),
        )
        Box(modifier = Modifier.fillMaxSize()) { content() }
    }
}
