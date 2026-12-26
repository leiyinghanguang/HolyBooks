package com.kjvbible.reader.ui

import android.text.format.Formatter
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CompareArrows
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kjvbible.reader.R
import com.kjvbible.reader.data.*
import java.time.LocalDate

internal enum class Panel(val label: Int, val icon: ImageVector) {
    Menu(R.string.reader_tools, Icons.Default.MoreVert),
    Parallel(R.string.parallel, Icons.AutoMirrored.Filled.CompareArrows),
    Listening(R.string.listen_options, Icons.Default.Headphones),
    Download(R.string.audio_shelf, Icons.Default.Download),
    Study(R.string.study, Icons.AutoMirrored.Filled.MenuBook),
    Plan(R.string.plan, Icons.Default.CalendarMonth),
    Language(R.string.ui_language, Icons.Default.Language),
    Backup(R.string.backup, Icons.Default.ImportExport),
}

@Composable
internal fun ToolDialog(
    title: String,
    close: () -> Unit,
    content: @Composable ColumnScope.() -> Unit,
) {
    AlertDialog(
        onDismissRequest = close,
        title = {
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold,
            )
        },
        text = {
            Column(
                Modifier.fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                content()
            }
        },
        confirmButton = { TextButton(onClick = close) { Text(stringResource(R.string.close)) } },
    )
}

@Composable
internal fun OptionRow(
    label: String,
    selected: Boolean = false,
    icon: ImageVector? = null,
    tip: String? = null,
    click: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .background(
                if (selected) colors.primaryContainer else colors.surface.copy(alpha = 0f),
                RoundedCornerShape(12.dp),
            )
            .clickable(onClick = click)
            .heightIn(min = 48.dp)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp),
    ) {
        if (icon != null) Icon(icon, null, tint = colors.tertiary, modifier = Modifier.size(21.dp))
        Column(Modifier.weight(1f)) {
            Text(
                label,
                style = MaterialTheme.typography.bodyLarge,
                color = if (selected) colors.onPrimaryContainer else colors.onSurface,
            )
            if (!tip.isNullOrBlank()) Hint(tip)
        }
        if (selected)
            Icon(Icons.Default.Check, null, tint = colors.primary, modifier = Modifier.size(19.dp))
        else if (icon != null)
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = colors.tertiary)
    }
}

@Composable
internal fun Hint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun Caption(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
internal fun Chips(values: List<String>, selected: Int, click: (Int) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        values.forEachIndexed { i, value ->
            FilterChip(selected == i, { click(i) }, { Text(value) })
        }
    }
}

