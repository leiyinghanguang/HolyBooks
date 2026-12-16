package com.kjvbible.reader.tts

import android.app.Application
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
}
