package com.kjvbible.reader.ui

import android.app.Application
import androidx.core.content.edit
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kjvbible.reader.R
import com.kjvbible.reader.data.BibleRepository
import com.kjvbible.reader.data.AudioShelf
import com.kjvbible.reader.data.clip
import com.kjvbible.reader.data.Book
import com.kjvbible.reader.data.Bookmark
import com.kjvbible.reader.data.ChapterRef
import com.kjvbible.reader.data.CuvAudioCatalog
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.data.SearchHit
import com.kjvbible.reader.data.LastRead
import com.kjvbible.reader.data.LibrarySetup
import com.kjvbible.reader.data.KjvAudioCatalog
import com.kjvbible.reader.data.OnlineChapter
import com.kjvbible.reader.data.PlaybackPlan
import com.kjvbible.reader.data.QuranAudioCatalog
import com.kjvbible.reader.data.QuranVoice
import com.kjvbible.reader.data.QuranVoicePacks
import com.kjvbible.reader.data.RemoteBibleCatalog
import com.kjvbible.reader.data.RemoteBibleVersion
import com.kjvbible.reader.data.Verse
import com.kjvbible.reader.data.WebAudioCatalog
import com.kjvbible.reader.data.EnglishBibleAudio
import com.kjvbible.reader.playback.SpeechMediaCommand
import com.kjvbible.reader.playback.SpeechMediaCommandBus
import com.kjvbible.reader.playback.SpeechMediaInfo
import com.kjvbible.reader.playback.SpeechPlaybackService
import com.kjvbible.reader.tts.OfflineSpeaker
import com.kjvbible.reader.tts.OnlineChapterSpeaker
import com.kjvbible.reader.tts.SpeechState
import com.kjvbible.reader.ui.theme.ReadingFont
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn

sealed interface Screen {
    data object Picker : Screen
    data object Home : Screen
    data class Chapters(val bookId: Int) : Screen
    data class Reader(val bookId: Int, val chapter: Int, val focusVerse: Int? = null) : Screen
}

data class ReaderUi(
    val edition: Edition,
    val book: Book,
    val chapter: Int,
    val primary: List<Verse>,
    val secondary: List<Verse>?,
    val bismillah: String?,
    val prev: ChapterRef?,
    val next: ChapterRef?,
    val bookmarked: Set<Int>,
    val comparison: Edition? = null,
)

data class ContinueReading(
    val editionId: Int,
    val bookId: Int,
    val chapter: Int,
    val verse: Int,
)

data class RemoteEditionDownload(
    val code: String,
    val downloadedBytes: Long = 0,
    val totalBytes: Long? = null,
    val importing: Boolean = false,
    val error: String? = null,
)

internal enum class AppBackAction { BACK, READ_TAB, OPEN_PICKER, STAY }
enum class NavigationMotion { FORWARD, BACK }

enum class AudioPlaybackMode(val id: String) {
    AUTO("auto"),
    ROCK("rock"),
    SHEPHERD("shepherd"),
    MUSIC("music"),
    KJV("kjv"),
    KJV_MUSIC("kjv_music"),
    WEB("web"),
    ASV("asv"),
    YLT("ylt"),
    GHAMDI("ghamdi"),
    ZH_SERENA(QuranVoice.ZH_SERENA.key),
    ZH_UNCLEFU(QuranVoice.ZH_UNCLEFU.key),
    EN_AIDEN(QuranVoice.EN_AIDEN.key),
    EN_RYAN(QuranVoice.EN_RYAN.key),
    EN_SERENA(QuranVoice.EN_SERENA.key),
    DEVICE("device"),
    ;

    companion object {
        fun fromId(value: String?): AudioPlaybackMode = entries.firstOrNull { it.id == value } ?: AUTO
    }
}

internal val recordedBibles = setOf("cuv", "kjv", "web", "asv", "ylt")

internal fun biblePlaybackMode(code: String, saved: String?, legacy: String): AudioPlaybackMode =
    when (code) {
        "asv", "ylt" -> if ((saved ?: legacy) == "device") AudioPlaybackMode.DEVICE
            else AudioPlaybackMode.fromId(code)
        else -> AudioPlaybackMode.fromId(saved ?: legacy)
    }

internal fun quranPlaybackMode(
    code: String,
    saved: String?,
    available: Set<QuranVoice> = emptySet(),
): AudioPlaybackMode = when (saved) {
    "ghamdi" -> AudioPlaybackMode.GHAMDI
    "device" -> AudioPlaybackMode.DEVICE
    else -> when {
        code == "quran_ar" -> AudioPlaybackMode.GHAMDI
        available.any { it.edition == code && it.key == saved } -> AudioPlaybackMode.fromId(saved)
        else -> AudioPlaybackMode.DEVICE
    }
}

internal fun appBackAction(canGoBack: Boolean, screen: Screen, tab: Int): AppBackAction = when {
    canGoBack -> AppBackAction.BACK
    screen == Screen.Home && tab != 0 -> AppBackAction.READ_TAB
    screen == Screen.Home -> AppBackAction.OPEN_PICKER
    else -> AppBackAction.STAY
}

class BibleViewModel(app: Application) : AndroidViewModel(app) {

    private enum class SpeechBackend { TTS, ONLINE }

    private val setup = MutableStateFlow<LibrarySetup?>(null)
    internal val librarySetup: StateFlow<LibrarySetup?> = setup
    private val repo = BibleRepository(app) { setup.value = it }
    private val application = app
    fun surahName(book: Book): String {
        val edition = activeEdition
        return when {
            edition?.code == "quran_literal_zh" -> application.resources.getStringArray(R.array.surah_names_literal_zh)
                .getOrElse(book.sort - 1) { book.nameZh ?: book.name }
            edition?.code == "quran_ds_en" || edition?.code == "quran_literal_en" -> application.resources.getStringArray(R.array.surah_names_english)
                .getOrElse(book.sort - 1) { book.name }
            edition?.language == "zh" -> application.resources.getStringArray(R.array.surah_names_chinese)
                .getOrElse(book.sort - 1) { book.nameZh ?: book.name }
            else -> book.displayName(edition?.language ?: "en")
        }
    }

    fun bookName(book: Book): String = if (book.collectionId == 2) surahName(book) else book.displayName(
        activeEdition?.language ?: "en",
    )
    internal val tools = ReaderTools(app)
    val speaker = OfflineSpeaker(app)
    internal val shelf = AudioShelf(app)
    private val onlineSpeaker = OnlineChapterSpeaker(shelf) { handleOnlineAudioFailure() }
    private val speechBackend = MutableStateFlow(SpeechBackend.TTS)
    val speechState: StateFlow<SpeechState> = combine(
        speaker.state,
        onlineSpeaker.state,
        speechBackend,
    ) { offline, online, backend ->
        if (backend == SpeechBackend.ONLINE) online else offline
    }.stateIn(viewModelScope, SharingStarted.Eagerly, SpeechState())
    private val cuvAudioCatalog = CuvAudioCatalog(app)
    private val kjvAudioCatalog = KjvAudioCatalog(app)
    private val webAudioCatalog = WebAudioCatalog(app)
    private val playbackPlan = PlaybackPlan(cuvAudioCatalog, kjvAudioCatalog, webAudioCatalog, EnglishBibleAudio(app))
    private val quranAudioCatalog by lazy { QuranAudioCatalog(app) }
    private val voicePacks = QuranVoicePacks(app)
    private val recordings = androidx.compose.runtime.mutableStateMapOf<QuranVoice, List<OnlineChapter>>()
    internal val availableVoices: Set<QuranVoice> get() = recordings.keys
    private val checking = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    internal fun checkingVoices(code: String?) = checking[code] == true

