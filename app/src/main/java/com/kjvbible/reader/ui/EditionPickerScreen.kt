package com.kjvbible.reader.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.data.RemoteBibleVersion

// Freeze the three groups for an editing session. Visibility changes update the
// icon in place, and an in-flight download can finish without moving its row.
internal class EditionPickerState {
    val modeButton = FocusRequester()
    val list = LazyListState()
    var managing by mutableStateOf(false)
        private set
    var search by mutableStateOf("")
        private set

    var originalEditions = emptyList<Edition>()
        private set
    var previouslyHidden = emptyList<Edition>()
        private set
    var catalog = emptyList<RemoteBibleVersion>()
        private set
    private var startIndex = 0
    private var startOffset = 0
    private var pickerSize = 0

    fun start(vm: BibleViewModel) {
        startIndex = list.firstVisibleItemIndex
        startOffset = list.firstVisibleItemScrollOffset
        pickerSize = list.layoutInfo.totalItemsCount
        originalEditions = vm.visibleEditions
        previouslyHidden = vm.editions.filter { it.code in vm.hiddenEditionCodes }
        val installed = vm.editions.mapTo(hashSetOf()) { it.code }
        catalog = vm.remoteCatalog.versions.filterNot { it.code in installed }
        managing = true
    }

    fun filter(query: String) {
        search = query
        if (query.isBlank()) list.requestScrollToItem(startIndex, startOffset)
        else list.requestScrollToItem(0)
    }

