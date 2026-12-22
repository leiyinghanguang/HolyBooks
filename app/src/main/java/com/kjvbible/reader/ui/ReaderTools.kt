package com.kjvbible.reader.ui

import android.content.Context
import androidx.core.content.edit
import androidx.compose.runtime.*
import com.kjvbible.reader.data.*
import java.text.Normalizer
import java.util.Locale

internal data class Passage(val book: Int, val chapter: Int, val verse: Int = 1) {
    val id
        get() = "$book:$chapter"
}

internal fun parsePassage(
    raw: String,
    books: List<Book>,
    localNames: Map<Int, String> = emptyMap(),
): Passage? {
    fun key(s: String) =
        Normalizer.normalize(s, Normalizer.Form.NFKC)
            .lowercase(Locale.ROOT)
            .replace(Regex("[\\s.·]"), "")
            .map { if (it.isDigit()) it.digitToInt().digitToChar() else it }
            .joinToString("")
    val input =
        key(raw)
            .replace("第", "")
            .replace('章', ':')
            .removeSuffix(":")
            .removeSuffix("节")
            .removeSuffix("節")
    if (books.firstOrNull()?.collectionId == 2) {
        val pair = Regex("""^(\d{1,3}):(\d{1,3})$""").matchEntire(input)
        if (pair != null) {
            val book = books.firstOrNull { it.sort == pair.groupValues[1].toInt() } ?: return null
            return Passage(book.id, 1, pair.groupValues[2].toInt().takeIf { it > 0 } ?: return null)
        }
    }
    val aliases =
        mapOf(
            "约" to 43,
            "約" to 43,
            "约翰福音" to 43,
            "約翰福音" to 43,
            "jn" to 43,
            "創世記" to 1,
            "创" to 1,
            "創" to 1,
            "诗" to 19,
            "詩篇" to 19,
            "ps" to 19,
            "出" to 2,
            "出埃及記" to 2,
            "太" to 40,
            "羅馬書" to 45,
            "羅" to 45,
            "罗" to 45,
        )
    val match = Regex("""^(.+?)(\d{1,3})(?::(\d{1,3}))?$""").matchEntire(input) ?: return null
    val name = match.groupValues[1]
    val book =
        books.firstOrNull { b ->
            b.id == aliases[name] ||
                listOfNotNull(b.name, b.nameZh, b.nameAr, b.abbrev, localNames[b.id]).any {
                    key(it) == name
                }
        } ?: return null
    val ch = match.groupValues[2].toInt()
    val verse = match.groupValues[3].toIntOrNull()
    if (book.collectionId == 2 && verse == null)
        return Passage(book.id, 1, ch.takeIf { it > 0 } ?: return null)
    if (ch !in 1..book.chapters || verse == 0) return null
    return Passage(book.id, ch, verse ?: 1)
}

internal data class Plan(val start: Long, val days: Int, val book: Int = 0) {
    fun list(books: List<Book>) =
        books
            .filter { book == 0 || it.id == book }
            .flatMap { b -> (1..b.chapters).map { c -> Passage(b.id, c) } }

    fun day(total: Int, today: Long): Int {
        val duration = days.coerceIn(1, total.coerceAtLeast(1))
        return (today - start).coerceIn(0L, (duration - 1).toLong()).toInt()
    }

    fun targets(list: List<Passage>, today: Long): List<Passage> {
        if (list.isEmpty()) return emptyList()
        val d = day(list.size, today)
        val n = days.coerceIn(1, list.size)
        return list.subList(d * list.size / n, (d + 1) * list.size / n)
    }
}

internal data class Listening(
    val ref: Passage,
    val source: String,
    val ms: Int,
    val url: String,
    val revision: String,
)

internal class ReaderTools(context: Context) {
    val preferences = context.getSharedPreferences("reading_tools", Context.MODE_PRIVATE)
    private val prefs
        get() = preferences

    var locale by mutableStateOf(prefs.getString("locale", "auto") ?: "auto")
        private set

    fun language(value: String) {
        locale = value
        prefs.edit { putString("locale", value) }
    }

    var discovery by mutableStateOf(prefs.getBoolean("discovery", false))
        private set

    fun discover(value: Boolean) {
        discovery = value
        prefs.edit { putBoolean("discovery", value) }
    }

    var speed by mutableFloatStateOf(prefs.getFloat("speed", 1f))
        private set

    fun playbackRate(value: Float) {
        speed = value.coerceIn(.75f, 2f)
        prefs.edit { putFloat("speed", speed) }
    }

    private var revision by mutableIntStateOf(0)
    val markRevision get() = revision