    private val autoChecked = mutableSetOf<String>()

    internal fun preloadVoices(code: String) {
        val checkNetwork = tools.discovery && autoChecked.add(code)
        loadVoices(code, online = checkNetwork, notify = false)
    }

    internal fun loadVoices(code: String, online: Boolean, notify: Boolean = true) {
        val missing = QuranVoice.entries.filter { it.edition == code && it !in recordings }
        if (missing.isEmpty() || checkingVoices(code)) return
        if (online) checking[code] = true
        viewModelScope.launch {
            try {
                missing
                    .map { voice ->
                        async {
                            val chapters = voicePacks.load(voice, allowNetwork = online)
                            if (chapters.isNotEmpty()) recordings[voice] = chapters
                        }
                    }
                    .awaitAll()
                if (
                    notify &&
                        online &&
                        activeEdition?.code == code &&
                        missing.none { it in recordings }
                ) {
                    audioNoticeRes = R.string.audio_no_new_voices
                }
            } finally {
                if (online) checking.remove(code)
            }
        }
    }

    val remoteCatalog = RemoteBibleCatalog(app)
    var remoteDownload by mutableStateOf<RemoteEditionDownload?>(null)
        private set
    var lastInstalledEditionCode by mutableStateOf<String?>(null)
        private set
    private val bibleModes = androidx.compose.runtime.mutableStateMapOf<String, AudioPlaybackMode>()
    private val quranModes = androidx.compose.runtime.mutableStateMapOf<String, AudioPlaybackMode>()
    val audioMode: AudioPlaybackMode
        get() {
            val edition = activeEdition ?: return AudioPlaybackMode.AUTO
            if (!edition.isQuran) return bibleModes[edition.code] ?:
                biblePlaybackMode(edition.code, tools.preferences.getString("voice.${edition.code}", null), repo.audioMode)
            return quranModes[edition.code] ?: quranPlaybackMode(
                edition.code, repo.quranAudioMode(edition.code), availableVoices,
            )
        }
    var audioNoticeRes by mutableStateOf<Int?>(null)
        private set
    var speechFollowEnabled by mutableStateOf(true)
        private set

    var ready by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    var editions by mutableStateOf<List<Edition>>(emptyList())
        private set
    var hiddenEditionCodes by mutableStateOf(repo.hiddenEditionCodes)
        private set
    val visibleEditions: List<Edition>
        get() = editions.filterNot { it.code in hiddenEditionCodes }
    var activeEdition by mutableStateOf<Edition?>(null)
        private set
    // A saved choice highlights the shelf without opening a book or changing the launch language.
    private val lastEditionId = repo.editionId
    val selectedEditionId: Int get() = activeEdition?.id ?: lastEditionId

    var allBooks by mutableStateOf<List<Book>>(emptyList())
        private set
    private var editionBooks by mutableStateOf<List<Book>>(emptyList())
    val books: List<Book>
        get() = editionBooks.ifEmpty { allBooks.filter { it.collectionId == activeEdition?.collectionId } }

    var screen by mutableStateOf<Screen>(Screen.Picker)
        private set
    private var backStack by mutableStateOf<List<Screen>>(emptyList())
    private var forwardStack by mutableStateOf<List<Screen>>(emptyList())
    val canGoBack: Boolean get() = backStack.isNotEmpty()
    val canGoForward: Boolean get() = forwardStack.isNotEmpty()
    var navigationMotion by mutableStateOf(NavigationMotion.FORWARD)
        private set

    /** 0 = Read, 1 = Search, 2 = Bookmarks */
    var tab by mutableIntStateOf(0)

    var reader by mutableStateOf<ReaderUi?>(null)
        private set
    var readerRequestVersion by mutableIntStateOf(0)
        private set
    var bookmarks by mutableStateOf<List<Bookmark>>(emptyList())
        private set

    private val darkThemeState = mutableStateOf(repo.darkTheme)
    val darkTheme: Boolean? by darkThemeState
    var fontSize by mutableIntStateOf(repo.fontSize)
        private set
    var readingFont by mutableStateOf(ReadingFont.fromId(repo.fontFamily))
        private set

    var query by mutableStateOf("")
        private set
    private val hits = androidx.compose.runtime.mutableStateListOf<SearchHit>()
    val results: List<SearchHit> get() = hits
    var searching by mutableStateOf(false)
        private set
    var searchTotalKnown by mutableStateOf(false)
        private set
    var loadingMore by mutableStateOf(false)
        private set
    var searchFailed by mutableStateOf(false)
        private set
    var searchBookId by mutableStateOf<Int?>(null)
        private set
    var searchChapter by mutableStateOf<Int?>(null)
        private set
    var continueReading by mutableStateOf<ContinueReading?>(null)
        private set

    private var searchJob: Job? = null
    private var loadToken = 0
    private var searchGeneration = 0
    private var speechLoadGeneration = 0
    private var mediaServiceStarted = false
    private var mediaTransition = false
    private var mediaTransitionJob: Job? = null


    private var timer: Job? = null
    internal var sleepMinutes by mutableIntStateOf(0)
        private set

    private var finalChapter: Pair<Int, Int>? = null
    private var studyQueue = false
    private var failover: (() -> Unit)? = null
    private var pendingResume: Listening? = null

    private fun stopAtBoundary(book: Int, chapter: Int): Boolean {
        if (sleepMinutes != -1) return false
        val end = finalChapter
        if (end == null || end == (book to chapter)) return false
        sleep(0)
        return true
    }

    internal fun sleep(minutes: Int) {
        timer?.cancel()
        sleepMinutes = minutes
        val state = speechState.value
        finalChapter =
            if (minutes == -1) {
                val b = state.bookId ?: reader?.book?.id
                val c = state.chapter ?: reader?.chapter
                if (b != null && c != null) b to c else null
            } else null
        if (minutes > 0)
            timer =
                viewModelScope.launch {
                    val end = android.os.SystemClock.elapsedRealtime() + minutes * 60_000L
                    while (true) {
                        val left = end - android.os.SystemClock.elapsedRealtime()
                        if (left <= 0) break
                        sleepMinutes = ((left + 59999) / 60000).toInt()
                        delay(minOf(10000L, left))
                    }
                    sleepMinutes = 0
                    stopSpeech()
                }
    }

    internal fun speed(rate: Float) {
        tools.playbackRate(rate)
        onlineSpeaker.playbackRate(rate)
        speaker.playbackRate(rate)
    }

    private fun rememberSpeech(state: SpeechState) {
        if (!state.playing && !state.paused) return
        val e = activeEdition ?: return
        val book = state.bookId ?: return
        val ch = state.chapter ?: return
        val ref = Passage(book, ch, state.verse ?: 1)
        val offset = if (state.remote && !studyQueue) onlineSpeaker.offset() else null
        tools.save(
            e,
            Listening(
                ref,
                audioMode.id,
                offset?.second ?: 0,
                offset?.first.orEmpty(),
                e.contentRevision,
            ),
        )
    }

    internal fun continueListening() {
        val e = activeEdition ?: return
        val saved = tools.listening(e) ?: return
        if (books.none { it.id == saved.ref.book && saved.ref.chapter in 1..it.chapters }) return
        openChapter(saved.ref.book, saved.ref.chapter, saved.ref.verse)
        pendingResume = saved
    }

