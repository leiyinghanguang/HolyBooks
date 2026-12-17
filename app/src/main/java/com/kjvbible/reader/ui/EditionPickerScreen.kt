package com.kjvbible.reader.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Edition

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditionPickerScreen(vm: BibleViewModel) {
    val bible = vm.visibleEditions.filter { it.collectionId == 1 }
    val quran = vm.visibleEditions.filter { it.collectionId == 2 }
    var showManager by remember { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.choose_edition)) },
                navigationIcon = {
                    if (vm.canGoBack) {
                        IconButton(onClick = { vm.back() }) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.back),
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
        bottomBar = {
            Surface(color = MaterialTheme.colorScheme.surface, tonalElevation = 3.dp) {
                Button(
                    onClick = { showManager = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                        .testTag("manageEditions"),
                ) {
                    Icon(Icons.Filled.Edit, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.manage_editions))
                }
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag("editionList"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (bible.isNotEmpty()) {
                item(key = "bible-heading") { SectionLabel(stringResource(R.string.bible_section)) }
                items(bible, key = { it.id }) { edition ->
                    EditionRow(edition, edition.id == vm.activeEdition?.id) { vm.selectEdition(edition) }
                }
            }

            if (quran.isNotEmpty()) {
                item(key = "quran-heading") {
                    Spacer(Modifier.height(20.dp))
                    SectionLabel(stringResource(R.string.quran_section))
                }
                items(quran, key = { it.id }) { edition ->
                    EditionRow(edition, edition.id == vm.activeEdition?.id) { vm.selectEdition(edition) }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }

    if (showManager) {
        EditionVisibilityDialog(vm = vm, onDismiss = { showManager = false })
    }
}

@Composable
private fun EditionVisibilityDialog(vm: BibleViewModel, onDismiss: () -> Unit) {
    val breathing = rememberInfiniteTransition(label = "visibleEditionBreathing")
    val pulse by breathing.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1_600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "visibleEditionBreathingPulse",
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.manage_editions)) },
        text = {
            Column {
                Text(
                    text = stringResource(R.string.manage_editions_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 460.dp).testTag("editionVisibilityList")) {
                    items(vm.editions, key = { it.id }) { edition ->
                        val visible = edition.code !in vm.hiddenEditionCodes
                        val hideEnabled = vm.canHideEdition(edition)
                        EditionVisibilityRow(
                            edition = edition,
                            visible = visible,
                            hideEnabled = hideEnabled,
                            current = edition.id == vm.activeEdition?.id,
                            pulse = pulse,
                            onToggle = { vm.setEditionVisible(edition, it) },
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.done)) }
        },
        dismissButton = {
            TextButton(onClick = vm::showAllEditions) { Text(stringResource(R.string.show_all_editions)) }
        },
    )
}

@Composable
private fun EditionVisibilityRow(
    edition: Edition,
    visible: Boolean,
    hideEnabled: Boolean,
    current: Boolean,
    pulse: Float,
    onToggle: (Boolean) -> Unit,
) {
    val cardColor by animateColorAsState(
        targetValue = if (visible) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f)
        },
        label = "editionVisibilityCardColor",
    )
    val borderColor = if (visible) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f + pulse * 0.28f)
    } else {
        MaterialTheme.colorScheme.outline.copy(alpha = 0.16f)
    }
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        shape = RoundedCornerShape(12.dp),
        color = if (visible) cardColor.copy(alpha = 0.18f + pulse * 0.12f) else cardColor,
        border = BorderStroke(if (visible) 1.2.dp else 0.6.dp, borderColor),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("editionVisibility-${edition.code}")
                .toggleable(
                    value = visible,
                    enabled = !visible || hideEnabled,
                    role = Role.Switch,
                    onValueChange = onToggle,
                )
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f).hiddenEditionMist(visible)) {
                Text(
                    text = edition.displayName,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (visible) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                if (visible && !hideEnabled) {
                    Text(
                        text = stringResource(
                            if (current) R.string.current_edition_locked else R.string.last_visible_edition_locked,
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Row(
        modifier = Modifier.padding(top = 8.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            Icons.Filled.Language,
            contentDescription = null,
            modifier = Modifier.width(20.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = text,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

@Composable
private fun EditionRow(edition: Edition, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .selectedEditionGlow(selected, MaterialTheme.colorScheme.primary)
            .testTag(if (selected) "selectedEditionGlow-${edition.code}" else "edition-${edition.code}"),
    ) {
        Surface(
            onClick = onClick,
            modifier = Modifier.fillMaxWidth().padding(2.dp),
            shape = RoundedCornerShape(14.dp),
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            tonalElevation = if (selected) 0.dp else 1.dp,
            border = if (selected) {
                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
            } else {
                null
            },
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = edition.displayName,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = edition.languageBadge,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                )
                if (selected) {
                    Spacer(Modifier.width(10.dp))
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
