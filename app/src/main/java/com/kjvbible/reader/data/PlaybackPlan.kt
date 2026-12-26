package com.kjvbible.reader.data

/** Map physical recordings to logical verses. A chapter can span more than one file. */
internal class PlaybackPlan(
    private val cuv: CuvAudioCatalog,
    private val kjv: KjvAudioCatalog,
    private val web: WebAudioCatalog,
    private val english: EnglishBibleAudio,
) {
    // Build each queue once. Subsequent seeks and alternate recordings share the same timings.
    private val music by lazy { chinese("music", 341_200) }
    private val rock by lazy { chinese("rock", 349_780) }
    private val shepherd by lazy { chinese("shepherd", 386_320) }
    private val standard by lazy { kjv.chapters(1, 1) }
    private val softMusic by lazy {
        val incomplete = setOf(12 to 12, 20 to 23, 23 to 49, 26 to 27, 26 to 28)
        kjv.chapters("kjv_music", 1, 1).map { item ->
            if ((item.bookId to item.chapter) in incomplete) {
                standard.recording(item.bookId, item.chapter).copy(sourceOverride = "kjv")
            } else item
        }
    }
    private val williams by lazy { englishWeb(web.chapters(1, 1)) }

    fun chapters(source: String, bookId: Int, chapter: Int, startVerse: Int? = null): List<OnlineChapter> {
        val queue = when (source) {
            "rock" -> rock
            "shepherd" -> shepherd
            "music" -> music
            "kjv" -> standard
            "kjv_music" -> softMusic
            "web" -> williams
            "asv" -> english.asv
            "ylt" -> english.ylt
            else -> return emptyList()
        }
        val index = queue.indexOfFirst { item ->
            item.bookId == bookId && item.chapter == chapter &&
                (startVerse == null || item.deviceVerses?.contains(startVerse) == true ||
                    item.verseStartMs.getOrNull(startVerse - 1) != null)
        }
        return if (index < 0) emptyList() else queue.subList(index, queue.size)
    }

    private fun List<OnlineChapter>.recording(book: Int, chapter: Int) =
        first { it.bookId == book && it.chapter == chapter }

    private fun chinese(source: String, splitMs: Int): List<OnlineChapter> = buildList {
        for (item in cuv.chapters(source, 1, 1)) {
            when {
                item.bookId == 2 && item.chapter == 16 && source != "music" ->
                    add(music.recording(2, 16).copy(sourceOverride = "music"))
                item.bookId == 6 && item.chapter == 7 && source == "shepherd" ->
                    add(rock.recording(6, 7).copy(sourceOverride = "rock"))
                item.bookId == 13 && item.chapter == 21 -> splitLastVerse(item, splitMs)
                else -> add(item)
            }
        }
    }

    // The next chapter's first verse was recorded at the end of this file.
    private fun MutableList<OnlineChapter>.splitLastVerse(item: OnlineChapter, splitMs: Int) {
        add(item.copy(endMs = splitMs))
        add(item.copy(chapter = item.chapter + 1, firstVerse = 1, verseStartMs = listOf(splitMs)))
    }

    private fun englishWeb(raw: List<OnlineChapter>): List<OnlineChapter> = buildList {
        for (item in raw) {
            when (item.bookId to item.chapter) {
                41 to 8 -> splitLastVerse(item, 241_760)
                43 to 7 -> splitLastVerse(item, 320_900)
                45 to 14 -> {
                    add(item.copy(verseStartMs = item.verseStartMs.take(23)))
                    add(item.copy(
                        url = raw.recording(45, 16).url, firstVerse = 24,
                        verseStartMs = List(23) { null } + listOf(160_100, 170_260, 180_060),
                    ))
                }
                45 to 16 -> add(item.copy(endMs = 160_100))
                47 to 1 -> {
                    add(item.copy(verseStartMs = item.verseStartMs.take(20)))
                    add(item.copy(
                        url = raw.recording(47, 2).url, firstVerse = 21, endMs = 23_300,
                        verseStartMs = List(20) { null } + listOf(500, 5_300, 10_100, 15_600),
                    ))
                }
                47 to 2 -> add(item.copy(firstVerse = 1))
                2 to 18 -> deviceGap(item, 26..27, 242_500)
                26 to 22 -> deviceGap(item, 22..22, 186_800)
                44 to 3 -> deviceGap(item, 9..9, 49_900)
                else -> add(item)
            }
        }
    }

    private fun MutableList<OnlineChapter>.deviceGap(item: OnlineChapter, gap: IntRange, endMs: Int) {
        val times = item.verseStartMs
        add(item.copy(verseStartMs = times.take(gap.first - 1), endMs = endMs))
        // Preserve the partial recording of Exodus 18:26 for devices without an offline voice.
        add(item.copy(
            verseStartMs = times.mapIndexed { i, t -> if (i + 1 in gap) t else null },
            firstVerse = gap.firstOrNull { times.getOrNull(it - 1) != null },
            deviceVerses = gap,
        ))
        if (gap.last < times.size) {
            add(item.copy(
                verseStartMs = times.mapIndexed { i, t -> if (i < gap.last) null else t },
                firstVerse = gap.last + 1,
            ))
        }
    }
}
