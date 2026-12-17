package com.kjvbible.reader.tts

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.kjvbible.reader.data.OnlineChapter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Sequential chapter streaming with optional verse timestamps and no GitHub API calls. */
class OnlineChapterSpeaker(private val onFailure: () -> Unit) {
    private val _state = MutableStateFlow(SpeechState(initialized = true))
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    private var items: List<OnlineChapter> = emptyList()
    private var itemIndex = 0
    private var source = "rock"
    private var player: MediaPlayer? = null
    private var generation = 0
    private val progressHandler = Handler(Looper.getMainLooper())
    private val prepareTimeout = Runnable {
        if (_state.value.loading) onFailure()
    }
    private val progress = object : Runnable {
        override fun run() {
            if (items.isEmpty()) return
            val current = player
            if (_state.value.playing && current != null) {
                val starts = items.getOrNull(itemIndex)?.verseStartMs.orEmpty()
                if (starts.isNotEmpty()) {
                    _state.value = _state.value.copy(
                        verse = spokenVerseAt(starts, current.currentPosition),
                    )
                }
            }
            progressHandler.postDelayed(this, 200)
        }
    }

    fun play(chapters: List<OnlineChapter>, source: String) {
        stop()
        if (chapters.isEmpty()) return
        items = chapters
        itemIndex = 0
        this.source = source
        progressHandler.post(progress)
        startCurrent()
    }

    private fun startCurrent() {
        val item = items.getOrNull(itemIndex) ?: run { stop(); return }
        val token = generation
        _state.value = SpeechState(
            initialized = true,
            loading = true,
            chapterMode = true,
            bookId = item.bookId,
            chapter = item.chapter,
            verse = if (item.verseStartMs.isEmpty()) null else 1,
            remote = true,
            remoteSource = source,
        )
        val media = MediaPlayer()
        player = media
        try {
            progressHandler.removeCallbacks(prepareTimeout)
            progressHandler.postDelayed(prepareTimeout, PREPARE_TIMEOUT_MS)
            media.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build(),
            )
            media.setDataSource(item.url)
            media.setOnPreparedListener { prepared ->
                if (token != generation || prepared !== player) return@setOnPreparedListener
                progressHandler.removeCallbacks(prepareTimeout)
                prepared.start()
                _state.value = _state.value.copy(loading = false, playing = true, paused = false)
            }
            media.setOnCompletionListener { completed ->
                if (token != generation || completed !== player) return@setOnCompletionListener
                releasePlayer()
                itemIndex++
                startCurrent()
            }
            media.setOnErrorListener { failed, _, _ ->
                if (token == generation && failed === player) onFailure()
                true
            }
            media.prepareAsync()
        } catch (_: Exception) {
            if (token == generation) onFailure()
        }
    }

    fun pause() {
        if (!_state.value.playing) return
        player?.pause()
        _state.value = _state.value.copy(playing = false, paused = true)
    }

    fun resume() {
        if (!_state.value.paused) return
        player?.start()
        _state.value = _state.value.copy(playing = true, paused = false)
    }

    private fun releasePlayer() {
        player?.setOnPreparedListener(null)
        player?.setOnCompletionListener(null)
        player?.setOnErrorListener(null)
        player?.release()
        player = null
    }

    fun stop() {
        generation++
        progressHandler.removeCallbacks(progress)
        progressHandler.removeCallbacks(prepareTimeout)
        releasePlayer()
        items = emptyList()
        itemIndex = 0
        _state.value = SpeechState(initialized = true)
    }

    fun close() = stop()

    private companion object {
        const val PREPARE_TIMEOUT_MS = 10_000L
    }
}

internal fun spokenVerseAt(verseStartMs: List<Int>, positionMs: Int): Int? {
    if (verseStartMs.isEmpty()) return null
    var verse = 1
    for (index in verseStartMs.indices) {
        if (verseStartMs[index] <= positionMs) verse = index + 1 else break
    }
    return verse
}