    internal fun setCompare(other: Edition?) {
        val e = activeEdition ?: return
        if (other != null && (other.id == e.id || e.collectionId != other.collectionId)) return
        tools.compare(e, other)
        val current = reader ?: return
        if (current.edition.id != e.id || current.comparison?.id == other?.id) return
        reader = current.copy(secondary = null, comparison = other)
        if (other != null)
            viewModelScope.launch {
                if (other.isQuran) preloadVoices(other.code)
                val rows = repo.chapter(other.primaryVersionId, current.book.id, current.chapter)
                val now = reader ?: return@launch
                if (
                    now.edition.id == e.id &&
                        now.book.id == current.book.id &&
                        now.chapter == current.chapter &&
                        now.comparison?.id == other.id
                )
                    reader = now.copy(secondary = rows)
            }
    }

    internal fun jump(p: Passage, beforeOpen: () -> Unit = {}, missing: () -> Unit) {
        val e = activeEdition ?: return
        viewModelScope.launch {
            val exists =
                repo.chapter(e.primaryVersionId, p.book, p.chapter).any {
                    it.verse == p.verse && it.text.isNotBlank()
                }
            if (activeEdition?.id != e.id) return@launch
            if (exists) {
                beforeOpen()
                openChapter(p.book, p.chapter, p.verse)
            } else missing()
        }
    }

    internal fun sourceFor(e: Edition): String? {
        val mode =
            if (e.id == activeEdition?.id) audioMode
            else if (e.isQuran)
                quranPlaybackMode(e.code, repo.quranAudioMode(e.code), availableVoices)
            else
                biblePlaybackMode(e.code, tools.preferences.getString("voice." + e.code, null), repo.audioMode)
        if (mode == AudioPlaybackMode.DEVICE) return null
        return when (e.code) {
            "kjv" -> if (mode == AudioPlaybackMode.KJV_MUSIC) "kjv_music" else "kjv"
            "web", "asv", "ylt" -> e.code
            "cuv" -> cuvAudioCatalog.sourceKey(mode.id)
            else -> if (e.isQuran) mode.id else null
        }
    }

    private fun tracks(
        e: Edition,
        source: String,
        book: Int,
        chapter: Int,
        verse: Int? = null,
    ): List<OnlineChapter> {
        return when {
            !e.isQuran -> playbackPlan.chapters(source, book, chapter, verse)
            source == "ghamdi" -> quranAudioCatalog.chapters(book)
            else ->
                recordings.entries
                    .firstOrNull { it.key.key == source && it.key.edition == e.code }
                    ?.value
                    .orEmpty()
                    .dropWhile { it.bookId != book }
        }
    }

    internal fun downloadAudio(scope: Int, remove: Boolean = false, clear: Boolean = false) {
        if (clear) {
            shelf.change(viewModelScope, emptyList(), clear = true)
            return
        }
        val audio = audioTracks(scope)
        if (audio.isNotEmpty()) shelf.change(viewModelScope, audio, remove)
    }

    internal fun audioTracks(scope: Int): List<OnlineChapter> {
        val e = activeEdition ?: return emptyList()
        val source = sourceFor(e) ?: return emptyList()
        val b = if (scope == 2) books.firstOrNull()?.id else reader?.book?.id
        val c = if (scope == 0) reader?.chapter ?: return emptyList() else 1
        val items =
            tracks(e, source, b ?: return emptyList(), c).takeWhile {
                scope == 2 || (it.bookId == b && (scope == 1 || it.chapter == c))
            }
        return items.filter { it.deviceVerses == null && it.url.isNotBlank() }.distinctBy { it.url }
    }

    private fun beginPractice(e: Edition, book: Int, ch: Int, start: Int = 1): Boolean {
        val other = tools.companion(e, editions)
        if ((other == null || tools.order(e) == 0) && tools.repeat(e) == 1) return false
        stopSpeech()
        studyQueue = true
        val gen = speechLoadGeneration
        practiceChapter(e, book, ch, start, gen)
        return true
    }

    private fun practiceChapter(e: Edition, book: Int, ch: Int, start: Int, gen: Int) {
        if (gen != speechLoadGeneration) return
        if (stopAtBoundary(book, ch)) {
            stopSpeech()
            return
        }
        holdMediaServiceDuringTransition()
        viewModelScope.launch {
            val primary = repo.chapter(e.primaryVersionId, book, ch).filter { it.verse >= start }
            val other = tools.companion(e, editions)
            val secondary =
                other
                    ?.let { repo.chapter(it.primaryVersionId, book, ch).associateBy { it.verse } }
                    .orEmpty()
            if (gen != speechLoadGeneration) return@launch
            val tracksByEdition = mutableMapOf<Int, List<OnlineChapter>>()
            var index = 0
            var step = 0
            var otherUnavailable = false
            val queue = ArrayDeque<Pair<Edition, Verse>>()
            fun next() {
                if (gen != speechLoadGeneration) return
                failover = null
                // Closing the panel must also discard the other voice queued for this verse.
                val enabled =
                    tools.companion(e, editions)?.id.takeIf {
                        tools.order(e) != 0 && !otherUnavailable
                    }
                queue.removeAll { it.first.id != e.id && it.first.id != enabled }
                while (queue.isEmpty() && index < primary.size) {
                    val verse = primary[index++]
                    val companion = other?.takeIf { enabled == it.id }
                    queue.addAll(
                        practiceSteps(
                            e,
                            verse,
                            companion,
                            secondary[verse.verse],
                            tools.order(e),
                            tools.repeat(e),
                        )
                    )
                }
                if (queue.isEmpty()) {
                    val target = neighbor(book, ch, 1)
                    if (target == null) {
                        stopSpeech()
                        if (sleepMinutes == -1) sleep(0)
                    } else practiceChapter(e, target.bookId, target.chapter, 1, gen)
                    return
                }
                val (edition, verse) = queue.removeFirst()
                val currentStep = ++step
                val source =
                    sourceFor(edition)?.takeUnless {
                        it == "ghamdi" &&
                            edition.code != "quran_ar" &&
                            tools.order(e) != 0 &&
                            other != null
                    }
                val segment =
                    source?.let {
                        tracksByEdition
                            .getOrPut(edition.id) {
                                tracks(edition, it, book, ch).takeWhile { item ->
                                    item.bookId == book && item.chapter == ch
                                }
                            }
                            .firstNotNullOfOrNull { item -> item.clip(verse.verse) }
                    }
                fun advance() {
                    viewModelScope.launch {
                        kotlinx.coroutines.yield()
                        if (gen == speechLoadGeneration && currentStep == step) next()
                    }
                }
                fun offline() {
                    if (gen != speechLoadGeneration) return
                    failover = null
                    onlineSpeaker.stop()
                    speechBackend.value = SpeechBackend.TTS
                    speaker.speakSupplement(listOf(verse), edition.ttsLanguage) { success ->
                        if (gen == speechLoadGeneration) {
                            if (success) advance()
                            else {
                                audioNoticeRes = R.string.speech_language_missing
                                if (edition.id != e.id) {
                                    otherUnavailable = true
                                    advance()
                                } else stopSpeech()
                            }
                        }
                    }
                }
                if (segment == null) offline()
                else {
                    speechBackend.value = SpeechBackend.ONLINE
                    failover = {
                        audioNoticeRes = R.string.online_audio_fallback
                        offline()
                    }
                    onlineSpeaker.play(listOf(segment), source, verse.verse, ::advance)
                }
            }
            next()
        }
    }

