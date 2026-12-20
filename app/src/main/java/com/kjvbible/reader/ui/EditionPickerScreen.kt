package com.kjvbible.reader.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

    Box(modifier = Modifier.fillMaxSize()) {
        PickerPaperBackdrop()
        Scaffold(
            containerColor = Color.Transparent,
            contentColor = MaterialTheme.colorScheme.onBackground,
            topBar = {
                TopAppBar(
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
                                shape = RoundedCornerShape(12.dp),
                                singleLine = true,
                            )
                        } else {
                            Text(
                                text = stringResource(R.string.picker_library),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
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
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .95f),
                        titleContentColor = MaterialTheme.colorScheme.primary,
                        navigationIconContentColor = MaterialTheme.colorScheme.primary,
                        actionIconContentColor = MaterialTheme.colorScheme.primary,
                    ),
                )
            },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = .98f),
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    shadowElevation = 10.dp,
                ) {
                    Column {
                        HorizontalDivider(color = MaterialTheme.colorScheme.tertiary.copy(alpha = .72f))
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
                }
            },
        ) { padding ->
            LazyColumn(
                state = state.list,
                modifier = Modifier.fillMaxSize().padding(padding).testTag(if (managing) "editionVisibilityList" else "editionList"),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                item(key = "picker-title") { PickerPageTitle() }
                if (bible.isNotEmpty()) {
                    item(key = "bible-shelf") {
                        EditionShelf(
                            title = stringResource(R.string.bible_section),
                            quran = false,
                            editions = bible,
                            vm = vm,
                            managing = managing,
                        )
                    }
                }
                if (quran.isNotEmpty()) {
                    item(key = "quran-shelf") {
                        EditionShelf(
                            title = stringResource(R.string.quran_section),
                            quran = true,
                            editions = quran,
                            vm = vm,
                            managing = managing,
                        )
                    }
                }
                item(key = "picker-footnote") { PickerFootnote() }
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
}

@Composable
private fun PickerPaperBackdrop() {
    val colors = MaterialTheme.colorScheme
    Box(modifier = Modifier.fillMaxSize().background(colors.background)) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.radialGradient(
                    colors = listOf(colors.surface.copy(alpha = .92f), Color.Transparent),
                    center = Offset(size.width * .5f, size.height * .08f),
                    radius = size.width * .94f,
                ),
            )
            drawRect(
                brush = Brush.horizontalGradient(
                    0f to colors.tertiary.copy(alpha = .075f),
                    .28f to Color.Transparent,
                    .72f to Color.Transparent,
                    1f to colors.tertiary.copy(alpha = .075f),
                ),
            )
        }
        Image(
            painter = painterResource(R.drawable.picker_linen),
            contentDescription = null,
            contentScale = ContentScale.FillBounds,
            modifier = Modifier.fillMaxSize().alpha(.55f),
        )
    }
}

@Composable
private fun PickerPageTitle() {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        PickerWing(flipped = false)
        Text(
            text = stringResource(R.string.choose_edition),
            modifier = Modifier.padding(horizontal = 13.dp),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 27.sp,
            ),
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center,
        )
        PickerWing(flipped = true)
    }
}

@Composable
private fun PickerWing(flipped: Boolean) {
    val gold = MaterialTheme.colorScheme.tertiary
    Canvas(modifier = Modifier.width(50.dp).height(14.dp)) {
        val y = size.height / 2f
        val colors = if (flipped) listOf(gold, Color.Transparent) else listOf(Color.Transparent, gold)
        drawLine(
            brush = Brush.horizontalGradient(colors = colors, startX = 0f, endX = size.width),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1.5.dp.toPx(),
        )
        val x = if (flipped) size.width * .14f else size.width * .86f
        val r = 3.2.dp.toPx()
        val diamond = Path().apply {
            moveTo(x, y - r)
            lineTo(x + r, y)
            lineTo(x, y + r)
            lineTo(x - r, y)
            close()
        }
        drawPath(diamond, gold)
    }
}