    fun finish() {
        // Removing a focused search field can focus the first partially visible
        // card and scroll it fully into view, displacing all the other rows.
        modeButton.requestFocus()
        // The shared list already keeps its anchor for ordinary edits. Search
        // results and the appended groups have no equivalent in the picker.
        if (search.isNotBlank() || list.firstVisibleItemIndex >= pickerSize) {
            list.requestScrollToItem(startIndex, startOffset)
        }
        search = ""
        managing = false
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun EditionPickerScreen(vm: BibleViewModel, state: EditionPickerState) {
    val managing = state.managing
    val search = state.search
    val installed = if (managing) state.originalEditions else vm.visibleEditions
    val bible = installed.filter { !it.isQuran && editionMatches(it, search) }
    val quran = installed.filter { it.isQuran && editionMatches(it, search) }
    val hidden = if (managing) state.previouslyHidden.filter { editionMatches(it, search) } else emptyList()
    val remote = if (managing) state.catalog.filter { vm.remoteCatalog.matches(it, search) } else emptyList()
    val installedByCode = remember(vm.editions) { vm.editions.associateBy { it.code } }

    Scaffold(
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onBackground,
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    if (managing) {
                        OutlinedTextField(
                            value = search,
                            onValueChange = state::filter,
                            modifier = Modifier.fillMaxWidth().padding(end = 8.dp).testTag("editionManagerSearch"),
                            placeholder = {
                                Text(stringResource(R.string.search_editions), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                            trailingIcon = if (search.isEmpty()) null else {
                                {
                                    IconButton(onClick = { state.filter("") }) {
                                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.clear_edition_search))
                                    }
                                }
                            },
                            shape = RoundedCornerShape(16.dp),
                            singleLine = true,
                        )
                    } else {
                        Text(
                            stringResource(R.string.choose_edition),
                            color = MaterialTheme.colorScheme.primary,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                },
                navigationIcon = {
                    if (managing || vm.canGoBack) {
                        IconButton(onClick = { if (managing) state.finish() else vm.back() }) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = .94f),
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 3.dp,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (managing) {
                        OutlinedButton(
                            onClick = vm::showAllEditions,
                            enabled = vm.hiddenEditionCodes.isNotEmpty(),
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(stringResource(R.string.show_all_editions))
                        }
                    }
                    Button(
                        onClick = { if (managing) state.finish() else state.start(vm) },
                        modifier = Modifier.weight(1f).focusRequester(state.modeButton)
                            .testTag(if (managing) "finishManagingEditions" else "manageEditions"),
                    ) {
                        if (!managing) {
                            Icon(Icons.Filled.Edit, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(stringResource(if (managing) R.string.done else R.string.manage_editions))
                    }
                }
            }
        },
    ) { padding ->
        LazyColumn(
            state = state.list,
            modifier = Modifier.fillMaxSize().padding(padding).testTag(if (managing) "editionVisibilityList" else "editionList"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            editionSection(R.string.bible_section, bible, vm, managing)
            editionSection(R.string.quran_section, quran, vm, managing)
            if (managing) {
                editionSection(R.string.previously_hidden_editions, hidden, vm, managing)
                if (search.isBlank()) {
                    item(key = "visibility-hint") {
                        Text(
                            text = stringResource(R.string.manage_editions_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (bible.isEmpty() && quran.isEmpty() && hidden.isEmpty() && remote.isEmpty()) {
                    item(key = "empty") {
                        Text(stringResource(R.string.no_results), modifier = Modifier.padding(vertical = 12.dp))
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
                    items(remote, key = { it.code }) { version ->
                        val edition = installedByCode[version.code]
                        if (edition != null) {
                            EditionRow(vm, edition, managing = true, recentlyDownloaded = version.code == vm.lastInstalledEditionCode)
                        } else {
                            RemoteEditionRow(
                                edition = version,
                                state = vm.remoteDownload,
                                onDownload = { vm.downloadRemoteEdition(version) },
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun LazyListScope.editionSection(
    title: Int,
    editions: List<Edition>,
    vm: BibleViewModel,
    managing: Boolean,
) {
    if (editions.isEmpty()) return
    item(key = title) {
        if (title == R.string.previously_hidden_editions) ManagerLabel(stringResource(title))
        else SectionLabel(stringResource(title), teal = title == R.string.quran_section)
    }
    items(editions, key = { it.code }) { edition ->
        EditionRow(vm, edition, managing)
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
        contentColor = MaterialTheme.colorScheme.onSurface,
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
                if (active && state.error == null) {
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
            if (active) {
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
private fun SectionLabel(text: String, teal: Boolean) {
    ClothPanel(teal, Modifier.padding(top = if (teal) 10.dp else 0.dp, bottom = 3.dp)) {
        Row(
            Modifier.align(Alignment.Center).padding(vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TitleFinial(Modifier.weight(1f), reverse = false)
            Text(
                text,
                modifier = Modifier.padding(horizontal = 12.dp).weight(2f, fill = false),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            TitleFinial(Modifier.weight(1f), reverse = true)
        }
    }
}

@Composable
private fun EditionRow(
    vm: BibleViewModel,
    edition: Edition,
    managing: Boolean,
    recentlyDownloaded: Boolean = false,
) {
    val selected = edition.id == vm.activeEdition?.id
    val visible = !managing || edition.code !in vm.hiddenEditionCodes
    val locked = managing && visible && !vm.canHideEdition(edition)
    val colors = MaterialTheme.colorScheme
    val teal = edition.isQuran
    val accent = if (teal) {
        if (androidx.compose.foundation.isSystemInDarkTheme()) Color(0xFF96D4C9) else Color(0xFF135556)
    } else colors.primary
    val highlight = remember(edition.code) { Animatable(0f) }
    LaunchedEffect(recentlyDownloaded) {
        if (recentlyDownloaded) {
            highlight.animateTo(1f, tween(250))
            highlight.animateTo(0f, tween(1_800))
        }
    }
    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.tertiaryContainer
            !visible -> colors.surfaceVariant.copy(alpha = 0.34f)
            else -> colors.surface
        },
        label = "editionCardBackground",
    )
    val interaction = if (managing) {
        Modifier.testTag("editionVisibility-${edition.code}").toggleable(
            value = visible,
            enabled = !locked,
            role = Role.Switch,
            onValueChange = { vm.setEditionVisible(edition, it) },
        )
    } else {
        Modifier.testTag(if (selected) "selectedEditionGlow-${edition.code}" else "edition-${edition.code}")
            .clickable(role = Role.Button) { vm.selectEdition(edition) }
    }

    Box(
        modifier = Modifier.fillMaxWidth().testTag("editionCard-${edition.code}")
            .selectedEditionGlow(selected, colors.tertiary),
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth().padding(2.dp),
            shape = RoundedCornerShape(14.dp),
            color = background,
            contentColor = when {
                selected -> colors.onTertiaryContainer
                !visible -> colors.onSurfaceVariant
                else -> colors.onSurface
            },
            tonalElevation = 0.dp,
            border = when {
                highlight.value > 0f -> BorderStroke(2.dp, colors.primary.copy(alpha = highlight.value))
                selected -> BorderStroke(1.dp, colors.tertiary)
                else -> BorderStroke(1.dp, colors.outlineVariant)
            },
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().then(interaction).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditionBinding(teal, Modifier.hiddenEditionMist(visible))
                Spacer(Modifier.width(12.dp))
                Text(
                    text = edition.displayName,
                    modifier = Modifier.weight(1f).testTag("editionTitle-${edition.code}").hiddenEditionMist(visible),
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Serif, fontSize = 17.sp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(12.dp))
                Text(
                    text = edition.languageBadge,
                    modifier = Modifier.testTag("editionBadge-${edition.code}")
                        .background(accent.copy(alpha = .09f), RoundedCornerShape(5.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.width(10.dp))
                // Reserve the icon space even for an unselected edition. A long
                // title must wrap at exactly the same word in both modes.
                Box(modifier = Modifier.size(24.dp), contentAlignment = Alignment.Center) {
                    when {
                        locked -> Icon(
                            Icons.Filled.Lock,
                            contentDescription = stringResource(
                                if (selected) R.string.current_edition_locked else R.string.last_visible_edition_locked,
                            ),
                            tint = colors.primary,
                        )
                        managing -> Icon(
                            if (visible) Icons.Filled.Visibility else Icons.Filled.VisibilityOff,
                            contentDescription = stringResource(if (visible) R.string.hide_edition else R.string.show_edition),
                            tint = if (visible) colors.primary else colors.onSurfaceVariant,
                        )
                        selected -> Icon(Icons.Filled.Check, contentDescription = null, tint = accent)
                        else -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
