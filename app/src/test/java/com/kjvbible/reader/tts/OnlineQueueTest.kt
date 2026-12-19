package com.kjvbible.reader.tts

import android.os.Looper
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kjvbible.reader.data.OnlineChapter
import java.time.Duration
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowMediaPlayer
import org.robolectric.shadows.util.DataSource

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class OnlineQueueTest {
    private val url = "https://example.org/chapter.mp3"
    private val players = mutableListOf<ShadowMediaPlayer>()
    private var failures = 0
    private var completed = 0
    private val speaker = OnlineChapterSpeaker { failures++ }
    private val state get() = speaker.state.value
    private fun advance(ms: Long) = shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(ms))

    @Before
    fun setUp() {
        ShadowMediaPlayer.setCreateListener { _, player -> players.add(player) }
        ShadowMediaPlayer.addMediaInfo(DataSource.toDataSource(url), ShadowMediaPlayer.MediaInfo(3000, 1))
    }

    @After
    fun tearDown() {
        speaker.close()
        ShadowMediaPlayer.setCreateListener(null)
    }

    @Test
    fun sharedFileChangesHighlightWithoutRestartingAndRespectsPause() {
        val before = OnlineChapter(43, 7, url, listOf(0, 500), endMs = 1000)
        val after = OnlineChapter(43, 8, url, listOf(1000), firstVerse = 1)
        speaker.play(listOf(before, after), "web") { completed++ }
        advance(700)
        assertEquals(7, state.chapter)
        assertEquals(2, state.verse)
        speaker.pause()
        advance(2000)
        assertTrue(state.paused)
        assertEquals(7, state.chapter)
        speaker.resume()
        advance(500)
        assertEquals(8, state.chapter)
        assertEquals(1, state.verse)
        assertEquals(1, players.size)
        assertEquals(0, failures)
        advance(2500)
        assertEquals(1, completed)
        assertFalse(state.playing)
    }

    @Test
    fun earlyEndHandsOffOnceAndStopCancelsLaterCallbacks() {
        val part = OnlineChapter(44, 3, url, listOf(0, 300), endMs = 800)
        speaker.play(listOf(part), "web") { completed++ }
        advance(1000)
        assertEquals(1, completed)
        assertFalse(state.playing)
        speaker.play(listOf(part), "web") { completed++ }
        advance(200)
        speaker.stop()
        advance(12000)
        assertEquals(1, completed)
        assertEquals(0, failures)
        assertNull(state.verse)
    }

    @Test
    fun directSeekAndSourceOverrideDoNotLeakToFollowingSegment() {
        val alternative = OnlineChapter(26, 28, url, listOf(0, 2200), sourceOverride = "kjv")
        val next = OnlineChapter(26, 29, url, listOf(400, 1800), firstVerse = 1)
        speaker.play(listOf(alternative, next), "kjv_music", 2) { completed++ }
        assertEquals(2, speaker.fallbackVerse())
        advance(200)
        assertEquals("kjv", state.remoteSource)
        assertEquals(2, state.verse)
        advance(1000)
        assertEquals(29, state.chapter)
        assertEquals(1, state.verse)
        assertEquals("kjv_music", state.remoteSource)
        assertEquals(1, speaker.fallbackVerse())
        assertEquals(0, failures)
    }
}