@Composable
private fun PickerFootnote() {
    Text(
        text = stringResource(R.string.picker_footnote),
        modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun EditionShelf(
    title: String,
    quran: Boolean,
    editions: List<Edition>,
    vm: BibleViewModel,
    managing: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = colors.surface,
        contentColor = colors.onSurface,
        border = BorderStroke(1.dp, colors.outlineVariant),
        shadowElevation = 5.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp)
                .border(1.dp, colors.outlineVariant.copy(alpha = .55f), RoundedCornerShape(5.dp)),
        ) {
            ShelfBanner(title = title, quran = quran)
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
                editions.forEachIndexed { index, edition ->
                    EditionRow(vm, edition, managing = managing)
                    if (index < editions.lastIndex) {
                        HorizontalDivider(color = colors.outlineVariant.copy(alpha = .72f))
                    }
                }
            }
        }
    }
}

@Composable
private fun ShelfBanner(title: String, quran: Boolean) {
    val colors = if (quran) {
        listOf(Color(0xFF1C6063), Color(0xFF104247), Color(0xFF0A3036))
    } else {
        listOf(Color(0xFF98394B), Color(0xFF742334), Color(0xFF531621))
    }
    val gold = Color(0xFFF0CE85)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(90.dp)
            .clip(RoundedCornerShape(topStart = 5.dp, topEnd = 5.dp))
            .background(Brush.verticalGradient(colors)),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (quran) {
                val radius = 13.dp.toPx()
                val sideOffset = 25.dp.toPx()
                for (cx in listOf(sideOffset, size.width - sideOffset)) {
                    val cy = size.height / 2f
                    val outer = diamondPath(cx, cy, radius)
                    val inner = diamondPath(cx, cy, radius * .56f)
                    drawPath(outer, gold.copy(alpha = .72f), style = Stroke(1.2.dp.toPx()))
                    drawPath(inner, gold.copy(alpha = .6f), style = Stroke(1.dp.toPx()))
                    drawCircle(gold.copy(alpha = .75f), radius * .12f, Offset(cx, cy))
                }
            } else {
                val pillarWidth = 8.dp.toPx()
                val sideOffset = 24.dp.toPx()
                val pillarBrush = Brush.verticalGradient(
                    listOf(
                        Color(0xFF75461A),
                        Color(0xFFF6CF7A),
                        Color(0xFFDCAC59),
                        Color(0xFFB87B33),
                        Color(0xFF78421B),
                    ),
                )
                for (x in listOf(sideOffset, size.width - sideOffset - pillarWidth)) {
                    drawRect(pillarBrush, Offset(x, 4.dp.toPx()), Size(pillarWidth, size.height - 8.dp.toPx()))
                    drawRect(gold.copy(alpha = .75f), Offset(x - 2.dp.toPx(), 8.dp.toPx()), Size(pillarWidth + 4.dp.toPx(), 3.dp.toPx()))
                    drawRect(gold.copy(alpha = .65f), Offset(x - 2.dp.toPx(), size.height - 12.dp.toPx()), Size(pillarWidth + 4.dp.toPx(), 3.dp.toPx()))
                }
            }
            drawRect(Color(0xFFBD924F), Offset(0f, 0f), Size(size.width, 1.dp.toPx()))
            drawRect(Color(0xFFB58849), Offset(0f, size.height - 1.dp.toPx()), Size(size.width, 1.dp.toPx()))
        }
        Text(
            text = title,
            modifier = Modifier.padding(horizontal = 48.dp),
            style = MaterialTheme.typography.headlineSmall.copy(
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                fontSize = 27.sp,
            ),
            color = Color(0xFFFFF2D0),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

private fun diamondPath(cx: Float, cy: Float, radius: Float): Path = Path().apply {
    moveTo(cx, cy - radius)
    lineTo(cx + radius, cy)
    lineTo(cx, cy + radius)
    lineTo(cx - radius, cy)
    close()
}

private fun LazyListScope.editionSection(
    title: Int,
    editions: List<Edition>,
    vm: BibleViewModel,
    managing: Boolean,
) {
    if (editions.isEmpty()) return
    item(key = title) {
        if (title == R.string.previously_hidden_editions) {
            ManagerLabel(stringResource(title))
        } else {
            SectionLabel(stringResource(title), teal = title == R.string.quran_section)
        }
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
    val highlight = remember(edition.code) { Animatable(0f) }
    LaunchedEffect(recentlyDownloaded) {
        if (recentlyDownloaded) {
            highlight.animateTo(1f, tween(250))
            highlight.animateTo(0f, tween(1_800))
        }
    }
    val background by animateColorAsState(
        targetValue = when {
            selected -> colors.primaryContainer
            !visible -> colors.surfaceVariant.copy(alpha = 0.34f)
            managing -> colors.surface.copy(alpha = 0.78f)
            else -> Color.Transparent
        },
        label = "editionCardBackground",
    )
    val contentColor = when {
        selected -> colors.onPrimaryContainer
        !visible -> colors.onSurfaceVariant
        else -> colors.onSurface
    }
    val interaction = if (managing) {
        Modifier.testTag("editionVisibility-${edition.code}").toggleable(
            value = visible,
            enabled = !locked,
            role = Role.Switch,
            onValueChange = { vm.setEditionVisible(edition, it) },
        )
    } else {
        Modifier
            .testTag(if (selected) "selectedEditionGlow-${edition.code}" else "edition-${edition.code}")
            .clickable(role = Role.Button) { vm.selectEdition(edition) }
    }
    val highlightBorder = if (highlight.value > 0f) {
        Modifier.border(2.dp, colors.primary.copy(alpha = highlight.value), RoundedCornerShape(4.dp))
    } else Modifier
    val subtitle = if (edition.isQuran) edition.languageBadge else edition.subtitle.ifBlank { edition.languageBadge }

    Box(modifier = Modifier.fillMaxWidth().testTag("editionCard-${edition.code}")) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .then(interaction)
                .then(highlightBorder)
                .background(background, RoundedCornerShape(4.dp))
                .padding(horizontal = 6.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BindingBadge(edition)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = edition.displayName,
                    modifier = Modifier.testTag("editionTitle-${edition.code}").hiddenEditionMist(visible),
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = FontFamily.Serif,
                        fontWeight = FontWeight.Bold,
                        fontSize = 18.sp,
                    ),
                    color = contentColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    modifier = Modifier.padding(top = 2.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = if (selected) colors.onPrimaryContainer.copy(alpha = .78f) else colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(10.dp))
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
                    selected -> Icon(Icons.Filled.Check, contentDescription = null, tint = colors.tertiary)
                    else -> Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.tertiary)
                }
            }
        }
    }
}

