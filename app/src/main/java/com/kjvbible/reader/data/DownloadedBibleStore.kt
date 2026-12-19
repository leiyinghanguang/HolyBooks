package com.kjvbible.reader.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.CancellationSignal
import android.util.JsonReader
import java.io.File

/** User-installed translations live apart from both the bundled library and bookmarks. */
class DownloadedBibleStore(context: Context) {
    private val helper = Helper(context.applicationContext)
    private val db: SQLiteDatabase get() = helper.writableDatabase

    fun close() = helper.close()

    fun hasVersion(versionId: Int): Boolean = db.rawQuery(
        "SELECT 1 FROM downloaded_editions WHERE primary_version_id=?",
        arrayOf(versionId.toString()),
    ).use { it.moveToFirst() }

    fun editions(): List<Edition> = db.rawQuery(
        "SELECT id,code,name,short_name,language,primary_version_id,sort,content_revision " +
            "FROM downloaded_editions ORDER BY sort",
        null,
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                add(
                    Edition(
                        id = c.getInt(0),
                        code = c.getString(1),
                        collectionId = 1,
                        name = c.getString(2),
                        shortName = c.getString(3),
                        language = c.getString(4),
                        primaryVersionId = c.getInt(5),
                        secondaryVersionId = null,
                        sort = c.getInt(6),
                        contentRevision = c.getString(7),
                        revisedAt = "",
                        revisionNote = "Downloaded edition",
                    ),
                )
            }
        }
    }

    fun books(versionId: Int): List<Book> = db.rawQuery(
        "SELECT book_id,name,abbrev,chapters,verse_count,sort FROM downloaded_books " +
            "WHERE version_id=? ORDER BY sort",
        arrayOf(versionId.toString()),
    ).use { c ->
        buildList {
            while (c.moveToNext()) {
                Book(
                    id = c.getInt(0),
                    collectionId = 1,
                    name = c.getString(1),
                    nameZh = null,
                    nameAr = null,
                    abbrev = c.getString(2),
                    chapters = c.getInt(3),
                    verseCount = c.getInt(4),
                    sort = c.getInt(5),
                ).let(::add)
            }
        }
    }

    fun chapter(versionId: Int, bookId: Int, chapter: Int): List<Verse> = verses(
        versionId = versionId,
        where = "book_id=? AND chapter=?",
        args = arrayOf(bookId.toString(), chapter.toString()),
        order = "verse",
    )

    fun bookVerses(versionId: Int, bookId: Int): List<Verse> = verses(
        versionId = versionId,
        where = "book_id=?",
        args = arrayOf(bookId.toString()),
        order = "chapter,verse",
    )

    fun versionVerses(versionId: Int): List<Verse> = verses(
        versionId = versionId,
        where = "",
        args = emptyArray(),
        order = "book_id,chapter,verse",
    )

    private fun verses(versionId: Int, where: String, args: Array<String>, order: String): List<Verse> {
        val condition = if (where.isEmpty()) "" else " AND $where"
        return db.rawQuery(
            "SELECT book_id,chapter,verse,text FROM downloaded_verses " +
                "WHERE version_id=?$condition ORDER BY $order",
            arrayOf(versionId.toString(), *args),
        ).use { c ->
            buildList {
                while (c.moveToNext()) add(Verse(c.getInt(0), c.getInt(1), c.getInt(2), c.getString(3), false))
            }
        }
    }

    fun currentText(versionId: Int, bookId: Int, chapter: Int, verse: Int): String? = db.rawQuery(
        "SELECT text FROM downloaded_verses WHERE version_id=? AND book_id=? AND chapter=? AND verse=?",
        arrayOf(versionId.toString(), bookId.toString(), chapter.toString(), verse.toString()),
    ).use { c -> if (c.moveToFirst()) c.getString(0) else null }

    fun searchCount(
        versionId: Int,
        match: String,
        bookId: Int?,
        chapter: Int?,
        signal: CancellationSignal? = null,
    ): Int {
        val filter = filter(versionId, match, bookId, chapter)
        return db.rawQuery(
            "SELECT COUNT(*) FROM downloaded_fts f JOIN downloaded_verses v ON v.id=f.rowid ${filter.where}",
            filter.args,
            signal,
        ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }
    }

    fun searchHits(
        versionId: Int,
        match: String,
        offset: Int,
        limit: Int,
        bookId: Int?,
        chapter: Int?,
        afterId: Long? = null,
        signal: CancellationSignal? = null,
    ): List<SearchHit> {
        val filter = filter(versionId, match, bookId, chapter)
        var where = filter.where
        val args = filter.args.toMutableList()
        if (afterId != null) {
            where += " AND f.rowid > ?"
            args += afterId.toString()
        }
        args += limit.coerceIn(1, 200).toString()
        args += (if (afterId == null) offset.coerceAtLeast(0) else 0).toString()
        return db.rawQuery(
            "SELECT v.id,v.book_id,b.name,v.chapter,v.verse,v.text " +
                "FROM downloaded_fts f JOIN downloaded_verses v ON v.id=f.rowid " +
                "JOIN downloaded_books b ON b.version_id=v.version_id AND b.book_id=v.book_id " +
                "$where ORDER BY f.rowid LIMIT ? OFFSET ?",
            args.toTypedArray(),
            signal,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(SearchHit(c.getInt(1), c.getString(2), null, c.getInt(3), c.getInt(4), c.getString(5), rowId = c.getLong(0)))
                }
            }
        }
    }

    private data class Filter(val where: String, val args: Array<String>)

    private fun filter(versionId: Int, match: String, bookId: Int?, chapter: Int?): Filter {
        var where = "WHERE f.search_text MATCH ? AND v.version_id=?"
        val args = mutableListOf(match, versionId.toString())
        if (bookId != null) {
            where += " AND v.book_id=?"
            args += bookId.toString()
        }
        if (chapter != null) {
            where += " AND v.chapter=?"
            args += chapter.toString()
        }
        return Filter(where, args.toTypedArray())
    }

    fun importVersion(remote: RemoteBibleVersion, commit: String, source: File): Edition {
        editions().firstOrNull { it.code == remote.code }?.let { return it }
        val editionId = db.rawQuery("SELECT MAX(id) FROM downloaded_editions", null).use { c ->
            if (c.moveToFirst() && !c.isNull(0)) maxOf(1_000, c.getInt(0) + 1) else 1_000
        }
        val versionId = editionId
        db.beginTransaction()
        try {
            val verseStatement = db.compileStatement(
                "INSERT INTO downloaded_verses(version_id,book_id,chapter,verse,text) VALUES(?,?,?,?,?)",
            )
            val ftsStatement = db.compileStatement(
                "INSERT INTO downloaded_fts(rowid,search_text) VALUES(?,?)",
            )
            var bookCount = 0
            var totalVerses = 0
            JsonReader(source.inputStream().bufferedReader(Charsets.UTF_8)).use { reader ->
                reader.beginArray()
                while (reader.hasNext()) {
                    var name = ""
                    var abbrev = ""
                    var chapterCount = 0
                    var verseCount = 0
                    reader.beginObject()
                    while (reader.hasNext()) {
                        when (reader.nextName()) {
                            "name" -> name = reader.nextString()
                            "abbrev" -> abbrev = reader.nextString()
                            "chapters" -> {
                                reader.beginArray()
                                while (reader.hasNext()) {
                                    chapterCount++
                                    var verse = 0
                                    reader.beginArray()
                                    while (reader.hasNext()) {
                                        val text = reader.nextString()
                                        verse++
                                        if (text.isBlank()) continue
                                        val bookId = bookId(abbrev)
                                        verseStatement.bindLong(1, versionId.toLong())
                                        verseStatement.bindLong(2, bookId.toLong())
                                        verseStatement.bindLong(3, chapterCount.toLong())
                                        verseStatement.bindLong(4, verse.toLong())
                                        verseStatement.bindString(5, text)
                                        val id = verseStatement.executeInsert()
                                        ftsStatement.bindLong(1, id)
                                        ftsStatement.bindString(2, searchText(text))
                                        ftsStatement.executeInsert()
                                        verseCount++
                                        totalVerses++
                                    }
                                    reader.endArray()
                                }
                                reader.endArray()
                            }
                            else -> reader.skipValue()
                        }
                    }
                    reader.endObject()
                    val bookId = bookId(abbrev)
                    if (name.isBlank() || chapterCount == 0) error("Invalid book in ${remote.code}")
                    val values = ContentValues().apply {
                        put("version_id", versionId)
                        put("book_id", bookId)
                        put("name", name)
                        put("abbrev", abbrev)
                        put("chapters", chapterCount)
                        put("verse_count", verseCount)
                        put("sort", bookId)
                    }
                    db.insertOrThrow("downloaded_books", null, values)
                    bookCount++
                }
                reader.endArray()
            }
            if (bookCount == 0 || totalVerses == 0) error("Empty translation")
            val edition = ContentValues().apply {
                put("id", editionId)
                put("code", remote.code)
                put("name", remote.name)
                put("short_name", remote.code.substringAfter('_').uppercase().take(16))
                put("language", remote.languageTag)
                put("primary_version_id", versionId)
                put("sort", editionId)
                put("content_revision", commit)
            }
            db.insertOrThrow("downloaded_editions", null, edition)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
        return editions().first { it.code == remote.code }
    }

    private fun searchText(text: String): String {
        val out = StringBuilder(text.length)
        for (ch in text) {
            val code = ch.code
            if (code in 0x3400..0x4DBF || code in 0x4E00..0x9FFF || code in 0xF900..0xFAFF) {
                out.append(' ').append(ch).append(' ')
            } else if (ch in '\u0600'..'\u06FF') {
                when (ch) {
                    '\u0622', '\u0623', '\u0625', '\u0671' -> out.append('\u0627')
                    '\u0649' -> out.append('\u064A')
                    '\u0640' -> Unit
                    else -> if (Character.getType(ch) != Character.NON_SPACING_MARK.toInt()) out.append(ch)
                }
            } else {
                out.append(ch)
            }
        }
        return out.toString()
    }

    private class Helper(context: Context) : SQLiteOpenHelper(context, "downloaded_bibles.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE downloaded_editions(id INTEGER PRIMARY KEY,code TEXT UNIQUE NOT NULL,name TEXT NOT NULL,short_name TEXT NOT NULL,language TEXT NOT NULL,primary_version_id INTEGER UNIQUE NOT NULL,sort INTEGER NOT NULL,content_revision TEXT NOT NULL)")
            db.execSQL("CREATE TABLE downloaded_books(version_id INTEGER NOT NULL,book_id INTEGER NOT NULL,name TEXT NOT NULL,abbrev TEXT NOT NULL,chapters INTEGER NOT NULL,verse_count INTEGER NOT NULL,sort INTEGER NOT NULL,PRIMARY KEY(version_id,book_id))")
            db.execSQL("CREATE TABLE downloaded_verses(id INTEGER PRIMARY KEY AUTOINCREMENT,version_id INTEGER NOT NULL,book_id INTEGER NOT NULL,chapter INTEGER NOT NULL,verse INTEGER NOT NULL,text TEXT NOT NULL,UNIQUE(version_id,book_id,chapter,verse))")
            db.execSQL("CREATE INDEX downloaded_verses_location ON downloaded_verses(version_id,book_id,chapter,verse)")
            db.execSQL("CREATE VIRTUAL TABLE downloaded_fts USING fts4(search_text)")
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
    }

    companion object {
        private val BOOK_IDS = buildMap {
            val codes = listOf(
                "gn", "ex", "lv", "nm", "dt", "js", "jz", "rt", "1sm", "2sm", "1rs", "2rs", "1cr", "2cr",
                "ed", "ne", "et", "jó", "sl", "pv", "ec", "ct", "is", "jr", "lm", "ez", "dn", "os", "jl", "am",
                "ob", "jn", "mq", "na", "hc", "sf", "ag", "zc", "ml", "mt", "mc", "lc", "jo", "at", "rm", "1co",
                "2co", "gl", "ef", "fp", "cl", "1ts", "2ts", "1tm", "2tm", "tt", "fm", "hb", "tg", "1pe", "2pe",
                "1jo", "2jo", "3jo", "jd", "ap",
            )
            codes.forEachIndexed { index, code -> put(code, index + 1) }
            val aliases = mapOf(
                "gen" to 1, "exo" to 2, "lev" to 3, "num" to 4, "deu" to 5, "jos" to 6, "jdg" to 7,
                "rut" to 8, "1sa" to 9, "2sa" to 10, "1ki" to 11, "2ki" to 12, "1kgs" to 11, "2kgs" to 12, "1ch" to 13, "2ch" to 14,
                "ezr" to 15, "neh" to 16, "est" to 17, "job" to 18, "psa" to 19, "pro" to 20, "ecc" to 21,
                "ps" to 19, "prv" to 20, "sng" to 22, "so" to 22, "isa" to 23, "jer" to 24, "lam" to 25, "ezk" to 26, "dan" to 27, "hos" to 28, "ho" to 28,
                "jol" to 29, "amo" to 30, "oba" to 31, "jon" to 32, "mic" to 33, "nah" to 34, "hab" to 35,
                "mi" to 33, "hk" to 35, "zep" to 36, "zp" to 36, "hag" to 37, "hg" to 37, "zec" to 38, "mal" to 39, "mat" to 40, "mrk" to 41, "mk" to 41, "luk" to 42, "lk" to 42,
                "jhn" to 43, "act" to 44, "atos" to 44, "rom" to 45, "gal" to 48, "eph" to 49, "php" to 50, "ph" to 50, "col" to 51,
                "1th" to 52, "2th" to 53, "1ti" to 54, "2ti" to 55, "tit" to 56, "phm" to 57, "heb" to 58,
                "jas" to 59, "jm" to 59, "1jn" to 62, "2jn" to 63, "3jn" to 64, "jude" to 65, "rev" to 66, "re" to 66,
            )
            putAll(aliases)
            put("jud", 7)
            listOf("1esd", "2esd", "tb", "jt", "ester-grego", "sb", "eclo", "br", "oracao-azarias", "susana", "bel-dragao", "oracao-manasses", "1mc", "2mc")
                .forEachIndexed { index, code -> put(code, 67 + index) }
        }

        fun bookId(abbrev: String): Int = BOOK_IDS[abbrev.trim().lowercase()]
            ?: error("Unknown book abbreviation: $abbrev")
    }
}
