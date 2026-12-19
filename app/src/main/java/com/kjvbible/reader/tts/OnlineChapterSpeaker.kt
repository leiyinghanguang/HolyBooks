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
    private var startVerse: Int? = null
    private var player: MediaPlayer? = null
    private var generation = 0
    private val progressHandler = Handler(Looper.getMainLooper())
    private val prepareTimeout = Runnable {
        if (_state.value.loading) onFailure()
    }
    private val progress = object : Runnable {
        override fun run() {
            val current = player ?: return
            val starts = items.getOrNull(itemIndex)?.verseStartMs.orEmpty()
            if (!_state.value.playing || starts.isEmpty()) return
            val verse = spokenVerseAt(starts, current.currentPosition)
            if (verse != _state.value.verse) _state.value = _state.value.copy(verse = verse)
            progressHandler.postDelayed(this, PROGRESS_INTERVAL_MS)
        }
    }

    fun play(chapters: List<OnlineChapter>, source: String, startVerse: Int? = null) {
        stop()
        if (chapters.isEmpty()) return
        items = chapters
        itemIndex = 0
        this.source = source
        this.startVerse = startVerse
        startCurrent()
    }

    private fun beginPlayback(media: MediaPlayer, item: OnlineChapter, token: Int, positionMs: Int) {
        if (token != generation || media !== player) return
        progressHandler.removeCallbacks(prepareTimeout)
        media.start()
        _state.value = _state.value.copy(
            loading = false,
            playing = true,
            paused = false,
            verse = spokenVerseAt(item.verseStartMs, positionMs),
        )
        if (item.verseStartMs.isNotEmpty()) progressHandler.postDelayed(progress, PROGRESS_INTERVAL_MS)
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
                val seekMs = if (itemIndex == 0) onlineSeekMs(item.verseStartMs, startVerse) else 0
                if (seekMs > 0) {
                    prepared.setOnSeekCompleteListener { sought ->
                        if (token != generation || sought !== player) return@setOnSeekCompleteListener
                        beginPlayback(sought, item, token, seekMs)
                    }
                    prepared.seekTo(seekMs.toLong(), MediaPlayer.SEEK_PREVIOUS_SYNC)
                } else {
                    beginPlayback(prepared, item, token, 0)
                }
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

    /** Read before stop() resets the queue. Only the initial seek owns the requested verse. */
    internal fun fallbackVerse(): Int? =
        onlineFallbackVerse(itemIndex, _state.value, startVerse)

    fun pause() {
        if (!_state.value.playing) return
        progressHandler.removeCallbacks(progress)
        player?.pause()
        _state.value = _state.value.copy(playing = false, paused = true)
    }

    fun resume() {
        if (!_state.value.paused) return
        player?.start()
        _state.value = _state.value.copy(playing = true, paused = false)
        progressHandler.post(progress)
    }

    private fun releasePlayer() {
        progressHandler.removeCallbacks(progress)
        player?.setOnPreparedListener(null)
        player?.setOnSeekCompleteListener(null)
        player?.setOnCompletionListener(null)
        player?.setOnErrorListener(null)
        player?.release()
        player = null
    }

    fun stop() {
        generation++
        progressHandler.removeCallbacks(prepareTimeout)
        releasePlayer()
        items = emptyList()
        itemIndex = 0
        startVerse = null
        _state.value = SpeechState(initialized = true)
    }

    fun close() = stop()

    private companion object {
        const val PREPARE_TIMEOUT_MS = 10_000L
        const val PROGRESS_INTERVAL_MS = 100L
    }
}

/** Seek position for the first chapter when playback starts from a selected verse. */
internal fun onlineSeekMs(verseStartMs: List<Int?>, startVerse: Int?): Int =
    if (startVerse == null) 0 else verseStartMs.getOrNull(startVerse - 1) ?: 0

internal fun spokenVerseAt(verseStartMs: List<Int?>, positionMs: Int): Int? {
    var verse: Int? = null
    for (index in verseStartMs.indices) {
        val start = verseStartMs[index] ?: continue
        if (start > positionMs) break
        verse = index + 1
    }
    return verse
}

internal fun onlineFallbackVerse(itemIndex: Int, state: SpeechState, requested: Int?): Int? =
    if (itemIndex == 0 && state.loading) requested else state.verse