@Composable
private fun BindingBadge(edition: Edition) {
    val shape = RoundedCornerShape(topStart = 4.dp, bottomStart = 4.dp, topEnd = 2.dp, bottomEnd = 2.dp)
    Box(
        modifier = Modifier
            .width(40.dp)
            .height(52.dp)
            .testTag("editionBadge-${edition.code}")
            .shadow(2.dp, shape, clip = false)
            .background(edition.bindingCover(), shape)
            .border(1.dp, Color(0xFF3F2D16).copy(alpha = .66f), shape),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.matchParentSize().background(
                Brush.horizontalGradient(
                    0f to Color(0x55160800),
                    .06f to Color(0x33FFFFFF),
                    .12f to Color(0x55240E00),
                    .16f to Color.Transparent,
                ),
                shape,
            ),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(3.dp)
                .border(1.dp, Color(0xFFEEC471).copy(alpha = .9f), RoundedCornerShape(2.dp)),
        )
        if (edition.isQuran) {
            QuranRosette(Modifier.size(25.dp))
        } else {
            Text(
                text = edition.languageBadge,
                modifier = Modifier.padding(horizontal = 2.dp),
                color = Color(0xFFFFE4A4),
                fontSize = 9.sp,
                fontFamily = FontFamily.Serif,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun QuranRosette(modifier: Modifier) {
    val gold = Color(0xFFF0CE85)
    Canvas(modifier) {
        val radius = size.minDimension * .38f
        drawPath(
            diamondPath(center.x, center.y, radius),
            gold.copy(alpha = .9f),
            style = Stroke(1.dp.toPx()),
        )
        drawPath(
            diamondPath(center.x, center.y, radius * .55f),
            gold.copy(alpha = .78f),
            style = Stroke(.8.dp.toPx()),
        )
        drawCircle(gold.copy(alpha = .9f), radius * .13f)
    }
}

private fun Edition.bindingCover(): Color = when (code) {
    "asv" -> Color(0xFF304569)
    "web" -> Color(0xFF386152)
    "ylt" -> Color(0xFF5E3B58)
    "cuv" -> Color(0xFF974729)
    "quran_ar" -> Color(0xFF0C5354)
    "quran_deepseek_zh" -> Color(0xFF28506E)
    "quran_ds_en" -> Color(0xFF28503B)
    else -> Color(0xFF752337)
}
