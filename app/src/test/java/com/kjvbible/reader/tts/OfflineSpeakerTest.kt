package com.kjvbible.reader.tts

import android.app.Application
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.Voice
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.kjvbible.reader.data.Verse
import java.util.Locale
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowTextToSpeech

@RunWith(AndroidJUnit4::class)
@Config(sdk = [35])
class OfflineSpeakerTest {
    private lateinit var speaker: OfflineSpeaker

    @Before
    fun setUp() {
        ShadowTextToSpeech.reset()
        ShadowTextToSpeech.addLanguageAvailability(Locale.ENGLISH)
        ShadowTextToSpeech.addVoice(
            Voice(
                "offline-english",
                Locale.ENGLISH,
                Voice.QUALITY_NORMAL,
                Voice.LATENCY_NORMAL,
                false,
                emptySet(),
            ),
        )
        speaker = OfflineSpeaker(ApplicationProvider.getApplicationContext<Application>())
        val engine = ShadowTextToSpeech.getLastTextToSpeechInstance()
        Shadows.shadowOf(engine).onInitListener.onInit(TextToSpeech.SUCCESS)
    }

    @After
    fun tearDown() {
        speaker.close()
        ShadowTextToSpeech.reset()
    }

    @Test
    fun completedLastVerseStartsFirstVerseOfNextBook() {
        val verses = listOf(
            Verse(32, 4, 1, "Jonah four one", false),
            Verse(32, 4, 2, "Jonah four two", false),
            Verse(33, 1, 1, "Micah one one", false),
        )
        speaker.speakChapter(verses, "en", startBookId = 32, startChapter = 4)
        val engine = ShadowTextToSpeech.getLastTextToSpeechInstance()
        val shadow = Shadows.shadowOf(engine)
        ShadowLooper.idleMainLooper()
        assertEquals(
            listOf("Jonah four one", "Jonah four two", "Micah one one"),
            shadow.spokenTextList.toList(),
        )
    }

    @Test
    fun selectedLastVerseAlsoContinuesIntoNextBook() {
        val verses = listOf(
            Verse(32, 4, 1, "Jonah four one", false),
            Verse(32, 4, 2, "Jonah four two", false),
            Verse(33, 1, 1, "Micah one one", false),
        )
        speaker.speakFromVerse(
            verses = verses,
            languageTag = "en",
            startBookId = 32,
            startChapter = 4,
            startVerse = 2,
        )
        val shadow = Shadows.shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        ShadowLooper.idleMainLooper()
        assertEquals(listOf("Jonah four two", "Micah one one"), shadow.spokenTextList.toList())
    }

    private val passage = listOf(
        Verse(44, 3, 9, "One two three", false),
        Verse(44, 3, 10, "Four five", false),
    )

    @Test
    fun supplementSpeaksExactlyTheProvidedPassageAndCompletesOnceOnMain() {
        val results = mutableListOf<Boolean>()
        val shadow = Shadows.shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        speaker.speakSupplement(passage, "en") {
            assertEquals(Looper.getMainLooper(), Looper.myLooper())
            results += it
        }
        assertEquals(9, speaker.state.value.verse)
        ShadowLooper.idleMainLooper()
        shadow.utteranceProgressListener.onDone("scripture-2")
        ShadowLooper.idleMainLooper()
        assertEquals(passage.map { it.text }, shadow.spokenTextList.toList())
        assertEquals(listOf(true), results)
        assertEquals(false, speaker.state.value.playing)
    }

    @Test
    fun supplementFailsOnceOnEmptyPassageUnsupportedLanguageOrInitFailure() {
        val results = mutableListOf<Boolean>()
        speaker.speakSupplement(emptyList(), "en") { results += it }
        ShadowLooper.idleMainLooper()
        speaker.speakSupplement(passage, "ar") { results += it }
        ShadowLooper.idleMainLooper()
        assertEquals(SpeechError.LANGUAGE, speaker.state.value.error)
        val shadow = Shadows.shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        shadow.onInitListener.onInit(TextToSpeech.ERROR)
        speaker.speakSupplement(passage, "en") { results += it }
        ShadowLooper.idleMainLooper()
        assertEquals(SpeechError.ENGINE, speaker.state.value.error)
        assertEquals(listOf(false, false, false), results)
        assertEquals(emptyList<String>(), shadow.spokenTextList.toList())
    }

    @Test
    fun supplementIgnoresLateEventsAfterAnEngineError() {
        val results = mutableListOf<Boolean>()
        val shadow = Shadows.shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        speaker.speakSupplement(passage, "en") { results += it }
        shadow.utteranceProgressListener.onError("scripture-1", TextToSpeech.ERROR)
        shadow.utteranceProgressListener.onDone("scripture-1")
        ShadowLooper.idleMainLooper()
        assertEquals(listOf(false), results)
        assertEquals(listOf("One two three"), shadow.spokenTextList.toList())
    }

    @Test
    fun stopAndReplacementCancelSupplementsIncludingPendingCompletion() {
        val results = mutableListOf<Boolean>()
        speaker.speakSupplement(passage, "en") { results += it }
        speaker.stop()
        speaker.speakSupplement(emptyList(), "en") { results += it }
        speaker.speakSupplement(passage, "en") { results += it }
        speaker.speakFromVerse(passage, "en", 44, 3, 10)
        ShadowLooper.idleMainLooper()
        assertEquals(emptyList<Boolean>(), results)
    }

    @Test
    fun pauseResumesAtCurrentWordAndIgnoresCallbacksFromEarlierUtterances() {
        val results = mutableListOf<Boolean>()
        val shadow = Shadows.shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        val listener = shadow.utteranceProgressListener
        speaker.speakSupplement(passage.take(1), "en") { results += it }
        listener.onRangeStart("scripture-1", 4, 7, 0)
        speaker.pause()
        ShadowLooper.idleMainLooper()
        assertEquals(emptyList<Boolean>(), results)
        speaker.resume()
        listener.onStop("scripture-1", true)
        listener.onDone("scripture-1")
        listener.onRangeStart("scripture-2", 4, 9, 0)
        speaker.pause()
        speaker.resume()
        ShadowLooper.idleMainLooper()
        assertEquals(listOf("One two three", "two three", "three"), shadow.spokenTextList.toList())
        assertEquals(listOf(true), results)
    }
}