@Composable
internal fun ToolsPanel(vm: BibleViewModel, initial: Panel, close: () -> Unit) {
    val e = vm.activeEdition ?: return
    val t = vm.tools
    val context = LocalContext.current
    LaunchedEffect(vm.audioNoticeRes) {
        val notice = vm.audioNoticeRes ?: return@LaunchedEffect
        if (vm.screen !is Screen.Reader) {
            Toast.makeText(context, notice, Toast.LENGTH_SHORT).show()
            vm.consumeAudioNotice()
        }
    }
    LaunchedEffect(e.code) { if (e.isQuran) vm.preloadVoices(e.code) }
    var page by remember(initial) { mutableStateOf(initial) }
    var sources by remember { mutableStateOf(false) }
    val dismiss = { if (page == initial) close() else page = initial }
    if (sources) {
        AudioModeDialog(
            e.code,
            vm.audioMode,
            vm.availableVoices,
            vm.checkingVoices(e.code),
            { vm.loadVoices(e.code, true) },
            {
                vm.selectAudioMode(it)
                sources = false
            },
            { sources = false },
        )
        return
    }
    if (page == Panel.Study) {
        StudyPanel(vm, dismiss, close)
        return
    }
    key(page) {
        ToolDialog(stringResource(page.label), dismiss) {
            when (page) {
                Panel.Menu -> {
                    if (vm.screen is Screen.Reader) {
                        FontControls(vm)
                        val plan = t.plan(e.code)
                        val chapter = vm.reader?.let { Passage(it.book.id, it.chapter) }
                        if (
                            plan != null &&
                                chapter != null &&
                                (plan.book == 0 || plan.book == chapter.book)
                        ) {
                            val done = chapter.id in t.read(e.code)
                            OptionRow(
                                stringResource(
                                    if (done) R.string.read_done else R.string.mark_read
                                ),
                                selected = done,
                                icon = Icons.Default.CheckCircle,
                            ) {
                                t.check(e.code, chapter)
                            }
                        }
                        HorizontalDivider()
                    }
                    Panel.entries
                        .filter { it != Panel.Menu }
                        .forEach { next ->
                            val tip =
                                when (next) {
                                    Panel.Parallel ->
                                        t.companion(e, vm.editions)?.displayName
                                            ?: stringResource(R.string.parallel_off)
                                    Panel.Listening ->
                                        speedLabel(t.speed) +
                                            if (vm.sleepMinutes != 0)
                                                " · " + sleepLabel(vm.sleepMinutes)
                                            else ""
                                    Panel.Plan ->
                                        t.plan(e.code)?.let {
                                            vm.tools.read(e.code).size.toString() +
                                                " / " +
                                                it.list(vm.books).size
                                        }
                                    else -> null
                                }
                            OptionRow(stringResource(next.label), icon = next.icon, tip = tip) {
                                page = next
                            }
                        }
                }
                Panel.Parallel -> {
                    val alt = t.companion(e, vm.editions)
                    Hint(stringResource(R.string.compare_hint))
                    Caption(e.displayName)
                    OptionRow(stringResource(R.string.parallel_off), alt == null) {
                        vm.setCompare(null)
                        close()
                    }
                    vm.editions
                        .filter { it.id != e.id && it.collectionId == e.collectionId }
                        .sortedBy { it.language == e.language }
                        .forEach { item ->
                            OptionRow(item.displayName, item.id == alt?.id) {
                                vm.setCompare(item)
                                close()
                            }
                        }
                    if (alt != null) {
                        HorizontalDivider()
                        OptionRow(
                            stringResource(R.string.listen_options),
                            icon = Panel.Listening.icon,
                        ) {
                            page = Panel.Listening
                        }
                    }
                }
                Panel.Listening -> {
                    if (e.isQuran || e.code in recordedBibles) {
                        OptionRow(
                            stringResource(R.string.choose_audio),
                            icon = Icons.Default.RecordVoiceOver,
                            tip = stringResource(vm.audioMode.label()),
                        ) {
                            sources = true
                        }
                    }
                    RecordingSample(vm, e)
                    Caption(stringResource(R.string.rate))
                    val speeds = listOf(.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)
                    Chips(speeds.map(::speedLabel), speeds.indexOf(t.speed)) {
                        vm.speed(speeds[it])
                    }
                    Caption(
                        stringResource(R.string.timer) +
                            (if (vm.sleepMinutes > 0) " · " + sleepLabel(vm.sleepMinutes) else "")
                    )
                    val times = listOf(0, 15, 30, 60, -1)
                    Chips(times.map { sleepLabel(it) }, times.indexOf(vm.sleepMinutes)) {
                        vm.sleep(times[it])
                    }
                    PracticeOptions(vm, e, t.companion(e, vm.editions) != null)
                    if (e.isQuran && QuranVoice.entries.any {
                            it.edition == e.code && it !in vm.availableVoices
                        }) {
                        HorizontalDivider()
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(stringResource(R.string.auto_voices), Modifier.weight(1f))
                            Switch(
                                t.discovery,
                                {
                                    t.discover(it)
                                    if (it) vm.loadVoices(e.code, true)
                                },
                            )
                        }
                    }
                    TextButton({ page = Panel.Download }) {
                        Text(stringResource(R.string.audio_shelf))
                    }
                }
                Panel.Language -> {
                    listOf(
                            "auto" to stringResource(R.string.edition_language),
                            "system" to stringResource(R.string.device_language),
                            "zh-CN" to "简体中文",
                            "zh-TW" to "繁體中文",
                            "en" to "English",
                            "ar" to "العربية",
                        )
                        .forEach { (tag, label) ->
                            OptionRow(label, t.locale == tag) { t.language(tag) }
                        }
                }
                Panel.Download -> DownloadPanel(vm, e) { sources = true }
                Panel.Plan -> PlanPanel(vm, e, close)
                Panel.Backup -> BackupPanel(vm)
                else -> Unit
            }
        }
    }
}

@Composable
private fun FontControls(vm: BibleViewModel) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(R.string.reading_text_size), Modifier.weight(1f))
        TextButton(vm::decreaseFont) { Text("A−") }
        Text(vm.fontSize.toString())
        TextButton(vm::increaseFont) { Text("A+") }
    }
}

internal fun speedLabel(rate: Float) = rate.toString().removeSuffix(".0") + "×"

