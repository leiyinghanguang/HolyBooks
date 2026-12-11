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
import com.kjvbible.reader.data.Edition
import com.kjvbible.reader.data.SearchHit
import com.kjvbible.reader.data.Verse
import com.kjvbible.reader.tts.OfflineSpeaker
import com.kjvbible.reader.tts.SpeechState
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.StateFlow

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

class BibleViewModel(app: Application) : AndroidViewModel(app) {

    private val repo = BibleRepository(app)
    private val application = app
    fun surahName(book: Book): String {
        if (activeEdition?.code != "quran_ds_en") return book.displayName(activeEdition?.language ?: "en")
        return application.resources.getStringArray(R.array.surah_names_english).getOrElse(book.sort - 1) { book.name }
    }

    fun bookName(book: Book): String = if (book.collectionId == 2) surahName(book) else book.displayName(
        activeEdition?.language ?: "en",
    )
    val speaker = OfflineSpeaker(app)
    val speechState: StateFlow<SpeechState> = speaker.state

    var ready by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    var editions by mutableStateOf<List<Edition>>(emptyList())
        private set
    var activeEdition by mutableStateOf<Edition?>(null)
        private set

    var allBooks by mutableStateOf<List<Book>>(emptyList())
        private set
    val books: List<Book>
        get() = allBooks.filter { it.collectionId == activeEdition?.collectionId }

    var screen by mutableStateOf<Screen>(Screen.Picker)
        private set
    private var backStack: List<Screen> = emptyList()
    val canGoBack: Boolean get() = backStack.isNotEmpty()

    /** 0 = Read, 1 = Search, 2 = Bookmarks */
    var tab by mutableIntStateOf(0)

    var reader by mutableStateOf<ReaderUi?>(null)
        private set
    var bookmarks by mutableStateOf<List<Bookmark>>(emptyList())
        private set

    var fontSize by mutableIntStateOf(repo.fontSize)
        private set

    var query by mutableStateOf("")
        private set
    var results by mutableStateOf<List<SearchHit>>(emptyList())
        private set
    var searching by mutableStateOf(false)
        private set

    private var searchJob: Job? = null
    private var loadToken = 0

    init {
        viewModelScope.launch {
            try {
                editions = repo.editions()
                allBooks = repo.books()
                val saved = editions.firstOrNull { it.id == repo.editionId }
                activeEdition = saved
                screen = if (saved == null) Screen.Picker else Screen.Home
                bookmarks = repo.bookmarks()
                ready = true
            } catch (t: Throwable) {
                error = t.message ?: t.javaClass.simpleName
            }
        }
    }

    // ------------------------------------------------------------ editions

    fun editionFor(id: Int): Edition? = editions.firstOrNull { it.id == id }

    fun openPicker() {
        speaker.stop()
        if (screen !is Screen.Picker) navigate(Screen.Picker)
    }

    fun selectEdition(edition: Edition) {
        speaker.stop()
        repo.editionId = edition.id
        activeEdition = edition
        reader = null
        query = ""
        results = emptyList()
        tab = 0
        backStack = emptyList()
        screen = Screen.Home
    }

    // ------------------------------------------------------------ navigation

    fun openBook(bookId: Int) {
        val book = allBooks.firstOrNull { it.id == bookId } ?: return
        if (book.collectionId == 2 || book.chapters <= 1) {
            openChapter(bookId, 1)
        } else {
            navigate(Screen.Chapters(bookId))
        }
    }

    fun openChapter(bookId: Int, chapter: Int, focusVerse: Int? = null) {
        navigate(Screen.Reader(bookId, chapter, focusVerse))
    }

    fun openBookmark(bookmark: Bookmark) {
        speaker.stop()
        val edition = editionFor(bookmark.editionId) ?: return
        if (activeEdition?.id != edition.id) {
            repo.editionId = edition.id
            activeEdition = edition
            reader = null
            query = ""
            results = emptyList()
        }
        openChapter(bookmark.bookId, bookmark.chapter, bookmark.verse)
    }

    fun replaceChapter(bookId: Int, chapter: Int) {
        speaker.stop()
        screen = Screen.Reader(bookId, chapter)
    }

    private fun navigate(next: Screen) {
        backStack = backStack + screen
        screen = next
    }

    fun back() {
        speaker.stop()
        reader = null
        val previous = backStack.lastOrNull() ?: return
        backStack = backStack.dropLast(1)
        screen = previous
    }

    // ---------------------------------------------------------------- reader

