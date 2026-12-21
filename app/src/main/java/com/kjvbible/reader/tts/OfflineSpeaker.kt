package com.kjvbible.reader.tts

import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.kjvbible.reader.data.Verse
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpeechState(
    val initialized: Boolean = false,
    val playing: Boolean = false,
    val paused: Boolean = false,
    val chapterMode: Boolean = false,
    val bookId: Int? = null,
    val chapter: Int? = null,
    val verse: Int? = null,
    val error: SpeechError? = null,
    val loading: Boolean = false,
    val remote: Boolean = false,
    val remoteSource: String? = null,
)

enum class SpeechError { ENGINE, LANGUAGE }

/** Android's installed, offline TTS voices. */
class OfflineSpeaker(context: Context) {
    private data class Item(
        val bookId: Int,
        val chapter: Int,
        val verse: Int,
        val text: String,
    )

    internal var onBoundary: (Int,Int)->Boolean = { _, _ -> false }
    private var rate=1f
    internal fun playbackRate(value:Float) {
        rate=value.coerceIn(.75f,2f)
        if(engineReady) tts?.setSpeechRate(rate)
    }
    private var tts: TextToSpeech? = null
    private var engineReady = false
    private var items: List<Item> = emptyList()
    private var itemIndex = 0
    private var itemOffset = 0
    private var utteranceNumber = 0L
    private var activeUtterance: String? = null
    private var utteranceOffset = 0
    private var generation = 0L
    private var supplementCompletion: ((Boolean) -> Unit)? = null
    private val mainHandler = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(SpeechState())
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            engineReady = status == TextToSpeech.SUCCESS
            if (!engineReady) {
                _state.value = _state.value.copy(initialized = true, error = SpeechError.ENGINE)
                return@TextToSpeech
            }
            tts?.setOnUtteranceProgressListener(progressListener)
            _state.value = _state.value.copy(initialized = true, error = null)
        }
    }

    fun speakChapter(
        verses: List<Verse>,
        languageTag: String,
        startBookId: Int,
        startChapter: Int,
        bismillah: String? = null,
    ) {
        val chapterStart = speechItemsFrom(verses, startBookId, startChapter, 1)
        val rows = buildList {
            if (!bismillah.isNullOrBlank() && chapterStart.isNotEmpty()) {
                val first = chapterStart.first()
                add(Item(first.bookId, first.chapter, 1, bismillah))
            }
            chapterStart.forEach { add(Item(it.bookId, it.chapter, it.verse, it.text)) }
        }
        start(rows, languageTag, chapterMode = true)
    }

    /** Continues from a selected verse through the end of the book. */
    fun speakFromVerse(
        verses: List<Verse>,
        languageTag: String,
        startBookId: Int,
        startChapter: Int,
        startVerse: Int,
    ) {
        val remaining = speechItemsFrom(verses, startBookId, startChapter, startVerse)
        if (remaining.isEmpty()) return
        start(remaining.map { Item(it.bookId, it.chapter, it.verse, it.text) }, languageTag, chapterMode = true)
    }

    /** Speak only the supplied passage. A stop or replacement cancels its continuation. */
    internal fun speakSupplement(verses: List<Verse>, languageTag: String, onComplete: (Boolean) -> Unit) {
        val rows = verses.map { Item(it.bookId, it.chapter, it.verse, it.text) }
        start(rows, languageTag, chapterMode = true, onComplete = onComplete)
    }

    private fun start(
        rows: List<Item>,
        languageTag: String,
        chapterMode: Boolean,
        onComplete: ((Boolean) -> Unit)? = null,
    ) {
        stop()
        supplementCompletion = onComplete
        if (rows.isEmpty() || (onComplete != null && rows.any { it.text.isBlank() })) {
            finishPlayback(success = false)
            return
        }
        val engine = tts
        if (!engineReady || engine == null) {
            fail()
            return
        }

        val language = Locale.forLanguageTag(languageTag)
        if (engine.setLanguage(language) < TextToSpeech.LANG_AVAILABLE) {
            fail(SpeechError.LANGUAGE)
            return
        }
        val offlineVoice = engine.voices?.firstOrNull {
            it.locale.language == language.language &&
                !it.isNetworkConnectionRequired &&
                it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        }
        if (offlineVoice == null || engine.setVoice(offlineVoice) == TextToSpeech.ERROR) {
            fail(SpeechError.LANGUAGE)
            return
        }

        engine.setSpeechRate(rate)
        items = rows
        itemIndex = 0
        itemOffset = 0
        _state.value = SpeechState(initialized = true, chapterMode = chapterMode)
        enqueueItems(startIndex = 0, firstOffset = 0)
    }

    private fun enqueueItems(startIndex: Int, firstOffset: Int) {
        val engine = tts ?: return fail()
        // Keep only one utterance in the engine queue. Some Android TTS engines
        // drop long queues at a chapter boundary; onDone explicitly starts the
        // next item so continuous book playback does not depend on engine limits.
        for (index in startIndex.coerceAtLeast(0) until items.size) {
            val item = items[index]
            if (index>0 && onBoundary(item.bookId,item.chapter)) { stop(); return }
            val offset = if (index == startIndex) firstOffset.coerceIn(0, item.text.length) else 0
            val text = item.text.substring(offset).trimStart()
            if (text.isEmpty()) continue
            val actualOffset = item.text.length - text.length
            val utteranceId = "scripture-${++utteranceNumber}"
            activeUtterance = utteranceId
            itemIndex = index
            itemOffset = actualOffset
            utteranceOffset = actualOffset
            _state.value = _state.value.copy(
                playing = true, paused = false, bookId = item.bookId, chapter = item.chapter,
                verse = item.verse, error = null,
            )
            val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), utteranceId)
            if (result == TextToSpeech.ERROR) {
                fail()
            }
            return
        }
        finishPlayback()
    }

    fun pause() {
        if (!_state.value.playing) return
        // Do not clear the current item or its latest spoken range: resume starts there.
        activeUtterance = null
        _state.value = _state.value.copy(playing = false, paused = true)
        tts?.stop()
    }

    fun resume() {
        if (!_state.value.paused) return
        enqueueItems(startIndex = itemIndex, firstOffset = itemOffset)
    }

    fun stop() {
        generation++
        supplementCompletion = null
        finishPlayback(success = false)
        tts?.stop()
    }

    private fun fail(error: SpeechError = SpeechError.ENGINE) {
        finishPlayback(success = false, error = error)
        tts?.stop()
    }

    private fun finishPlayback(success: Boolean = true, error: SpeechError? = null) {
        activeUtterance = null
        items = emptyList()
        itemIndex = 0
        itemOffset = 0
        _state.value = SpeechState(initialized = tts != null && _state.value.initialized, error = error)
        val complete = supplementCompletion ?: return
        supplementCompletion = null
        val token = generation
        mainHandler.post { if (token == generation) complete(success) }
    }

    // Engine callbacks may arrive from binder threads after a pause, stop or new queue.
    private fun withActiveUtterance(id: String?, action: () -> Unit) {
        if (id == null) return
        if (Looper.myLooper() == mainHandler.looper) {
            if (id == activeUtterance) action()
        } else {
            mainHandler.post { if (id == activeUtterance) action() }
        }
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(id: String?) = Unit

        override fun onDone(id: String?) {
            withActiveUtterance(id) {
                val nextIndex = nextSpeechItemIndex(itemIndex, items.size)
                if (nextIndex == null) {
                    finishPlayback()
                } else {
                    enqueueItems(startIndex = nextIndex, firstOffset = 0)
                }
            }
        }

        override fun onRangeStart(id: String?, start: Int, end: Int, frame: Int) {
            withActiveUtterance(id) {
                // This range has just started. Resume at its first character.
                val offset = utteranceOffset + start
                if (offset in itemOffset until items[itemIndex].text.length) itemOffset = offset
            }
        }

        @Deprecated("Deprecated Android API")
        override fun onError(id: String?) {
            withActiveUtterance(id) { fail() }
        }

        override fun onStop(id: String?, interrupted: Boolean) {
            withActiveUtterance(id) { fail() }
        }
    }

    fun close() {
        stop()
        tts?.shutdown()
        tts = null
    }
}

internal fun speechItemsFrom(
    verses: List<Verse>,
    startChapter: Int,
    startVerse: Int,
): List<Verse> = verses.dropWhile { it.chapter != startChapter || it.verse != startVerse }

internal fun speechItemsFrom(
    verses: List<Verse>,
    startBookId: Int,
    startChapter: Int,
    startVerse: Int,
): List<Verse> = verses.dropWhile {
    it.bookId != startBookId || it.chapter != startChapter || it.verse != startVerse
}

internal fun nextSpeechItemIndex(currentIndex: Int, itemCount: Int): Int? =
    (currentIndex + 1).takeIf { it in 0 until itemCount }