@Composable
private fun sleepLabel(min: Int) =
    when (min) {
        0 -> stringResource(R.string.timer_off)
        -1 -> stringResource(R.string.timer_end)
        else -> stringResource(R.string.mins, min)
    }

@Composable
private fun PracticeOptions(vm: BibleViewModel, e: Edition, dual: Boolean) {
    val t = vm.tools
    if (dual) {
        Caption(stringResource(R.string.parallel))
        Chips(
            listOf(R.string.main_only, R.string.main_first, R.string.alt_first).map {
                stringResource(it)
            },
            t.order(e),
        ) {
            t.sequence(e, order = it)
        }
    }
    Caption(stringResource(R.string.repeat_verse))
    Chips((1..5).map { it.toString() + "×" }, t.repeat(e) - 1) { t.sequence(e, repeat = it + 1) }
    Hint(stringResource(R.string.repeat_hint))
}

/** Uses the same verified catalogue and local files, without updating listening history. */
@Composable
private fun RecordingSample(vm: BibleViewModel, edition: Edition) {
    val source = vm.sourceFor(edition) ?: return
    val reading by vm.speechState.collectAsState()
    val clip =
        remember(edition.id, source, vm.reader?.book?.id, vm.reader?.chapter, vm.books) {
            vm.audioTracks(if (vm.reader != null) 0 else 2).firstOrNull()
        } ?: return
    var failed by remember(clip) { mutableStateOf(false) }
    val player =
        remember(clip) {
            com.kjvbible.reader.tts
                .OnlineChapterSpeaker(vm.shelf) { failed = true }
        }
    val state by player.state.collectAsState()
    val playing = state.loading || state.playing
    val activity =
        androidx.activity.compose.LocalActivity.current as? androidx.activity.ComponentActivity
    DisposableEffect(player, activity) {
        val observer =
            androidx.lifecycle.LifecycleEventObserver { _, event ->
                if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) player.stop()
            }
        activity?.lifecycle?.addObserver(observer)
        onDispose {
            activity?.lifecycle?.removeObserver(observer)
            player.close()
        }
    }
    LaunchedEffect(failed, reading.playing, reading.loading) {
        if (failed || reading.playing || reading.loading) player.stop()
    }
    TextButton(
        {
            if (playing) player.stop()
            else {
                failed = false
                val start = clip.firstVerse?.let { clip.verseStartMs.getOrNull(it - 1) } ?: 0
                player.play(
                    listOf(clip.copy(endMs = minOf(clip.endMs ?: Int.MAX_VALUE, start + 12000))),
                    source,
                )
            }
        },
        enabled = !reading.playing && !reading.loading,
    ) {
        Icon(if (playing) Icons.Default.Stop else Icons.Default.PlayArrow, null)
        Text(stringResource(if (playing) R.string.preview_stop else R.string.preview_sample))
    }
    if (failed) Hint(stringResource(R.string.preview_error))
}

@Composable
private fun DownloadPanel(vm: BibleViewModel, e: Edition, voices: () -> Unit) {
    val shelf = vm.shelf
    val context = LocalContext.current
    LaunchedEffect(Unit) { shelf.scan() }
    var scope by remember { mutableIntStateOf(if (vm.reader == null) 2 else 0) }
    var confirmation by remember { mutableIntStateOf(0) }
    Text(
        stringResource(
            R.string.audio_files,
            shelf.count,
            Formatter.formatFileSize(context, shelf.size),
        )
    )
    if (e.isQuran || e.code in recordedBibles)
        OptionRow(
            stringResource(R.string.choose_audio),
            icon = Icons.Default.Headphones,
            tip = stringResource(vm.audioMode.label()),
            click = voices,
        )
    val source = vm.sourceFor(e)
    val canDownload = source != null
    RecordingSample(vm, e)
    if (shelf.busy || shelf.total > 0) {
        LinearProgressIndicator(
            progress = { shelf.done.toFloat() / shelf.total.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth(),
        )
        Text(shelf.done.toString() + " / " + shelf.total)
    }
    if (shelf.failed) Hint(stringResource(R.string.audio_failure))
    if (shelf.busy) {
        OutlinedButton({ shelf.cancel() }) { Text(stringResource(R.string.cancel)) }
    } else {
        if (canDownload) {
            Hint(stringResource(R.string.audio_notice))
            val scopes =
                if (vm.reader == null) listOf(2)
                else if (e.isQuran) listOf(0, 2) else listOf(0, 1, 2)
            val names = listOf(R.string.chapter_scope, R.string.book_scope, R.string.edition_scope)
            Chips(scopes.map { stringResource(names[it]) }, scopes.indexOf(scope)) {
                scope = scopes[it]
            }
            val tracks =
                remember(e.id, source, vm.books, vm.reader?.book?.id, vm.reader?.chapter, scope) {
                    vm.audioTracks(scope)
                }
            val stored by
                produceState<Int?>(null, tracks, shelf.count) {
                    value =
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                            tracks.count { shelf.resolve(it.url) != null }
                        }
                }
            stored?.let { Hint(stringResource(R.string.files_here, it, tracks.size)) }
            Button(
                { vm.downloadAudio(scope) },
                Modifier.fillMaxWidth(),
                enabled = tracks.isNotEmpty() && stored != tracks.size,
            ) {
                Text(stringResource(R.string.save_audio))
            }
            if ((stored ?: 0) > 0)
                TextButton({ confirmation = 1 }) { Text(stringResource(R.string.remove_audio)) }
        } else Hint(stringResource(R.string.audio_device_hint))
        if (shelf.count > 0)
            TextButton({ confirmation = 2 }) { Text(stringResource(R.string.remove_all_audio)) }
    }
    if (confirmation > 0)
        ConfirmAction(
            stringResource(
                if (confirmation == 2) R.string.remove_all_audio else R.string.remove_audio
            ),
            { confirmation = 0 },
        ) {
            vm.downloadAudio(scope, true, confirmation == 2)
            confirmation = 0
        }
}