    init {
        onlineSpeaker.onBoundary = ::stopAtBoundary
        speaker.onBoundary = ::stopAtBoundary
        onlineSpeaker.playbackRate(tools.speed)
        speaker.playbackRate(tools.speed)
        viewModelScope.launch {
            while(true) { delay(5_000); if(speechState.value.playing) rememberSpeech(speechState.value) }
        }
        loadLibrary()
        viewModelScope.launch {
            speechState.collect(::syncSpeechMedia)
        }
        viewModelScope.launch {
            SpeechMediaCommandBus.commands.collect(::handleSpeechMediaCommand)
        }
    }

    internal fun retryLibrary() {
        if (!ready && error != null) loadLibrary()
    }

    private fun loadLibrary() {
        error = null
        viewModelScope.launch {
            try {
                // Load offline indexes before exposing the voice menu on a clean install.
                recordings.putAll(voicePacks.bundled())
                editions = repo.editions()
                hiddenEditionCodes = normalizedHiddenEditionCodes(
                    editions = editions,
                    hiddenCodes = hiddenEditionCodes,
                    activeEditionId = selectedEditionId,
                )
                repo.hiddenEditionCodes = hiddenEditionCodes
                allBooks = repo.books()
                bookmarks = repo.bookmarks()
                ready = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (t: Exception) {
                error = t.message ?: t.javaClass.simpleName
            } finally {
                setup.value = null
            }
        }
    }

    // ------------------------------------------------------------ editions

    fun editionFor(id: Int): Edition? = editions.firstOrNull { it.id == id }

    fun canHideEdition(edition: Edition): Boolean =
        canHideEdition(
            edition = edition,
            activeEditionId = selectedEditionId,
            visibleCount = visibleEditions.count(),
        )

    fun setEditionVisible(edition: Edition, visible: Boolean) {
        if (!visible && !canHideEdition(edition)) return
        hiddenEditionCodes = updatedHiddenEditionCodes(
            hiddenCodes = hiddenEditionCodes,
            editionCode = edition.code,
            visible = visible,
        )
        repo.hiddenEditionCodes = hiddenEditionCodes
    }

    fun showAllEditions() {
        hiddenEditionCodes = emptySet()
        repo.hiddenEditionCodes = emptySet()
    }

    fun openPicker() {
        if (screen != Screen.Picker) backTo(Screen.Picker)
    }

    fun selectEdition(edition: Edition) {
        stopSpeech()
        loadToken++
        setEditionVisible(edition, true)
        repo.editionId = edition.id
        activeEdition = edition
        if (edition.isQuran) preloadVoices(edition.code)
        editionBooks = if (edition.primaryVersionId < 1_000) {
            allBooks.filter { it.collectionId == edition.collectionId }
        } else {
            emptyList()
        }
        reader = null
        resetSearch(clearQuery = true)
        tab = 0
        // Choosing an edition is not the root of reader navigation: back from
        // Home returns to the edition picker before it can leave the app.
        backStack = listOf(Screen.Picker)
        forwardStack = emptyList()
        navigationMotion = NavigationMotion.FORWARD
        screen = Screen.Home
        viewModelScope.launch {
            if (edition.primaryVersionId >= 1_000) {
                val loaded = repo.booksForEdition(edition)
                if (activeEdition?.id == edition.id) editionBooks = loaded
            }
            continueReading = resolveContinueReading(edition)
        }
    }

    fun downloadRemoteEdition(remote: RemoteBibleVersion) {
        if (editions.any { it.code == remote.code }) return
        if (remoteDownload?.let { it.error == null } == true) return
        remoteDownload = RemoteEditionDownload(remote.code)
        viewModelScope.launch {
            try {
                val edition = repo.installRemoteEdition(remote, remoteCatalog.commit) { downloaded, total ->
                    remoteDownload = if (downloaded < 0) {
                        RemoteEditionDownload(remote.code, importing = true)
                    } else {
                        RemoteEditionDownload(remote.code, downloaded, total)
                    }
                }
                editions = repo.editions()
                setEditionVisible(edition, true)
                lastInstalledEditionCode = edition.code
                remoteDownload = null
            } catch (c: CancellationException) {
                remoteDownload = null
                throw c
            } catch (t: Throwable) {
                remoteDownload = RemoteEditionDownload(
                    code = remote.code,
                    error = t.message ?: t.javaClass.simpleName,
                )
            }
        }
    }

    // ------------------------------------------------------------ navigation

    fun openBook(bookId: Int) {
        val book = books.firstOrNull { it.id == bookId } ?: return
        if (book.collectionId == 2 || book.chapters <= 1) {
            openChapter(bookId, 1)
        } else {
            navigate(Screen.Chapters(bookId))
        }
    }

    fun openChapter(bookId: Int, chapter: Int, focusVerse: Int? = null) {
        stopSpeech()
        pauseSearch()
        readerRequestVersion++
        navigate(Screen.Reader(bookId, chapter, focusVerse))
    }

    fun openBookmark(bookmark: Bookmark) {
        stopSpeech()
        val edition = bookmark.editionCode?.let { code -> editions.firstOrNull { it.code == code } } ?: return
        if (activeEdition?.id != edition.id) {
            setEditionVisible(edition, true)
            repo.editionId = edition.id
            activeEdition = edition
            editionBooks = emptyList()
            reader = null
            resetSearch(clearQuery = true)
            viewModelScope.launch {
                val loaded = repo.booksForEdition(edition)
                if (activeEdition?.id == edition.id) editionBooks = loaded
                continueReading = resolveContinueReading(edition)
            }
        }
        openChapter(bookmark.bookId, bookmark.chapter, bookmark.verse)
    }

    fun openCurrentVerse(bookId: Int, chapter: Int, verse: Int) {
        val book = allBooks.firstOrNull { it.id == bookId } ?: return
        val current = activeEdition
        if (current?.collectionId != book.collectionId) {
            val preferredCode = if (book.collectionId == 2) "quran_literal_zh" else current?.code ?: "kjv"
            val target = editions.firstOrNull { it.code == preferredCode && it.collectionId == book.collectionId }
                ?: editions.firstOrNull { it.collectionId == book.collectionId }
                ?: return
            stopSpeech()
            setEditionVisible(target, true)
            repo.editionId = target.id
            activeEdition = target
            editionBooks = emptyList()
            reader = null
            resetSearch(clearQuery = true)
            viewModelScope.launch {
                val loaded = repo.booksForEdition(target)
                if (activeEdition?.id == target.id) editionBooks = loaded
                continueReading = resolveContinueReading(target)
            }
        }
        openChapter(bookId, chapter, verse)
    }

    fun replaceChapter(
        bookId: Int,
        chapter: Int,
        motion: NavigationMotion = NavigationMotion.FORWARD,
    ) {
        val continueSpeaking = speechState.value.isActive()
        stopSpeech()
        forwardStack = emptyList()
        navigationMotion = motion
        readerRequestVersion++
        reader = null
        screen = Screen.Reader(bookId, chapter)
        if (continueSpeaking) {
            holdMediaServiceDuringTransition()
            startChapterSpeech(bookId, chapter)
        }
    }

    private fun navigate(next: Screen) {
        backStack = backStack + screen
        forwardStack = emptyList()
        navigationMotion = NavigationMotion.FORWARD
        screen = next
    }

    fun back() {
        backStack.lastOrNull()?.let(::backTo)
    }

    private fun backTo(previous: Screen) {
        if (previous == Screen.Picker || (screen == Screen.Home && tab == 1)) pauseSearch()
        stopSpeech()
        loadToken++
        reader = null
        forwardStack = forwardStack + screen
        // Change version and system Back both return to the same library root.
        backStack = if (previous == Screen.Picker) emptyList() else backStack.dropLast(1)
        navigationMotion = NavigationMotion.BACK
        if (previous is Screen.Reader) readerRequestVersion++
        screen = previous
    }

    fun forward() {
        val next = forwardStack.lastOrNull() ?: return
        if (screen == Screen.Home && tab == 1) pauseSearch()
        stopSpeech()
        loadToken++
        reader = null
        backStack = backStack + screen
        forwardStack = forwardStack.dropLast(1)
        navigationMotion = NavigationMotion.FORWARD
        if (next is Screen.Reader) readerRequestVersion++
        screen = next
    }

    // ---------------------------------------------------------------- reader

    fun loadChapter(bookId: Int, chapter: Int) {
        val edition = activeEdition ?: return
        if (edition.isQuran) {
            preloadVoices(edition.code)
            tools.companion(edition,editions)?.let { preloadVoices(it.code) }
        }
        val token = ++loadToken
        reader = null
        error = null
        viewModelScope.launch {
            try {
                val book = books.firstOrNull { it.id == bookId } ?: return@launch
                val primary = repo.chapter(edition.primaryVersionId, bookId, chapter)
                val bismillah = if (edition.primaryVersionId == 6) repo.bismillah(bookId) else null
                val marked = repo.bookmarkIds(edition.code, bookId, chapter)
                var compare: Edition?
                var secondary: List<Verse>?
                do {
                    compare = tools.companion(edition, editions)
                    secondary = compare?.let { repo.chapter(it.primaryVersionId, bookId, chapter) }
                } while (token == loadToken && compare != tools.companion(edition, editions))
                if (token != loadToken) return@launch
                reader = ReaderUi(
                    edition = edition,
                    book = book,
                    chapter = chapter,
                    primary = primary,
                    secondary = secondary,
                    comparison = compare,
                    bismillah = bismillah,
                    prev = neighbor(bookId, chapter, -1),
                    next = neighbor(bookId, chapter, 1),
                    bookmarked = marked,
                )
                val pos=pendingResume
                if (pos!=null && pos.ref.book==bookId && pos.ref.chapter==chapter) {
                    pendingResume=null
                    if(edition.isQuran) {
                        val voice=QuranVoice.entries.find { it.key==pos.source && it.edition==edition.code }
                        if(voice!=null && voice !in recordings) {
                            val rows=voicePacks.load(voice,false)
                            if(rows.isNotEmpty()) recordings[voice]=rows
                        }
                    }
                    if (token!=loadToken) return@launch
                    if(!beginPractice(edition,bookId,chapter,pos.ref.verse) &&
                        !(canUseOnlineAudio(edition) && startOnlineChapter(edition,bookId,chapter,pos.ref.verse,pos))) {
                        startOfflineChapter(edition,bookId,chapter,null,pos.ref.verse)
                    }
                }
            } catch (c: CancellationException) {
                throw c
            } catch (t: Throwable) {
                if (token == loadToken) error = t.message ?: t.javaClass.simpleName
            }
        }
    }

    private suspend fun resolveContinueReading(edition: Edition): ContinueReading? {
        val saved: LastRead = repo.lastRead(edition) ?: return null
        val availableBooks = repo.booksForEdition(edition)
        val book = availableBooks.firstOrNull {
            it.id == saved.bookId && it.collectionId == edition.collectionId && it.chapters > 0
        } ?: return null
        val effectiveChapter = saved.chapter.coerceIn(1, book.chapters.coerceAtLeast(1))
        if (saved.chapter !in 1..book.chapters.coerceAtLeast(1)) return null
        val verses = repo.chapter(edition.primaryVersionId, book.id, effectiveChapter)
        if (verses.isEmpty()) return null
        val actualVerse = resolveContinueVerse(verses, saved) ?: return null
        return ContinueReading(edition.id, book.id, effectiveChapter, actualVerse)
    }

    fun onVisibleVerseChanged(bookId: Int, chapter: Int, verse: Int) {
        val ui = reader ?: return
        if (ui.book.id != bookId || ui.chapter != chapter || ui.primary.none { it.verse == verse }) return
        repo.saveLastRead(ui.edition.code, bookId, chapter, verse)
        continueReading = ContinueReading(ui.edition.id, bookId, chapter, verse)
    }

    fun continueReading() {
        val target = continueReading ?: return
        if (activeEdition?.id != target.editionId) return
        openChapter(target.bookId, target.chapter, target.verse)
    }

    private fun neighbor(bookId: Int, chapter: Int, delta: Int): ChapterRef? {
        val edition = activeEdition ?: return null
        val list = books
        val index = list.indexOfFirst { it.id == bookId }
        if (index < 0) return null

        if (edition.isQuran) {
            val target = list.getOrNull(index + delta) ?: return null
            return ChapterRef(target.id, 1, bookName(target))
        }

        val adjacent = chapter + delta
        if (adjacent in 1..list[index].chapters) {
            val name = list[index].displayName(edition.language)
            return ChapterRef(bookId, adjacent, "$name $adjacent")
        }

        var i = index + delta
        while (i in list.indices) {
            val book = list[i]
            if (book.chapters > 0) {
                val target = if (delta > 0) 1 else book.chapters
                return ChapterRef(book.id, target, "${book.displayName(edition.language)} $target")
            }
            i += delta
        }
        return null
    }

    fun setDarkTheme(enabled: Boolean?) {
        darkThemeState.value = enabled
        repo.darkTheme = enabled
    }

    fun increaseFont() {
        fontSize = (fontSize + 1).coerceAtMost(30)
        repo.fontSize = fontSize
    }

    fun decreaseFont() {
        fontSize = (fontSize - 1).coerceAtLeast(13)
        repo.fontSize = fontSize
    }

    fun selectReadingFont(font: ReadingFont) {
        readingFont = font
        repo.fontFamily = font.id
    }

    fun reference(bookId: Int, chapter: Int, verse: Int): String {
        val book = books.firstOrNull { it.id == bookId } ?: allBooks.firstOrNull { it.id == bookId } ?: return "?"
        val name = bookName(book)
        return if (book.collectionId == 2) "$name ${book.sort}:$verse" else "$name $chapter:$verse"
    }

    fun referenceFor(bookmark: Bookmark): String {
        val edition = bookmark.editionCode?.let { code -> editions.firstOrNull { it.code == code } }
        val source = if (activeEdition?.id != null && activeEdition?.id == edition?.id) books else allBooks
        val book = source.firstOrNull { it.id == bookmark.bookId } ?: return "?"
        val name = when {
            edition?.code == "quran_literal_zh" -> application.resources.getStringArray(R.array.surah_names_literal_zh)
                .getOrElse(book.sort - 1) { book.nameZh ?: book.name }
            edition?.code == "quran_ds_en" || edition?.code == "quran_literal_en" -> application.resources.getStringArray(R.array.surah_names_english)
                .getOrElse(book.sort - 1) { book.name }
            edition?.language == "zh" && book.collectionId == 2 -> application.resources
                .getStringArray(R.array.surah_names_chinese).getOrElse(book.sort - 1) { book.nameZh ?: book.name }
            else -> book.displayName(edition?.language ?: "en")
        }
        return if (book.collectionId == 2) {
            "$name ${book.sort}:${bookmark.verse}"
        } else {
            "$name ${bookmark.chapter}:${bookmark.verse}"
        }
    }

    // ------------------------------------------------------------- bookmarks

    internal var transferBusy by mutableStateOf(false)
        private set

    internal var transferResult by mutableStateOf<Int?>(null)

    internal fun transfer(uri: android.net.Uri, kind: Int) {
        if (transferBusy || uri.scheme != "content") return
        transferBusy = true
        transferResult = null
        viewModelScope.launch {
            try {
                val resolver = application.contentResolver
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    fun write(data: ByteArray) {
                        val out = resolver.openOutputStream(uri, "wt") ?: error("Cannot write")
                        out.use { it.write(data) }
                    }
                    var old: ByteArray? = null
                    if (kind != 0) {
                        old =
                            resolver.openInputStream(uri)?.use {
                                com.kjvbible.reader.data.Archive.read(it)
                            } ?: error("Cannot read")
                        repo.importStudy(old, tools.preferences)
                    }
                    if (kind != 1) {
                        val data = repo.exportStudy(tools.preferences)
                        if (kind == 2 && old != null) {
                            val copy =
                                android.util.AtomicFile(
                                    java.io.File(application.noBackupFilesDir, "before-sync.json")
                                )
                            val dst = copy.startWrite()
                            try {
                                dst.write(old)
                                copy.finishWrite(dst)
                            } catch (e: Exception) {
                                copy.failWrite(dst)
                                throw e
                            }
                        }
                        try {
                            write(data)
                        } catch (e: Exception) {
                            if (old != null)
                                runCatching { write(old) }.exceptionOrNull()?.let(e::addSuppressed)
                            throw e
                        }
                    }
                }
                transferResult = R.string.backup_ok
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                transferResult = R.string.backup_error
            } finally {
                transferBusy = false
                tools.refresh()
                refreshBookmarks()
                reader?.let { cur ->
                    val ids = repo.bookmarkIds(cur.edition.code, cur.book.id, cur.chapter)
                    if (reader === cur) reader = cur.copy(bookmarked = ids)
                }
            }
        }
    }

