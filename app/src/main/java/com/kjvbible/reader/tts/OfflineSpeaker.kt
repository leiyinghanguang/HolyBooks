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

    private var tts: TextToSpeech? = null
    private var items: List<Item> = emptyList()
    private var itemIndex = 0
    private var itemOffset = 0
    private var pausedByUser = false
    private var utteranceNumber = 0L
    private var activeUtterance = ""
    private var lastRangeEnd = 0
    private val mainHandler = Handler(Looper.getMainLooper())
    private val utteranceIndices = mutableMapOf<String, Int>()
    private val utteranceOffsets = mutableMapOf<String, Int>()

    private val _state = MutableStateFlow(SpeechState())
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status != TextToSpeech.SUCCESS) {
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

    private fun start(rows: List<Item>, languageTag: String, chapterMode: Boolean) {
        stop()
        if (rows.isEmpty()) return
        val engine = tts
        if (!_state.value.initialized || engine == null) {
            _state.value = _state.value.copy(error = SpeechError.ENGINE)
            return
        }

        val language = Locale.forLanguageTag(languageTag)
        if (engine.setLanguage(language) < TextToSpeech.LANG_AVAILABLE) {
            _state.value = _state.value.copy(error = SpeechError.LANGUAGE)
            return
        }
        val offlineVoice = engine.voices?.firstOrNull {
            it.locale.language == language.language &&
                !it.isNetworkConnectionRequired &&
                it.features?.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED) != true
        }
        if (offlineVoice == null || engine.setVoice(offlineVoice) == TextToSpeech.ERROR) {
            _state.value = _state.value.copy(error = SpeechError.LANGUAGE)
            return
        }

        items = rows
        itemIndex = 0
        itemOffset = 0
        _state.value = SpeechState(initialized = true, chapterMode = chapterMode)
        enqueueItems(startIndex = 0, firstOffset = 0)
    }

    private fun enqueueItems(startIndex: Int, firstOffset: Int) {
        val engine = tts ?: return
        utteranceIndices.clear()
        utteranceOffsets.clear()
        // Keep only one utterance in the engine queue. Some Android TTS engines
        // drop long queues at a chapter boundary; onDone explicitly starts the
        // next item so continuous book playback does not depend on engine limits.
        for (index in startIndex.coerceAtLeast(0) until items.size) {
            val item = items[index]
            val offset = if (index == startIndex) firstOffset.coerceIn(0, item.text.length) else 0
            val text = item.text.substring(offset).trimStart()
            if (text.isEmpty()) continue
            val actualOffset = item.text.length - text.length
            val utteranceId = "scripture-${++utteranceNumber}"
            utteranceIndices[utteranceId] = index
            utteranceOffsets[utteranceId] = actualOffset
            activeUtterance = utteranceId
            itemIndex = index
            itemOffset = actualOffset
            lastRangeEnd = 0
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
        pausedByUser = true
        activeUtterance = ""
        _state.value = _state.value.copy(playing = false, paused = true)
        tts?.stop()
    }

    fun resume() {
        if (!_state.value.paused) return
        if (tts == null) {
            fail()
            return
        }
        pausedByUser = false
        _state.value = _state.value.copy(playing = true, paused = false)
        enqueueItems(startIndex = itemIndex, firstOffset = itemOffset)
    }

    fun stop() {
        activeUtterance = ""
        items = emptyList()
        itemIndex = 0
        itemOffset = 0
        pausedByUser = false
        utteranceIndices.clear()
        utteranceOffsets.clear()
        tts?.stop()
        _state.value = SpeechState(initialized = tts != null && _state.value.initialized)
    }

    private fun fail() {
        stop()
        _state.value = _state.value.copy(error = SpeechError.ENGINE)
    }

    private fun finishPlayback() {
        activeUtterance = ""
        items = emptyList()
        itemIndex = 0
        itemOffset = 0
        pausedByUser = false
        utteranceIndices.clear()
        utteranceOffsets.clear()
        _state.value = SpeechState(initialized = true)
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(id: String?) {
            val utteranceId = id ?: return
            val index = utteranceIndices[utteranceId] ?: return
            if (pausedByUser || _state.value.paused) return
            val offset = utteranceOffsets[utteranceId] ?: 0
            activeUtterance = utteranceId
            itemIndex = index
            itemOffset = offset
            lastRangeEnd = 0
            _state.value = _state.value.copy(
                playing = true, paused = false,
                bookId = items.getOrNull(index)?.bookId,
                chapter = items.getOrNull(index)?.chapter,
                verse = items.getOrNull(index)?.verse,
                error = null,
            )
        }

        override fun onDone(id: String?) {
            val finishedUtterance = id ?: return
            mainHandler.post {
                val finishedIndex = utteranceIndices[finishedUtterance] ?: return@post
                if (pausedByUser || !_state.value.playing) return@post
                val nextIndex = nextSpeechItemIndex(finishedIndex, items.size)
                if (nextIndex == null) {
                    finishPlayback()
                } else {
                    enqueueItems(startIndex = nextIndex, firstOffset = 0)
                }
            }
        }

        override fun onRangeStart(id: String?, start: Int, end: Int, frame: Int) {
            if (id == activeUtterance && !pausedByUser && end >= lastRangeEnd) {
                itemOffset = (utteranceOffsets[id] ?: 0) + end
                lastRangeEnd = end
            }
        }

        @Deprecated("Deprecated Android API")
        override fun onError(id: String?) {
            if (id == activeUtterance && _state.value.playing) fail()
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