    fun loadChapter(bookId: Int, chapter: Int) {
        speaker.stop()
        val edition = activeEdition ?: return
        val token = ++loadToken
        reader = null
        viewModelScope.launch {
            val book = allBooks.firstOrNull { it.id == bookId } ?: return@launch
            val primary = repo.chapter(edition.primaryVersionId, bookId, chapter)
            val secondary = edition.secondaryVersionId?.let { repo.chapter(it, bookId, chapter) }
            val bismillah = if (edition.primaryVersionId == 6) repo.bismillah(bookId) else null
            val marked = repo.bookmarkIds(edition.id, bookId, chapter)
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
            repo.saveLastRead(edition.id, bookId, chapter)
        }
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

    fun increaseFont() {
        fontSize = (fontSize + 1).coerceAtMost(30)
        repo.fontSize = fontSize
    }

    fun decreaseFont() {
        fontSize = (fontSize - 1).coerceAtLeast(13)
        repo.fontSize = fontSize
    }

    fun reference(bookId: Int, chapter: Int, verse: Int): String {
        val book = allBooks.firstOrNull { it.id == bookId } ?: return "?"
        val name = bookName(book)
        return if (book.collectionId == 2) "$name ${book.sort}:$verse" else "$name $chapter:$verse"
    }

    fun referenceFor(bookmark: Bookmark): String {
        val book = allBooks.firstOrNull { it.id == bookmark.bookId } ?: return "?"
        val edition = editionFor(bookmark.editionId)
        val name = if (edition?.code == "quran_ds_en") {
            application.resources.getStringArray(R.array.surah_names_english).getOrElse(book.sort - 1) { book.name }
        } else {
            book.displayName(edition?.language ?: "en")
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
        val editionId = activeEdition?.id ?: return null
        return bookmarks.firstOrNull {
            it.editionId == editionId && it.bookId == bookId && it.chapter == chapter && it.verse == verse
        }
    }

    fun toggleBookmark(verse: Verse) {
        val ui = reader ?: return
        viewModelScope.launch {
            if (ui.bookmarked.contains(verse.verse)) {
                repo.deleteBookmark(ui.edition.id, ui.book.id, ui.chapter, verse.verse)
            } else {
                val secondary = ui.secondary?.firstOrNull { it.verse == verse.verse }?.text
                repo.upsertBookmark(
                    editionId = ui.edition.id,
                    bookId = ui.book.id,
                    chapter = ui.chapter,
                    verse = verse.verse,
                    text = verse.text,
                    secondaryText = secondary,
                    note = null,
                )
            }
            reader = reader?.copy(bookmarked = repo.bookmarkIds(ui.edition.id, ui.book.id, ui.chapter))
            bookmarks = repo.bookmarks()
        }
    }

    fun saveNote(verse: Verse, note: String?) {
        val ui = reader ?: return
        viewModelScope.launch {
            val secondary = ui.secondary?.firstOrNull { it.verse == verse.verse }?.text
            repo.upsertBookmark(
                editionId = ui.edition.id,
                bookId = ui.book.id,
                chapter = ui.chapter,
                verse = verse.verse,
                text = verse.text,
                secondaryText = secondary,
                note = note?.trim()?.takeIf { it.isNotEmpty() },
            )
            reader = reader?.copy(bookmarked = repo.bookmarkIds(ui.edition.id, ui.book.id, ui.chapter))
            bookmarks = repo.bookmarks()
        }
    }

    fun deleteBookmark(id: Long) {
        viewModelScope.launch {
            repo.deleteBookmark(id)
            bookmarks = repo.bookmarks()
            reader?.let { ui ->
                reader = ui.copy(bookmarked = repo.bookmarkIds(ui.edition.id, ui.book.id, ui.chapter))
            }
        }
    }

    // ---------------------------------------------------------------- search

    fun onQueryChange(value: String) {
        query = value
        searchJob?.cancel()

        val edition = activeEdition
        if (edition == null || value.isBlank()) {
            results = emptyList()
            searching = false
            return
        }

        searching = true
        searchJob = viewModelScope.launch {
            delay(250)
            val primary = repo.search(edition.primaryVersionId, value)
            val secondary = edition.secondaryVersionId?.let { repo.search(it, value) } ?: emptyList()

            val merged = LinkedHashMap<String, SearchHit>()
            for (hit in primary) merged[key(hit)] = hit
            for (hit in secondary) {
                val k = key(hit)
                val existing = merged[k]
                merged[k] = if (existing != null) hit.copy(arabic = existing.text) else hit
            }
            results = merged.values.sortedWith(compareBy({ it.bookId }, { it.chapter }, { it.verse }))
            searching = false
        }
    }

    fun speakChapter() {
        val ui = reader ?: return
        if (speechState.value.playing && speechState.value.chapterMode) {
            speaker.pause()
        } else if (speechState.value.paused && speechState.value.chapterMode) {
            speaker.resume()
        } else {
            speaker.speakChapter(
                ui.primary.map { it.verse to it.text },
                ui.edition.ttsLanguage,
                ui.bismillah,
            )
        }
    }

    fun speakVerse(verse: Verse) {
        val ui = reader ?: return
        val state = speechState.value
        if (!state.chapterMode && state.verse == verse.verse) {
            if (state.playing) {
                speaker.pause()
            } else if (state.paused) {
                speaker.resume()
            } else {
                speaker.speakVerse(verse.verse, verse.text, ui.edition.ttsLanguage)
            }
        } else {
            speaker.speakVerse(verse.verse, verse.text, ui.edition.ttsLanguage)
        }
    }

    fun stopSpeech() = speaker.stop()

    override fun onCleared() {
        speaker.close()
        super.onCleared()
    }

    private fun key(hit: SearchHit) = "${hit.bookId}-${hit.chapter}-${hit.verse}"
}