    fun refreshBookmarks() {
        viewModelScope.launch { bookmarks = repo.bookmarks() }
    }

    fun bookmarkFor(bookId: Int, chapter: Int, verse: Int): Bookmark? {
        val editionCode = activeEdition?.code ?: return null
        return bookmarks.firstOrNull {
            it.editionCode == editionCode && it.bookId == bookId && it.chapter == chapter && it.verse == verse
        }
    }

    private suspend fun reloadAnnotations() {
        val saved = repo.bookmarks()
        bookmarks = saved
        reader = reader?.let { current ->
            val ids = saved.filter {
                it.bookmarked && it.editionCode == current.edition.code &&
                    it.bookId == current.book.id && it.chapter == current.chapter
            }.mapTo(mutableSetOf()) { it.verse }
            current.copy(bookmarked = ids)
        }
    }

    fun bookmarkSelection(verses: List<Verse>) {
        val ui = reader ?: return
        val missing = verses.filter { it.bookId == ui.book.id && it.chapter == ui.chapter && it.verse !in ui.bookmarked }
        if (missing.isEmpty()) return
        viewModelScope.launch {
            repo.addBookmarks(ui.edition, missing, ui.secondary?.associateBy { it.verse }.orEmpty())
            reloadAnnotations()
        }
    }

