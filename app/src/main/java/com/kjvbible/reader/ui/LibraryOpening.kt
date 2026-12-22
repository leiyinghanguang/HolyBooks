package com.kjvbible.reader.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.LibrarySetup
import com.kjvbible.reader.ui.theme.ScriptureFont

@Composable
internal fun LibraryOpening(stage: LibrarySetup) {
    val colors = MaterialTheme.colorScheme
    val gold = colors.tertiary
    Box(Modifier.fillMaxSize().safeDrawingPadding().testTag("librarySetup"), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 360.dp).verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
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
                modifier = Modifier.fillMaxWidth().padding(top = 10.dp).revealMotto(),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = ScriptureFont, fontSize = 18.sp, lineHeight = 27.sp,
                    lineBreak = LineBreak.Heading,
                ),
                color = gold,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            BronzeAltar(Modifier.fillMaxWidth())
            Spacer(Modifier.height(18.dp))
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
