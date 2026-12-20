package com.kjvbible.reader.ui

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.kjvbible.reader.R
import com.kjvbible.reader.data.BibleRepository
import com.kjvbible.reader.data.Book
import com.kjvbible.reader.data.Bookmark
import com.kjvbible.reader.data.ChapterRef
import com.kjvbible.reader.data.CuvAudioCatalog
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.data.SearchHit
import com.kjvbible.reader.data.LastRead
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

    private val repo = BibleRepository(app)
    private val application = app
    fun surahName(book: Book): String {
        val edition = activeEdition
        return when {
            edition?.code == "quran_ds_en" -> application.resources.getStringArray(R.array.surah_names_english)
                .getOrElse(book.sort - 1) { book.name }
            edition?.language == "zh" -> application.resources.getStringArray(R.array.surah_names_chinese)
                .getOrElse(book.sort - 1) { book.nameZh ?: book.name }
            else -> book.displayName(edition?.language ?: "en")
        }
    }

    fun bookName(book: Book): String = if (book.collectionId == 2) surahName(book) else book.displayName(
        activeEdition?.language ?: "en",
    )
    val speaker = OfflineSpeaker(app)
    private val onlineSpeaker = OnlineChapterSpeaker { handleOnlineAudioFailure() }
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
    private val playbackPlan = PlaybackPlan(cuvAudioCatalog, kjvAudioCatalog, webAudioCatalog)
    private val quranAudioCatalog by lazy { QuranAudioCatalog(app) }
    private val voicePacks = QuranVoicePacks(app)
    private val recordings = androidx.compose.runtime.mutableStateMapOf<QuranVoice, List<OnlineChapter>>()
    internal val availableVoices: Set<QuranVoice> get() = recordings.keys
    private val checking = androidx.compose.runtime.mutableStateMapOf<String, Boolean>()
    internal fun checkingVoices(code: String?) = checking[code] == true

    // Opening a translation only reads local timing files. A network check requires a tap.
    internal fun loadVoices(code: String, online: Boolean) {
        val missing = QuranVoice.entries.filter { it.edition == code && it !in recordings }
        if (missing.isEmpty() || checkingVoices(code)) return
        if (online) checking[code] = true
        viewModelScope.launch {
            try {
                missing.map { voice -> async {
                    val chapters = voicePacks.load(voice, allowNetwork = online)
                    if (chapters.isNotEmpty()) recordings[voice] = chapters
                } }.awaitAll()
                if (online && activeEdition?.code == code && missing.none { it in recordings }) {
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
    private var bibleAudioMode by mutableStateOf(AudioPlaybackMode.fromId(repo.audioMode))
    private val quranModes = androidx.compose.runtime.mutableStateMapOf<String, AudioPlaybackMode>()
    val audioMode: AudioPlaybackMode
        get() {
            val edition = activeEdition?.takeIf { it.isQuran } ?: return bibleAudioMode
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

    init {
        viewModelScope.launch {
            try {
                editions = repo.editions()
                hiddenEditionCodes = normalizedHiddenEditionCodes(
                    editions = editions,
                    hiddenCodes = hiddenEditionCodes,
                    activeEditionId = repo.editionId,
                )
                repo.hiddenEditionCodes = hiddenEditionCodes
                allBooks = repo.books()
                val saved = editions.firstOrNull { it.id == repo.editionId }
                activeEdition = saved
                editionBooks = saved?.let { repo.booksForEdition(it) }.orEmpty()
                screen = if (saved == null) Screen.Picker else Screen.Home
                bookmarks = repo.bookmarks()
                continueReading = saved?.let { resolveContinueReading(it) }
                ready = true
            } catch (t: Throwable) {
                error = t.message ?: t.javaClass.simpleName
            }
        }
        viewModelScope.launch {
            speechState.collect(::syncSpeechMedia)
        }
        viewModelScope.launch {
            SpeechMediaCommandBus.commands.collect(::handleSpeechMediaCommand)
        }
    }

    // ------------------------------------------------------------ editions

    fun editionFor(id: Int): Edition? = editions.firstOrNull { it.id == id }

    fun canHideEdition(edition: Edition): Boolean =
        canHideEdition(
            edition = edition,
            activeEditionId = activeEdition?.id,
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
        pauseSearch()
        stopSpeech()
        if (screen !is Screen.Picker) navigate(Screen.Picker)
    }

    fun selectEdition(edition: Edition) {
        stopSpeech()
        loadToken++
        setEditionVisible(edition, true)
        repo.editionId = edition.id
        activeEdition = edition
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
            val preferredCode = if (book.collectionId == 2) "quran_deepseek_zh" else current?.code ?: "kjv"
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
        val previous = backStack.lastOrNull() ?: return
        if (screen == Screen.Home && tab == 1) pauseSearch()
        stopSpeech()
        loadToken++
        reader = null
        forwardStack = forwardStack + screen
        backStack = backStack.dropLast(1)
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
        if (edition.isQuran) loadVoices(edition.code, online = false)
        val token = ++loadToken
        reader = null
        error = null
        viewModelScope.launch {
            try {
                val book = books.firstOrNull { it.id == bookId } ?: return@launch
                val primary = repo.chapter(edition.primaryVersionId, bookId, chapter)
                val secondary = edition.secondaryVersionId?.let { repo.chapter(it, bookId, chapter) }
                val bismillah = if (edition.primaryVersionId == 6) repo.bismillah(bookId) else null
                val marked = repo.bookmarkIds(edition.code, bookId, chapter)
                if (token != loadToken) return@launch
                reader = ReaderUi(
                    edition = edition,
                    book = book,
                    chapter = chapter,
                    primary = primary,
                    secondary = secondary,
                    bismillah = bismillah,
                    prev = neighbor(bookId, chapter, -1),
                    next = neighbor(bookId, chapter, 1),
                    bookmarked = marked,
                )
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
            edition?.code == "quran_ds_en" -> application.resources.getStringArray(R.array.surah_names_english)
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

    fun refreshBookmarks() {
        viewModelScope.launch { bookmarks = repo.bookmarks() }
    }

    fun bookmarkFor(bookId: Int, chapter: Int, verse: Int): Bookmark? {
        val editionCode = activeEdition?.code ?: return null
        return bookmarks.firstOrNull {
            it.editionCode == editionCode && it.bookId == bookId && it.chapter == chapter && it.verse == verse
        }
    }

    fun toggleBookmark(verse: Verse) {
        val ui = reader ?: return
        viewModelScope.launch {
            if (ui.bookmarked.contains(verse.verse)) {
                repo.setBookmarked(
                    edition = ui.edition,
                    bookId = ui.book.id,
                    chapter = ui.chapter,
                    verse = verse.verse,
                    text = verse.text,
                    secondaryText = ui.secondary?.firstOrNull { it.verse == verse.verse }?.text,
                    bookmarked = false,
                )
            } else {
                val secondary = ui.secondary?.firstOrNull { it.verse == verse.verse }?.text
                repo.setBookmarked(
                    edition = ui.edition,
                    bookId = ui.book.id,
                    chapter = ui.chapter,
                    verse = verse.verse,
                    text = verse.text,
                    secondaryText = secondary,
                    bookmarked = true,
                )
            }
            reader = reader?.copy(bookmarked = repo.bookmarkIds(ui.edition.code, ui.book.id, ui.chapter))
            bookmarks = repo.bookmarks()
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
            reader = reader?.copy(bookmarked = repo.bookmarkIds(ui.edition.code, ui.book.id, ui.chapter))
            bookmarks = repo.bookmarks()
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            repo.deleteBookmark(id)
            bookmarks = repo.bookmarks()
            reader?.let { ui ->
                reader = ui.copy(bookmarked = repo.bookmarkIds(ui.edition.code, ui.book.id, ui.chapter))
            }
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repo.deleteNote(id)
            bookmarks = repo.bookmarks()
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
        else edition.code in setOf("cuv", "kjv", "web") && audioMode != AudioPlaybackMode.DEVICE

    /** Returns false when the selected verse has no reliable online timing. */
    private fun startOnlineChapter(ui: ReaderUi, startVerse: Int? = null): Boolean =
        startOnlineChapter(ui.edition, ui.book.id, ui.chapter, startVerse)

    private fun startOnlineChapter(
        edition: Edition,
        bookId: Int,
        chapter: Int,
        startVerse: Int? = null,
    ): Boolean {
        val mode = audioMode
        val source = when (edition.code) {
            "kjv" -> if (mode == AudioPlaybackMode.KJV_MUSIC) "kjv_music" else "kjv"
            "web" -> "web"
            "cuv" -> cuvAudioCatalog.sourceKey(mode.id)
            else -> if (edition.isQuran) mode.id else return false
        }
        val chapters = when {
            !edition.isQuran -> playbackPlan.chapters(source, bookId, chapter, startVerse)
            mode == AudioPlaybackMode.GHAMDI -> quranAudioCatalog.chapters(bookId)
            else -> {
                val voice = availableVoices.find { it.key == source && it.edition == edition.code } ?: return false
                recordings[voice].orEmpty().dropWhile { it.bookId != bookId }
            }
        }
        val first = chapters.firstOrNull() ?: return false
        if (first.bookId != bookId || first.chapter != chapter) return false
        if (startVerse != null && first.deviceVerses == null &&
            first.verseStartMs.getOrNull(startVerse - 1) == null
        ) return false
        stopSpeech()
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
            bibleAudioMode = mode
            repo.audioMode = mode.id
        }
    }

    fun consumeAudioNotice() {
        audioNoticeRes = null
    }

    fun toggleSpeechFollow() {
        speechFollowEnabled = !speechFollowEnabled
    }

    override fun onCleared() {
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
