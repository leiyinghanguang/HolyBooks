package com.kjvbible.reader.tts

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpeechState(
    val initialized: Boolean = false,
    val playing: Boolean = false,
    val paused: Boolean = false,
    val chapterMode: Boolean = false,
    val verse: Int? = null,
    val error: SpeechError? = null,
)

enum class SpeechError { ENGINE, LANGUAGE }

/** Android's installed, offline TTS voices. This app does not request Internet access. */
class OfflineSpeaker(context: Context) {
    private data class Item(val verse: Int, val text: String)

    private var tts: TextToSpeech? = null
    private var items: List<Item> = emptyList()
    private var itemIndex = 0
    private var itemOffset = 0
    private var pausedByUser = false
    private var utteranceNumber = 0L
    private var activeUtterance = ""
    private var itemRangeOffset = 0
    private var lastRangeEnd = 0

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

    fun speakChapter(verses: List<Pair<Int, String>>, languageTag: String, bismillah: String? = null) {
        val rows = if (verses.firstOrNull()?.first == 1 || bismillah.isNullOrBlank()) {
            verses.map { Item(it.first, it.second) }
        } else {
            listOf(Item(1, bismillah)) + verses.map { Item(it.first, it.second) }
        }
        start(rows, languageTag, chapterMode = true)
    }

    fun speakVerse(number: Int, text: String, languageTag: String) {
        start(listOf(Item(number, text)), languageTag, chapterMode = false)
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
        speakCurrentItem()
    }

    private fun speakCurrentItem() {
        val engine = tts ?: return
        val item = items.getOrNull(itemIndex) ?: run {
            stop()
            return
        }
        val text = item.text.substring(itemOffset.coerceIn(0, item.text.length)).trimStart()
        itemRangeOffset = item.text.length - text.length
        lastRangeEnd = 0
        if (text.isEmpty()) {
            itemOffset = 0
            itemIndex++
            speakCurrentItem()
            return
        }
        activeUtterance = "scripture-${++utteranceNumber}"
        _state.value = _state.value.copy(
            playing = true, paused = false, verse = item.verse, error = null,
        )
        val result = engine.speak(text, TextToSpeech.QUEUE_FLUSH, Bundle(), activeUtterance)
        if (result == TextToSpeech.ERROR) fail()
    }

    fun pause() {
        if (!_state.value.playing) return
        // Do not clear the current item or its latest spoken range: resume starts there.
        pausedByUser = true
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
        speakCurrentItem()
    }

    fun stop() {
        activeUtterance = ""
        items = emptyList()
        itemIndex = 0
        itemOffset = 0
        pausedByUser = false
        tts?.stop()
        _state.value = SpeechState(initialized = tts != null && _state.value.initialized)
    }

    private fun fail() {
        stop()
        _state.value = _state.value.copy(error = SpeechError.ENGINE)
    }

    private val progressListener = object : UtteranceProgressListener() {
        override fun onStart(id: String?) = Unit

        override fun onDone(id: String?) {
            if (id != activeUtterance || !_state.value.playing) return
            itemOffset = 0
            itemIndex++
            speakCurrentItem()
        }

        override fun onRangeStart(id: String?, start: Int, end: Int, frame: Int) {
            if (id == activeUtterance && !pausedByUser && end >= lastRangeEnd) {
                itemOffset = itemRangeOffset + end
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
