package com.kjvbible.reader.tts

import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import com.kjvbible.reader.data.OnlineChapter
import com.kjvbible.reader.data.AudioShelf
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Sequential chapter streaming with optional verse timestamps and no GitHub API calls. */
internal class OnlineChapterSpeaker(
    private val shelf: AudioShelf? = null,
    private val onFailure: () -> Unit,
) {
    private val _state = MutableStateFlow(SpeechState(initialized = true))
    val state: StateFlow<SpeechState> = _state.asStateFlow()

    internal var localFile: (String) -> String? = { shelf?.resolve(it) }
    private var pending: Job? = null
    internal var onBoundary: (Int, Int) -> Boolean = { _, _ -> false }
    private var rate=1f
    private var restoreMs=0
    internal fun offset():Pair<String,Int>? {
        val current=player ?: return null
        val item=items.getOrNull(itemIndex) ?: return null
        return runCatching { item.url to current.currentPosition }.getOrNull()
    }

    internal fun playbackRate(value:Float) {
        rate=value.coerceIn(.75f,2f)
        if (state.value.playing) player?.let(::applyRate)
    }
    private fun applyRate(p: MediaPlayer) {
        try {
            p.playbackParams = android.media.PlaybackParams().setPitch(1f).setSpeed(rate)
        } catch (_: IllegalArgumentException) {
            // The device decoder can reject a requested rate. Preserve playback at its current speed.
        } catch (_: IllegalStateException) {
            // A concurrent transition may have released this item.
        }
    }
    private var items: List<OnlineChapter> = emptyList()
    private var itemIndex = 0
    private var source = "rock"
    private var startVerse: Int? = null
    private var player: MediaPlayer? = null
    private var onComplete: (() -> Unit)? = null
    private var generation = 0
    private val progressHandler = Handler(Looper.getMainLooper())
    private val prepareTimeout = Runnable {
        if (_state.value.loading) onFailure()
    }
    private val progress = object : Runnable {
        override fun run() {
            val current = player ?: return
            if (!_state.value.playing) return
            val item = items.getOrNull(itemIndex) ?: return
            val position = current.currentPosition
            if (item.endMs != null && position >= item.endMs) {
                val next = items.getOrNull(itemIndex + 1)
                if (next!=null && onBoundary(next.bookId,next.chapter)) { stop(); return }
                if (next != null && sharesRecordingBoundary(item, next)) {
                    // Continue the same file seamlessly when only the printed chapter changes.
                    itemIndex++
                    _state.value = _state.value.copy(
                        bookId = next.bookId, chapter = next.chapter, remoteSource = next.sourceOverride ?: source,
                        verse = spokenVerseAt(next.verseStartMs, position),
                    )
                    progressHandler.postDelayed(this, PROGRESS_INTERVAL_MS)
                } else {
                    advance()
                }
                return
            }
            val verse = spokenVerseAt(item.verseStartMs, position)
            if (verse != _state.value.verse) _state.value = _state.value.copy(verse = verse)
            val delay = item.endMs?.let { ((it - position) / rate).toLong().coerceIn(1L, PROGRESS_INTERVAL_MS) }
            progressHandler.postDelayed(this, delay ?: PROGRESS_INTERVAL_MS)
        }
    }

    internal fun resumeAt(ms:Int) { restoreMs=ms.coerceAtLeast(0) }
    fun play(
        chapters: List<OnlineChapter>,
        source: String,
        startVerse: Int? = null,
        onComplete: (() -> Unit)? = null,
    ) {
        val resume=restoreMs
        stop()
        restoreMs=resume
        if (chapters.isEmpty()) return
        items = chapters
        itemIndex = 0
        this.source = source
        this.startVerse = startVerse
        this.onComplete = onComplete
        startCurrent()
    }

    private fun advance() {
        releasePlayer()
        itemIndex++
        val next=items.getOrNull(itemIndex)
        if (next!=null && onBoundary(next.bookId,next.chapter)) { stop(); return }
        if (itemIndex < items.size) {
            startCurrent()
        } else {
            val finished = onComplete
            stop()
            finished?.invoke()
        }
    }

    private fun beginPlayback(media: MediaPlayer, item: OnlineChapter, token: Int, positionMs: Int) {
        if (token != generation || media !== player) return
        progressHandler.removeCallbacks(prepareTimeout)
        media.start()
        if (rate!=1f) applyRate(media)
        _state.value = _state.value.copy(
            loading = false,
            playing = true,
            paused = false,
            verse = spokenVerseAt(item.verseStartMs, positionMs),
        )
        if (item.verseStartMs.isNotEmpty() || item.endMs != null) progressHandler.postDelayed(progress, PROGRESS_INTERVAL_MS)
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
            remoteSource = item.sourceOverride ?: source,
        )
        val local = localFile(item.url)
        if (local != null || item.byteRange == null) {
            prepare(item, token, local ?: item.url)
            return
        }
        progressHandler.postDelayed(prepareTimeout, RANGE_TIMEOUT_MS)
        pending = CoroutineScope(Dispatchers.Main).launch {
            try {
                val path = requireNotNull(shelf).streamedChapter(item)
                if (token == generation) prepare(item, token, path)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (token == generation) onFailure()
            }
        }
    }

    private fun prepare(item: OnlineChapter, token: Int, path: String) {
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
            media.setDataSource(path)
            media.setOnPreparedListener { prepared ->
                if (token != generation || prepared !== player) return@setOnPreparedListener
                val initial = item.seekPosition(itemIndex, startVerse)
                val seekMs = if (itemIndex==0 && restoreMs>=initial &&
                    restoreMs < (item.endMs ?: prepared.duration) &&
                    spokenVerseAt(item.verseStartMs,restoreMs)==startVerse) restoreMs else initial
                restoreMs=0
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
                advance()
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
            ?: items.getOrNull(itemIndex)?.let { item ->
                // A borrowed opening verse may already have played in the previous file.
                item.firstVerse ?: item.verseStartMs.indexOfFirst { it != null }.takeIf { it > 0 }?.plus(1)
            }

    fun pause() {
        if (!_state.value.playing) return
        progressHandler.removeCallbacks(progress)
        player?.pause()
        _state.value = _state.value.copy(playing = false, paused = true)
    }

    fun resume() {
        if (!_state.value.paused) return
        player?.start()
        player?.let(::applyRate)
        _state.value = _state.value.copy(playing = true, paused = false)
        progressHandler.post(progress)
    }

    private fun releasePlayer() {
        pending?.cancel()
        pending = null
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
        restoreMs=0
        items = emptyList()
        itemIndex = 0
        startVerse = null
        onComplete = null
        _state.value = SpeechState(initialized = true)
    }

    fun close() = stop()

    private companion object {
        const val PREPARE_TIMEOUT_MS = 10_000L
        const val RANGE_TIMEOUT_MS = 45_000L
        const val PROGRESS_INTERVAL_MS = 100L
    }
}

/** A segment in a neighbouring MP3 can start mid-file even during continuous playback. */
internal fun OnlineChapter.seekPosition(index: Int, requested: Int?): Int =
    onlineSeekMs(verseStartMs, requested?.takeIf { index == 0 } ?: firstVerse)

internal fun sharesRecordingBoundary(current: OnlineChapter, next: OnlineChapter): Boolean =
    current.url == next.url && current.endMs != null && current.endMs == next.seekPosition(1, null)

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