    fun toggleBookmark(verse: Verse) {
        val ui = reader ?: return
        viewModelScope.launch {
            repo.setBookmarked(
                edition = ui.edition,
                bookId = ui.book.id,
                chapter = ui.chapter,
                verse = verse.verse,
                text = verse.text,
                secondaryText = ui.secondary?.firstOrNull { it.verse == verse.verse }?.text,
                bookmarked = verse.verse !in ui.bookmarked,
            )
            reloadAnnotations()
        }
    }

    fun saveNote(verse: Verse, note: String?) {
        val ui = reader ?: return
        viewModelScope.launch {
            val secondary = ui.secondary?.firstOrNull { it.verse == verse.verse }?.text
            repo.saveNote(
                edition = ui.edition,
                bookId = ui.book.id,
                chapter = ui.chapter,
                verse = verse.verse,
                text = verse.text,
                secondaryText = secondary,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
            )
            reloadAnnotations()
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            repo.deleteBookmark(id)
            reloadAnnotations()
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repo.deleteNote(id)
            reloadAnnotations()
        }
    }

    // ---------------------------------------------------------------- search

    fun onQueryChange(value: String) {
        pauseSearch()
        query = value
        hits.clear()
        searchTotalKnown = false
        searchFailed = false
        startSearch(debounce = true)
    }

    private fun startSearch(debounce: Boolean) {
        val edition = activeEdition ?: return
        val value = query
        if (value.isBlank() || searchTotalKnown || searching || loadingMore) return
        val generation = searchGeneration
        val book = searchBookId
        val chapter = searchChapter
        searchFailed = false
        searching = hits.isEmpty()
        loadingMore = !searching
        searchJob = viewModelScope.launch {
            try {
                if (debounce) delay(180)
                // Both library stores sort on the same unique row ID used by afterId.
                // Publish one bounded page at a time; never queue a competing COUNT(*).
                while (generation == searchGeneration) {
                    val cursor = hits.lastOrNull()?.rowId
                    val limit = if (cursor == null) 16 else 150
                    val page = repo.searchHits(
                        edition.primaryVersionId, value, limit = limit, bookId = book,
                        chapter = chapter, afterId = cursor,
                    )
                    if (generation != searchGeneration || edition.id != activeEdition?.id ||
                        value != query || book != searchBookId || chapter != searchChapter
                    ) return@launch
                    if (page.isNotEmpty()) {
                        check(cursor == null || page.first().rowId > cursor)
                        hits.addAll(page)
                    }
                    searching = false
                    if (page.size < limit) {
                        searchTotalKnown = true
                        break
                    }
                    loadingMore = true
                    kotlinx.coroutines.yield()
                }
            } catch (c: CancellationException) {
                throw c
            } catch (e: Exception) {
                if (generation == searchGeneration) searchFailed = true
            } finally {
                if (generation == searchGeneration) {
                    searching = false
                    loadingMore = false
                }
            }
        }
    }

    private fun resetSearch(clearQuery: Boolean) {
        pauseSearch()
        if (clearQuery) query = ""
        hits.clear()
        searchTotalKnown = false
        searchFailed = false
        searchBookId = null
        searchChapter = null
    }

    fun pauseSearch() {
        searchGeneration++
        searchJob?.cancel()
        searching = false
        loadingMore = false
    }

    fun resumeSearchIfNeeded() {
        if (!searchFailed) startSearch(debounce = false)
    }

    fun retrySearch() = startSearch(debounce = false)

    fun setSearchScope(bookId: Int?, chapter: Int?) {
        val book = bookId?.let { id -> books.firstOrNull { it.id == id } }
        searchBookId = book?.id
        searchChapter = book?.let { validSearchChapter(it, chapter) }
        onQueryChange(query)
    }

    fun searchInBook(bookId: Int) = openSearchScope(bookId, chapter = null)

    fun searchInChapter(bookId: Int, chapter: Int) = openSearchScope(bookId, chapter)

