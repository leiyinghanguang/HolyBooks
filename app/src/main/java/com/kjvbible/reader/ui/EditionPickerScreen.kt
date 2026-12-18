package com.kjvbible.reader.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Language
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.kjvbible.reader.data.RemoteBibleVersion

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditionPickerScreen(vm: BibleViewModel) {
    val bible = vm.visibleEditions.filter { it.collectionId == 1 }
    val quran = vm.visibleEditions.filter { it.collectionId == 2 }
    var manageMode by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var sessionDownloads by remember { mutableStateOf(setOf<String>()) }
    var handledInstallCode by remember { mutableStateOf<String?>(null) }
    val managePulse = if (manageMode) rememberEditionBreathingPulse() else 0f

    LaunchedEffect(vm.lastInstalledEditionCode, manageMode) {
        val code = vm.lastInstalledEditionCode
        if (code != null && code != handledInstallCode) {
            handledInstallCode = code
            if (manageMode) sessionDownloads = sessionDownloads + code
        }
    }
    BackHandler(enabled = manageMode) { manageMode = false }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(if (manageMode) R.string.manage_editions else R.string.choose_edition)) },
                navigationIcon = {
                    if (manageMode || vm.canGoBack) {
                        IconButton(onClick = { if (manageMode) manageMode = false else vm.back() }) {
                            Icon(
                                if (manageMode) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack,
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
                if (manageMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedButton(onClick = vm::showAllEditions, modifier = Modifier.weight(1f)) {
                            Text(stringResource(R.string.show_all_editions))
                        }
                        Button(onClick = { manageMode = false }, modifier = Modifier.weight(1f).testTag("finishManagingEditions")) {
                            Text(stringResource(R.string.done))
                        }
                    }
                } else {
                    Button(
                        onClick = {
                            search = ""
                            sessionDownloads = emptySet()
                            manageMode = true
                        },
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
            }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding).testTag(if (manageMode) "editionVisibilityList" else "editionList"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (!manageMode) {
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
            } else {
                val pendingCode = vm.lastInstalledEditionCode?.takeIf {
                    manageMode && it != handledInstallCode
                }
                val pinnedRemote = pendingCode?.let { sessionDownloads + it } ?: sessionDownloads
                val installedCodes = vm.editions.mapTo(mutableSetOf()) { it.code }
                val installed = vm.editions.filter { it.code !in pinnedRemote && editionMatches(it, search) }
                val remote = vm.remoteCatalog.versions.filter {
                    (it.code !in installedCodes || it.code in pinnedRemote) && vm.remoteCatalog.matches(it, search)
                }
                item(key = "manager-search") {
                    OutlinedTextField(
                        value = search,
                        onValueChange = { search = it },
                        modifier = Modifier.fillMaxWidth().testTag("editionManagerSearch"),
                        label = { Text(stringResource(R.string.search_editions)) },
                        singleLine = true,
                    )
                    Text(
                        text = stringResource(R.string.manage_editions_hint),
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                val managedBible = installed.filter { it.collectionId == 1 }
                val managedQuran = installed.filter { it.collectionId == 2 }
                if (managedBible.isNotEmpty()) {
                    item(key = "managed-bible-heading") { SectionLabel(stringResource(R.string.bible_section)) }
                    items(managedBible, key = { "managed-${it.code}" }) { edition ->
                        InstalledEditionManagerRow(vm, edition, edition.code !in vm.hiddenEditionCodes, managePulse)
                    }
                }
                if (managedQuran.isNotEmpty()) {
                    item(key = "managed-quran-heading") { SectionLabel(stringResource(R.string.quran_section)) }
                    items(managedQuran, key = { "managed-${it.code}" }) { edition ->
                        InstalledEditionManagerRow(vm, edition, edition.code !in vm.hiddenEditionCodes, managePulse)
                    }
                }
                if (remote.isNotEmpty()) {
                    item(key = "remote-heading") {
                        ManagerLabel(stringResource(R.string.downloadable_editions, remote.size))
                        Text(
                            text = stringResource(R.string.remote_rights_hint),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    items(remote, key = { "remote-${it.code}" }) { remoteEdition ->
                        val installedEdition = vm.editions.firstOrNull { it.code == remoteEdition.code }
                        if (installedEdition != null && remoteEdition.code in pinnedRemote) {
                            InstalledEditionManagerRow(
                                vm = vm,
                                edition = installedEdition,
                                visible = installedEdition.code !in vm.hiddenEditionCodes,
                                pulse = managePulse,
                                recentlyDownloaded = remoteEdition.code == vm.lastInstalledEditionCode,
                            )
                        } else {
                            RemoteEditionRow(
                                edition = remoteEdition,
                                state = vm.remoteDownload,
                                onDownload = { vm.downloadRemoteEdition(remoteEdition) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun editionMatches(edition: Edition, query: String): Boolean {
    val needle = query.trim()
    if (needle.isEmpty()) return true
    return listOf(edition.name, edition.displayName, edition.code, edition.language)
        .any { it.contains(needle, ignoreCase = true) }
}

@Composable
private fun ManagerLabel(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 10.dp, bottom = 5.dp),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
    )
}

@Composable
private fun InstalledEditionManagerRow(
    vm: BibleViewModel,
    edition: Edition,
    visible: Boolean,
    pulse: Float,
    recentlyDownloaded: Boolean = false,
) {
    EditionVisibilityRow(
        edition = edition,
        visible = visible,
        hideEnabled = vm.canHideEdition(edition),
        current = edition.id == vm.activeEdition?.id,
        pulse = pulse,
        recentlyDownloaded = recentlyDownloaded,
        onToggle = { vm.setEditionVisible(edition, it) },
    )
}

@Composable
private fun RemoteEditionRow(edition: RemoteBibleVersion, state: RemoteEditionDownload?, onDownload: () -> Unit) {
    val active = state?.code == edition.code
    val busy = state != null && state.error == null
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .testTag("remoteEdition-${edition.code}")
            .clickable(enabled = !busy, onClick = onDownload),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.22f),
        border = BorderStroke(0.6.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.18f)),
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(edition.name, style = MaterialTheme.typography.bodyLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    Text(
                        text = "${edition.language} · ${edition.code} · " + stringResource(
                            when (edition.scope) {
                                "nt" -> R.string.remote_scope_nt
                                "ot" -> R.string.remote_scope_ot
                                "partial" -> R.string.remote_scope_partial
                                else -> R.string.remote_scope_bible
                            },
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (active && state?.error == null) {
                    CircularProgressIndicator(modifier = Modifier.width(24.dp).height(24.dp))
                } else {
                    Icon(Icons.Filled.CloudDownload, contentDescription = stringResource(R.string.download_edition))
                }
            }
            if (edition.notes.isNotBlank()) {
                Text(
                    text = edition.notes,
                    modifier = Modifier.padding(top = 4.dp),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (active && state != null) {
                when {
                    state.error != null -> Text(
                        text = state.error,
                        modifier = Modifier.padding(top = 6.dp),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    state.importing -> {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                        Text(stringResource(R.string.importing_edition), style = MaterialTheme.typography.labelSmall)
                    }
                    else -> {
                        val fraction = state.totalBytes?.takeIf { it > 0 }?.let {
                            (state.downloadedBytes.toFloat() / it).coerceIn(0f, 1f)
                        }
                        if (fraction == null) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
                        } else {
                            LinearProgressIndicator(
                                progress = { fraction },
                                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                            )
                        }
                        Text(
                            text = stringResource(R.string.downloading_edition, (fraction?.times(100))?.toInt() ?: 0),
                            style = MaterialTheme.typography.labelSmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditionVisibilityRow(
    edition: Edition,
    visible: Boolean,
    hideEnabled: Boolean,
    current: Boolean,
    pulse: Float,
    recentlyDownloaded: Boolean = false,
    onToggle: (Boolean) -> Unit,
) {
    val highlight = remember(edition.code) { Animatable(0f) }
    LaunchedEffect(recentlyDownloaded) {
        if (recentlyDownloaded) {
            highlight.snapTo(0f)
            highlight.animateTo(1f, tween(250))
            highlight.animateTo(0f, tween(1_800))
        }
    }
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
    val displayColor = if (visible) cardColor.copy(alpha = 0.18f + pulse * 0.12f) else cardColor
    Surface(
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
        shape = RoundedCornerShape(12.dp),
        color = displayColor.copy(alpha = (displayColor.alpha + highlight.value * 0.45f).coerceAtMost(0.85f)),
        border = BorderStroke(
            width = ((if (visible) 1.2f else 0.6f) + highlight.value * 2f).dp,
            color = if (highlight.value > 0f) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.45f + highlight.value * 0.5f)
            } else {
                borderColor
            },
        ),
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
private fun rememberEditionBreathingPulse(): Float {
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
    return pulse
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