@Composable
internal fun ConfirmAction(text: String, cancel: () -> Unit, yes: () -> Unit) {
    AlertDialog(
        onDismissRequest = cancel,
        title = { Text(text) },
        confirmButton = { TextButton(yes) { Text(stringResource(R.string.confirm_hb)) } },
        dismissButton = { TextButton(cancel) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
internal fun ContinueListening(vm: BibleViewModel, position: Listening) {
    val p = position.ref
    OptionRow(
        stringResource(R.string.listen_resume),
        icon = Icons.Default.PlayCircle,
        tip =
            vm.reference(p.book, p.chapter, p.verse) +
                " · " +
                stringResource(AudioPlaybackMode.fromId(position.source).label()),
    ) {
        vm.continueListening()
    }
}

@Composable
private fun PlanPanel(vm: BibleViewModel, e: Edition, close: () -> Unit) {
    val t = vm.tools
    val plan = t.plan(e.code)
    val today = LocalDate.now().toEpochDay()
    if (plan == null) {
        var which by remember { mutableIntStateOf(0) }
        var days by remember { mutableStateOf("30") }
        var book by remember { mutableStateOf<Book?>(null) }
        var menu by remember { mutableStateOf(false) }
        val choices = listOf(R.string.daily, R.string.year, R.string.custom_days)
        val visible =
            choices.indices.filter { it != 1 || vm.books.sumOf { b -> b.chapters } >= 365 }
        Chips(visible.map { stringResource(choices[it]) }, visible.indexOf(which)) {
            which = visible[it]
        }
        if (which == 2) {
            OutlinedTextField(
                days,
                { days = it.filter(Char::isDigit).take(4) },
                label = { Text(stringResource(R.string.custom_days)) },
                singleLine = true,
            )
            Box {
                TextButton({ menu = true }) {
                    Text(book?.let(vm::bookName) ?: stringResource(R.string.edition_scope))
                    Icon(Icons.Default.ArrowDropDown, null)
                }
                DropdownMenu(menu, { menu = false }, modifier = Modifier.heightIn(max = 320.dp)) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.edition_scope)) },
                        onClick = {
                            book = null
                            menu = false
                        },
                    )
                    vm.books
                        .filter { it.chapters > 0 }
                        .forEach { b ->
                            DropdownMenuItem(
                                text = { Text(vm.bookName(b)) },
                                onClick = {
                                    book = b
                                    days =
                                        (days.toIntOrNull() ?: 30)
                                            .coerceIn(1, b.chapters)
                                            .toString()
                                    menu = false
                                },
                            )
                        }
                }
            }
        }
        val total =
            if (which == 2 && book != null) book!!.chapters else vm.books.sumOf { it.chapters }
        val duration =
            when (which) {
                0 -> total
                1 -> 365
                else -> days.toIntOrNull() ?: 0
            }
        Hint(e.displayName + " · " + stringResource(R.string.plan_summary, total, duration))
        Button(
            { t.plan(e.code, Plan(today, duration, if (which == 2) book?.id ?: 0 else 0)) },
            enabled = duration in 1..total,
        ) {
            Text(stringResource(R.string.begin_plan))
        }
    } else {
        val all = plan.list(vm.books)
        val read = t.read(e.code)
        val progress = all.count { it.id in read }
        val day = plan.day(all.size, today)
        Text(
            stringResource(R.string.day_num, day + 1, plan.days) +
                " · " +
                progress +
                " / " +
                all.size
        )
        LinearProgressIndicator(
            progress = { progress.toFloat() / all.size.coerceAtLeast(1) },
            modifier = Modifier.fillMaxWidth(),
        )
        val targets = plan.targets(all, today)
        val current = vm.reader?.let { Passage(it.book.id, it.chapter) }?.takeIf { it in all }
        val missing = all.firstOrNull { it.id !in read }
        (targets + listOfNotNull(current, missing)).distinct().forEach { p ->
            if (p == missing && p !in targets) Caption(stringResource(R.string.plan_catchup))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(p.id in read, { t.check(e.code, p) })
                TextButton({
                    close()
                    vm.openChapter(p.book, p.chapter)
                }) {
                    Text(vm.reference(p.book, p.chapter, 1).substringBeforeLast(":"))
                }
            }
        }
        var reset by remember { mutableStateOf(false) }
        TextButton({ reset = true }) { Text(stringResource(R.string.plan_reset)) }
        if (reset)
            ConfirmAction(stringResource(R.string.plan_reset), { reset = false }) {
                t.plan(e.code, null)
            }
    }
}