    fun markedChapters(code: String, book: Int): Map<Int, Int> {
        val prefix = "mark.$code.$book."
        return prefs.all.asSequence()
            .filter { (key, color) -> key.startsWith(prefix) && color is Int && color > 0 }
            .mapNotNull { it.key.removePrefix(prefix).substringBefore('.').toIntOrNull() }
            .groupingBy { it }.eachCount()
    }

    fun refresh() {
        revision++
    }

    fun companion(e: Edition, editions: List<Edition>): Edition? {
        revision
        val code = prefs.getString("compare." + e.code, null)
        return editions.find {
            it.code == code && it.id != e.id && it.collectionId == e.collectionId
        }
    }

    fun compare(e: Edition, other: Edition?) {
        val key = "compare." + e.code
        prefs.edit {
            if (prefs.getString(key, null) != other?.code) remove("order." + e.code)
            putString(key, other?.code)
        }
        refresh()
    }

    fun order(e: Edition): Int {
        revision
        return prefs.getInt("order." + e.code, 0).coerceIn(0, 2)
    }

    fun repeat(e: Edition): Int {
        revision
        return prefs.getInt("repeat." + e.code, 1).coerceIn(1, 5)
    }

    fun sequence(e: Edition, order: Int = order(e), repeat: Int = repeat(e)) {
        prefs.edit {
            putInt("order." + e.code, order)
            putInt("repeat." + e.code, repeat)
        }
        refresh()
    }

    var listeningRevision by mutableIntStateOf(0)
        private set

    fun listening(e: Edition): Listening? {
        listeningRevision
        val p = prefs.getString("heard." + e.code, null)?.split("|", limit = 7) ?: return null
        return runCatching {
                Listening(
                    Passage(p[0].toInt(), p[1].toInt(), p[2].toInt()),
                    p[3],
                    p[4].toInt(),
                    p[6],
                    p[5],
                )
            }
            .getOrNull()
            ?.takeIf { it.revision == e.contentRevision }
    }

    fun save(e: Edition, pos: Listening) {
        val ref = pos.ref
        val entry =
            listOf(ref.book, ref.chapter, ref.verse, pos.source, pos.ms, pos.revision, pos.url)
                .joinToString("|")
        if (prefs.getString("heard." + e.code, null) != entry) {
            prefs.edit { putString("heard." + e.code, entry) }
            listeningRevision++
        }
    }

    private fun mark(code: String, book: Int, chapter: Int, verse: Int) =
        "mark.$code.$book.$chapter.$verse"

    fun color(code: String, verse: Verse): Int {
        revision
        return prefs.getInt(mark(code, verse.bookId, verse.chapter, verse.verse), 0)
    }

    fun highlight(e: Edition, rows: List<Verse>, color: Int) {
        prefs.edit {
            for (v in rows) {
                val k = mark(e.code, v.bookId, v.chapter, v.verse)
                if (color == 0) remove(k) else putInt(k, color)
            }
        }
        refresh()
    }

    fun plan(code: String): Plan? {
        revision
        val s = prefs.getString("plan.$code", null)?.split('/') ?: return null
        return runCatching { Plan(s[0].toLong(), s[1].toInt(), s[2].toInt()) }.getOrNull()
    }

    fun plan(code: String, plan: Plan?) {
        prefs.edit {
            putString(
                "plan.$code",
                plan?.let { listOf(it.start, it.days, it.book).joinToString("/") },
            )
            remove("read.$code")
        }
        refresh()
    }

    fun read(code: String): Set<String> {
        revision
        return prefs.getStringSet("read.$code", emptySet()).orEmpty()
    }

    fun check(code: String, ref: Passage) {
        val done = read(code)
        prefs.edit {
            putStringSet("read.$code", if (ref.id in done) done - ref.id else done + ref.id)
        }
        refresh()
    }
}

internal fun practiceSteps(
    e: Edition,
    verse: Verse,
    other: Edition?,
    translation: Verse?,
    order: Int,
    count: Int,
): List<Pair<Edition, Verse>> {
    val main = (e to verse).takeIf { verse.text.isNotBlank() }
    val alt =
        if (
            order != 0 &&
                other != null &&
                other.collectionId == e.collectionId &&
                translation != null &&
                translation.bookId == verse.bookId &&
                translation.chapter == verse.chapter &&
                translation.verse == verse.verse &&
                translation.text.isNotBlank()
        )
            other to translation
        else null
    val pair = if (order == 2) listOfNotNull(alt, main) else listOfNotNull(main, alt)
    return buildList { repeat(count.coerceIn(1, 5)) { addAll(pair) } }
}