    private fun openSearchScope(bookId: Int, chapter: Int?) {
        val book = books.firstOrNull { it.id == bookId } ?: return
        val origin = screen
        stopSpeech()
        loadToken++
        readerRequestVersion++
        reader = null
        if (origin != Screen.Home) backStack = backStack + origin
        forwardStack = emptyList()
        navigationMotion = NavigationMotion.FORWARD
        screen = Screen.Home
        tab = 1
        resetSearch(clearQuery = true)
        searchBookId = book.id
        searchChapter = validSearchChapter(book, chapter)
    }

    fun speakChapter() {
        val ui = reader ?: return
        val state = speechState.value
        if (state.loading) return
        if (state.playing && state.chapterMode) {
            if (speechBackend.value == SpeechBackend.ONLINE) onlineSpeaker.pause() else speaker.pause()
        } else if (state.paused && state.chapterMode) {
            if (speechBackend.value == SpeechBackend.ONLINE) onlineSpeaker.resume() else speaker.resume()
        } else if (beginPractice(ui.edition,ui.book.id,ui.chapter)) {
            return
        } else if (canUseOnlineAudio(ui)) {
            if (!startOnlineChapter(ui)) {
                startOfflineChapter(ui.edition, ui.book.id, ui.chapter, ui.bismillah)
            }
        } else {
            startOfflineChapter(ui.edition, ui.book.id, ui.chapter, ui.bismillah)
        }
    }

    internal fun canUseOnlineAudio(ui: ReaderUi): Boolean = canUseOnlineAudio(ui.edition)

    private fun canUseOnlineAudio(edition: Edition): Boolean =
        if (edition.isQuran) audioMode != AudioPlaybackMode.DEVICE
        else edition.code in recordedBibles && audioMode != AudioPlaybackMode.DEVICE

    /** Returns false when the selected verse has no reliable online timing. */
    private fun startOnlineChapter(ui: ReaderUi, startVerse: Int? = null): Boolean =
        startOnlineChapter(ui.edition, ui.book.id, ui.chapter, startVerse)

    private fun startOnlineChapter(
        edition: Edition,
        bookId: Int,
        chapter: Int,
        startVerse: Int? = null,
        resume: Listening? = null,
    ): Boolean {
        val source = sourceFor(edition) ?: return false
        val chapters = tracks(edition,source,bookId,chapter,startVerse)
        val first = chapters.firstOrNull() ?: return false
        if (first.bookId != bookId || first.chapter != chapter) return false
        if (startVerse != null && first.deviceVerses == null &&
            first.verseStartMs.getOrNull(startVerse - 1) == null
        ) return false
        stopSpeech()
        if(resume!=null && resume.source==audioMode.id && resume.url==first.url) onlineSpeaker.resumeAt(resume.ms)
        playQueue(edition, source, chapters, startVerse, speechLoadGeneration)
        return true
    }

    /** Only the short WEB passages missing from the recording use device speech. */
    private fun playQueue(
        edition: Edition,
        source: String,
        chapters: List<OnlineChapter>,
        startVerse: Int?,
        generation: Int,
    ) {
        if (generation != speechLoadGeneration || activeEdition?.id != edition.id || chapters.isEmpty()) return
        val first = chapters.first()
        if (stopAtBoundary(first.bookId,first.chapter)) { stopSpeech(); return }
        val range = first.deviceVerses
        if (range == null) {
            val gap = chapters.indexOfFirst { it.deviceVerses != null }
            speechBackend.value = SpeechBackend.ONLINE
            val run = if (gap == -1) chapters else chapters.subList(0, gap)
            onlineSpeaker.play(run, source, startVerse) {
                if (gap != -1) playQueue(edition, source, chapters.drop(gap), null, generation)
            }
            return
        }
        val from = startVerse ?: range.first
        holdMediaServiceDuringTransition()
        speechBackend.value = SpeechBackend.TTS
        viewModelScope.launch {
            val verses = repo.chapter(edition.primaryVersionId, first.bookId, first.chapter)
                .filter { it.verse in from..range.last && it.text.isNotBlank() }
            if (generation != speechLoadGeneration || activeEdition?.id != edition.id) return@launch
            speaker.speakSupplement(verses, edition.ttsLanguage) { success ->
                if (generation != speechLoadGeneration || activeEdition?.id != edition.id) return@speakSupplement
                if (!success) audioNoticeRes = R.string.audio_incomplete_voice_missing
                // Exodus 18 ends partway through v26. Preserve that audio if TTS is unavailable.
                val partial = !success && first.verseStartMs.getOrNull(from - 1) != null
                val tail = chapters.drop(1)
                val next = if (partial) listOf(first.copy(deviceVerses = null, firstVerse = from)) + tail else tail
                playQueue(edition, source, next, null, generation)
            }
        }
    }

    private fun handleOnlineAudioFailure() {
        if (speechBackend.value != SpeechBackend.ONLINE) return
        failover?.let { it(); return }
        val failed = onlineSpeaker.state.value
        val edition = activeEdition ?: return
        val startVerse = onlineSpeaker.fallbackVerse()
        audioNoticeRes = R.string.online_audio_fallback
        startOfflineChapter(edition, failed.bookId ?: return, failed.chapter ?: 1, null, startVerse)
    }

    private fun startOfflineChapter(
        edition: Edition,
        bookId: Int,
        chapter: Int,
        bismillah: String?,
        startVerse: Int? = null,
    ) {
        holdMediaServiceDuringTransition()
        val generation = ++speechLoadGeneration
        speechBackend.value = SpeechBackend.TTS
        onlineSpeaker.stop()
        speaker.stop()
        viewModelScope.launch {
            val verses = repo.versionVerses(edition.primaryVersionId)
            if (generation != speechLoadGeneration || activeEdition?.id != edition.id) return@launch
            if (startVerse != null) {
                speaker.speakFromVerse(verses, edition.ttsLanguage, bookId, chapter, startVerse)
                return@launch
            }
            speaker.speakChapter(
                verses = verses,
                languageTag = edition.ttsLanguage,
                startBookId = bookId,
                startChapter = chapter,
                bismillah = bismillah,
            )
        }
    }

    private fun startChapterSpeech(bookId: Int, chapter: Int) {
        val edition = activeEdition ?: return
        if (beginPractice(edition,bookId,chapter)) return
        if (canUseOnlineAudio(edition) && startOnlineChapter(edition, bookId, chapter)) return
        val request = ++speechLoadGeneration
        speechBackend.value = SpeechBackend.TTS
        onlineSpeaker.stop()
        speaker.stop()
        viewModelScope.launch {
            val bismillah = if (edition.primaryVersionId == 6) repo.bismillah(bookId) else null
            if (request != speechLoadGeneration || activeEdition?.id != edition.id) return@launch
            startOfflineChapter(edition, bookId, chapter, bismillah)
        }
    }

    fun speakVerse(verse: Verse) {
        val ui = reader ?: return
        val state = speechState.value
        val isCurrentVerse = state.bookId == ui.book.id && state.chapter == ui.chapter && state.verse == verse.verse
        if (isCurrentVerse && state.chapterMode && speechBackend.value == SpeechBackend.ONLINE) {
            if (state.playing) onlineSpeaker.pause() else if (state.paused) onlineSpeaker.resume()
            return
        }
        if (isCurrentVerse && speechBackend.value == SpeechBackend.TTS) {
            if (state.playing) {
                speaker.pause()
                return
            }
            if (state.paused) {
                speaker.resume()
                return
            }
        }
        if (beginPractice(ui.edition,ui.book.id,ui.chapter,verse.verse)) return
        if (canUseOnlineAudio(ui) && startOnlineChapter(ui, verse.verse)) return
        startBookSpeechFrom(ui, verse.verse)
    }