@Composable
internal fun JumpSuggestion(vm: BibleViewModel) {
    val ctx = LocalContext.current
    val books = vm.books
    val names = remember(books, vm.activeEdition) { books.associate { it.id to vm.bookName(it) } }
    val p = remember(vm.query, names) { parsePassage(vm.query, books, names) } ?: return
    FilledTonalButton(
        { vm.jump(p) { Toast.makeText(ctx, R.string.not_found, Toast.LENGTH_SHORT).show() } },
        Modifier.padding(horizontal = 14.dp).fillMaxWidth(),
    ) {
        Text(
            stringResource(R.string.go_reference) + " · " + vm.reference(p.book, p.chapter, p.verse)
        )
    }
}

@Composable
internal fun comparisonText(ui: ReaderUi, value: Verse?): String? {
    if (ui.comparison == null || ui.secondary == null) return null
    return value?.text?.takeIf { it.isNotBlank() } ?: stringResource(R.string.no_match)
}

@Composable
internal fun ComparisonBar(vm: BibleViewModel, ui: ReaderUi, other: Edition) {
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.fillMaxWidth()
            .background(colors.surfaceVariant)
            .padding(start = 15.dp, end = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            Icons.AutoMirrored.Filled.CompareArrows,
            null,
            tint = colors.tertiary,
            modifier = Modifier.size(18.dp),
        )
        Text(
            ui.edition.languageBadge + "  /  " + other.languageBadge,
            Modifier.weight(1f).padding(horizontal = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = colors.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        IconButton({ vm.setCompare(null) }, modifier = Modifier.size(42.dp)) {
            Icon(
                Icons.Default.Close,
                stringResource(R.string.parallel_off),
                modifier = Modifier.size(19.dp),
            )
        }
    }
}

@Composable
internal fun BackupPanel(vm: BibleViewModel) {
    val save =
        rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            uri?.let { vm.transfer(it, 0) }
        }
    val read =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { vm.transfer(it, 1) }
        }
    val sync =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            uri?.let { vm.transfer(it, 2) }
        }
    Hint(stringResource(R.string.backup_desc))
    if (vm.transferBusy) LinearProgressIndicator(Modifier.fillMaxWidth())
    else {
        vm.transferResult?.let { Caption(stringResource(it)) }
        OptionRow(stringResource(R.string.backup_out), icon = Icons.Default.UploadFile) {
            save.launch("HolyBooks-" + LocalDate.now() + ".json")
        }
        OptionRow(stringResource(R.string.backup_in), icon = Icons.Default.FileOpen) {
            read.launch(arrayOf("application/json", "text/*", "application/octet-stream"))
        }
        HorizontalDivider()
        Hint(stringResource(R.string.sync_desc))
        OptionRow(stringResource(R.string.sync_file), icon = Icons.Default.Sync) {
            sync.launch(arrayOf("application/json", "application/octet-stream"))
        }
    }
}