    private fun startBookSpeechFrom(ui: ReaderUi, startVerse: Int) {
        val generation = ++speechLoadGeneration
        speechBackend.value = SpeechBackend.TTS
        onlineSpeaker.stop()
        speaker.stop()
        viewModelScope.launch {
            val verses = repo.versionVerses(ui.edition.primaryVersionId)
            if (generation != speechLoadGeneration) return@launch
            val current = reader ?: return@launch
            if (current.edition.id != ui.edition.id || current.book.id != ui.book.id || current.chapter != ui.chapter) {
                return@launch
            }
            speaker.speakFromVerse(
                verses = verses,
                languageTag = ui.edition.ttsLanguage,
                startBookId = ui.book.id,
                startChapter = ui.chapter,
                startVerse = startVerse,
            )
        }
    }

    fun followSpeechChapter(bookId: Int, chapter: Int, verse: Int) {
        if (reader?.book?.id == bookId && screen == Screen.Reader(bookId, chapter, verse)) return
        forwardStack = emptyList()
        navigationMotion = NavigationMotion.FORWARD
        loadToken++
        readerRequestVersion++
        reader = null
        screen = Screen.Reader(bookId, chapter, verse)
    }

    private fun handleSpeechMediaCommand(command: SpeechMediaCommand) {
        val state = speechState.value
        when (command) {
            SpeechMediaCommand.PLAY -> when {
                state.paused -> resumeActiveSpeech()
                !state.playing && !state.loading -> speakChapter()
            }

            SpeechMediaCommand.PAUSE -> when {
                state.playing -> pauseActiveSpeech()
                state.loading -> stopSpeech()
            }

            SpeechMediaCommand.PREVIOUS -> skipSpeechChapter(-1)
            SpeechMediaCommand.NEXT -> skipSpeechChapter(1)
            SpeechMediaCommand.STOP -> stopSpeech()
        }
    }

    private fun pauseActiveSpeech() {
        if (speechBackend.value == SpeechBackend.ONLINE) onlineSpeaker.pause() else speaker.pause()
    }

    private fun resumeActiveSpeech() {
        if (speechBackend.value == SpeechBackend.ONLINE) onlineSpeaker.resume() else speaker.resume()
    }

    private fun skipSpeechChapter(delta: Int) {
        val state = speechState.value
        val bookId = state.bookId ?: reader?.book?.id ?: return
        val chapter = state.chapter ?: reader?.chapter ?: return
        val target = neighbor(bookId, chapter, delta) ?: return
        replaceChapter(
            target.bookId,
            target.chapter,
            if (delta < 0) NavigationMotion.BACK else NavigationMotion.FORWARD,
        )
    }

    private fun syncSpeechMedia(state: SpeechState) {
        if (!state.isActive()) {
            if (!mediaTransition) stopManagedMediaService()
            return
        }

        clearMediaTransition()
        if(state.playing && sleepMinutes==-1 && finalChapter==null) {
            state.bookId?.let { b -> state.chapter?.let { c -> finalChapter=b to c } }
        }
        rememberSpeech(state)
        mediaServiceStarted = true
        val bookId = state.bookId ?: reader?.book?.id
        val chapter = state.chapter ?: reader?.chapter
        val fallback = application.getString(R.string.app_name)
        val title = if (bookId != null && chapter != null) {
            reference(bookId, chapter, state.verse ?: 1).takeUnless { it == "?" } ?: fallback
        } else {
            fallback
        }
        val subtitle = activeEdition?.displayName?.takeIf { it.isNotBlank() } ?: fallback
        SpeechPlaybackService.update(
            application,
            SpeechMediaInfo(
                playing = state.playing,
                loading = state.loading,
                title = title,
                subtitle = subtitle,
            ),
        )
    }

    fun stopSpeech() {
        rememberSpeech(if(speechBackend.value==SpeechBackend.ONLINE) onlineSpeaker.state.value else speaker.state.value)
        pendingResume=null
        failover=null
        studyQueue=false
        clearMediaTransition()
        speechLoadGeneration++
        speechBackend.value = SpeechBackend.TTS
        onlineSpeaker.stop()
        speaker.stop()
    }

    private fun holdMediaServiceDuringTransition() {
        if (!mediaServiceStarted) return
        mediaTransition = true
        mediaTransitionJob?.cancel()
        mediaTransitionJob = viewModelScope.launch {
            delay(6_000)
            if (mediaTransition && !speechState.value.isActive()) {
                clearMediaTransition()
                stopManagedMediaService()
            }
        }
    }

    private fun clearMediaTransition() {
        mediaTransition = false
        mediaTransitionJob?.cancel()
        mediaTransitionJob = null
    }

    private fun stopManagedMediaService() {
        if (!mediaServiceStarted) return
        SpeechPlaybackService.stop(application)
        mediaServiceStarted = false
    }

    fun selectAudioMode(mode: AudioPlaybackMode) {
        val edition = activeEdition
        if (edition?.isQuran == true && quranPlaybackMode(edition.code, mode.id, availableVoices) != mode) return
        if (audioMode == mode) return
        stopSpeech()
        if (edition?.isQuran == true) {
            quranModes[edition.code] = mode
            repo.saveQuranAudioMode(edition.code, mode.id)
        } else {
            bibleModes[edition?.code ?: return] = mode
            tools.preferences.edit { putString("voice.${edition.code}", mode.id) }
        }
    }

    fun consumeAudioNotice() {
        audioNoticeRes = null
    }

    fun toggleSpeechFollow() {
        speechFollowEnabled = !speechFollowEnabled
    }

    override fun onCleared() {
        rememberSpeech(speechState.value)
        clearMediaTransition()
        stopManagedMediaService()
        speechLoadGeneration++
        onlineSpeaker.close()
        speaker.close()
        super.onCleared()
    }

}

internal fun resolveContinueVerse(verses: List<Verse>, saved: LastRead): Int? {
    if (verses.isEmpty()) return null
    if (saved.legacyChapterOnly) return verses.first().verse
    return verses.firstOrNull { it.verse == saved.verse }?.verse ?: verses.first().verse
}

private fun SpeechState.isActive(): Boolean = playing || paused || loading

internal fun validSearchChapter(book: Book, chapter: Int?): Int? =
    chapter?.takeIf { it in 1..book.chapters }

internal fun canHideEdition(edition: Edition, activeEditionId: Int?, visibleCount: Int): Boolean =
    edition.id != activeEditionId && visibleCount > 1

internal fun updatedHiddenEditionCodes(
    hiddenCodes: Set<String>,
    editionCode: String,
    visible: Boolean,
): Set<String> = if (visible) hiddenCodes - editionCode else hiddenCodes + editionCode

internal fun normalizedHiddenEditionCodes(
    editions: List<Edition>,
    hiddenCodes: Set<String>,
    activeEditionId: Int?,
): Set<String> {
    val validCodes = editions.mapTo(mutableSetOf()) { it.code }
    val activeCode = editions.firstOrNull { it.id == activeEditionId }?.code
    val normalized = hiddenCodes.filterTo(mutableSetOf()) { it in validCodes && it != activeCode }
    if (editions.isNotEmpty() && editions.all { it.code in normalized }) {
        normalized -= editions.first().code
    }
    return normalized
}
