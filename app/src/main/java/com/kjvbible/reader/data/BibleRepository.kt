package com.kjvbible.reader.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import androidx.core.content.edit
import java.io.File
import java.util.zip.GZIPInputStream
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Two databases:
 *  - library.db is shipped gzipped inside assets, expanded once and opened read-only.
 *  - user.db holds bookmarks and notes so content updates never touch user data.
 */
class BibleRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val content: SQLiteDatabase by lazy { openContent() }
    private val userHelper: SQLiteOpenHelper by lazy { UserDb(context.applicationContext) }
    private val user: SQLiteDatabase get() = userHelper.writableDatabase

    // ---------------------------------------------------------------- content

    private fun openContent(): SQLiteDatabase {
        val file = context.getDatabasePath(CONTENT_DB)
        val installed = prefs.getInt(KEY_CONTENT_VERSION, 0)
        val valid = file.exists() && file.length() > MIN_CONTENT_BYTES && installed == ASSET_CONTENT_VERSION

        if (!valid) {
            val dir = file.parentFile ?: error("Database directory unavailable")
            dir.mkdirs()
            val tmp = File(dir, "$CONTENT_DB.tmp")
            context.assets.open("$CONTENT_DB.bin").use { raw ->
                GZIPInputStream(raw).use { gz ->
                    tmp.outputStream().use { out -> gz.copyTo(out) }
                }
            }
            if (file.exists() && !file.delete()) error("Cannot replace content database")
            if (!tmp.renameTo(file)) {
                tmp.copyTo(file, overwrite = true)
                tmp.delete()
            }
            prefs.edit { putInt(KEY_CONTENT_VERSION, ASSET_CONTENT_VERSION) }
        }

        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    suspend fun editions(): List<Edition> = io {
        content.rawQuery(
            "SELECT id, code, collection_id, name, short_name, subtitle, language, " +
                "primary_version_id, secondary_version_id, sort FROM editions ORDER BY sort",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Edition(
                            id = c.getInt(0),
                            code = c.getString(1),
                            collectionId = c.getInt(2),
                            name = c.getString(3),
                            shortName = c.getString(4),
                            subtitle = c.getString(5),
                            language = c.getString(6),
                            primaryVersionId = c.getInt(7),
                            secondaryVersionId = if (c.isNull(8)) null else c.getInt(8),
                            sort = c.getInt(9),
                        ),
                    )
                }
            }
        }
    }

    suspend fun books(collectionId: Int? = null): List<Book> = io {
        val where = if (collectionId == null) "" else "WHERE collection_id = ?"
        val args = if (collectionId == null) null else arrayOf(collectionId.toString())
        content.rawQuery(
            "SELECT id, collection_id, name, name_zh, name_ar, abbrev, chapters, verse_count, sort " +
                "FROM books $where ORDER BY collection_id, sort",
            args,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Book(
                            id = c.getInt(0),
                            collectionId = c.getInt(1),
                            name = c.getString(2),
                            nameZh = c.getString(3),
                            nameAr = c.getString(4),
                            abbrev = c.getString(5),
                            chapters = c.getInt(6),
                            verseCount = c.getInt(7),
                            sort = c.getInt(8),
                        ),
                    )
                }
            }
        }
    }

    suspend fun chapter(versionId: Int, bookId: Int, chapter: Int): List<Verse> = io {
        content.rawQuery(
            "SELECT book_id, chapter, verse, text, para FROM verses " +
                "WHERE version_id = ? AND book_id = ? AND chapter = ? ORDER BY verse",
            arrayOf(versionId.toString(), bookId.toString(), chapter.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Verse(
                            bookId = c.getInt(0),
                            chapter = c.getInt(1),
                            verse = c.getInt(2),
                            text = c.getString(3),
                            paragraphStart = c.getInt(4) == 1,
                        ),
                    )
                }
            }
        }
    }

    suspend fun bismillah(bookId: Int): String? = io {
        content.rawQuery(
            "SELECT text FROM quran_bismillah WHERE book_id = ?",
            arrayOf(bookId.toString()),
        ).use { c -> if (c.moveToFirst()) c.getString(0) else null }
    }

    suspend fun search(versionId: Int, rawQuery: String, limit: Int = 200): List<SearchHit> = io {
        val match = buildMatchQuery(rawQuery) ?: return@io emptyList()
        content.rawQuery(
            "SELECT v.book_id, b.name, b.name_zh, v.chapter, v.verse, v.text " +
                "FROM verses_fts f " +
                "JOIN verses v ON v.id = f.rowid " +
                "JOIN books b ON b.id = v.book_id " +
                "WHERE f.search_text MATCH ? AND v.version_id = ? " +
                "ORDER BY b.sort, v.chapter, v.verse LIMIT ?",
            arrayOf(match, versionId.toString(), limit.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        SearchHit(
                            bookId = c.getInt(0),
                            bookName = c.getString(1),
                            bookNameZh = c.getString(2),
                            chapter = c.getInt(3),
                            verse = c.getInt(4),
                            text = c.getString(5),
                        ),
                    )
                }
            }
        }
    }

    // -------------------------------------------------------------- bookmarks

    suspend fun bookmarks(): List<Bookmark> = io {
        user.rawQuery(
            "SELECT id, edition_id, book_id, chapter, verse, text, secondary_text, note, created_at " +
                "FROM bookmarks ORDER BY created_at DESC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        Bookmark(
                            id = c.getLong(0),
                            editionId = c.getInt(1),
                            bookId = c.getInt(2),
                            chapter = c.getInt(3),
                            verse = c.getInt(4),
                            text = c.getString(5),
                            secondaryText = c.getString(6),
                            note = c.getString(7),
                            createdAt = c.getLong(8),
                        ),
                    )
                }
            }
        }
    }

    suspend fun bookmarkIds(editionId: Int, bookId: Int, chapter: Int): Set<Int> = io {
        user.rawQuery(
            "SELECT verse FROM bookmarks WHERE edition_id = ? AND book_id = ? AND chapter = ?",
            arrayOf(editionId.toString(), bookId.toString(), chapter.toString()),
        ).use { c ->
            buildSet { while (c.moveToNext()) add(c.getInt(0)) }
        }
    }

    suspend fun upsertBookmark(
        editionId: Int,
        bookId: Int,
        chapter: Int,
        verse: Int,
        text: String,
        secondaryText: String?,
        note: String?,
    ) = io {
        val values = ContentValues().apply {
            put("edition_id", editionId)
            put("book_id", bookId)
            put("chapter", chapter)
            put("verse", verse)
            put("text", text)
            put("secondary_text", secondaryText)
            put("note", note)
            put("created_at", System.currentTimeMillis())
        }
        user.insertWithOnConflict("bookmarks", null, values, SQLiteDatabase.CONFLICT_REPLACE)
        Unit
    }

    suspend fun deleteBookmark(editionId: Int, bookId: Int, chapter: Int, verse: Int) = io {
        user.delete(
            "bookmarks",
            "edition_id = ? AND book_id = ? AND chapter = ? AND verse = ?",
            arrayOf(editionId.toString(), bookId.toString(), chapter.toString(), verse.toString()),
        )
        Unit
    }

    suspend fun deleteBookmark(id: Long) = io {
        user.delete("bookmarks", "id = ?", arrayOf(id.toString()))
        Unit
    }

    // ----------------------------------------------------------- preferences

    var fontSize: Int
        get() = prefs.getInt(KEY_FONT_SIZE, DEFAULT_FONT_SIZE)
        set(value) = prefs.edit { putInt(KEY_FONT_SIZE, value) }

    var editionId: Int
        get() = prefs.getInt(KEY_EDITION, 0)
        set(value) = prefs.edit { putInt(KEY_EDITION, value) }

    fun saveLastRead(editionId: Int, bookId: Int, chapter: Int) {
        prefs.edit {
            putInt(KEY_LAST_EDITION, editionId)
            putInt(KEY_LAST_BOOK, bookId)
            putInt(KEY_LAST_CHAPTER, chapter)
        }
    }

    // ---------------------------------------------------------------- helpers

    private fun buildMatchQuery(raw: String): String? {
        val text = if (raw.any { it in '\u0600'..'\u06FF' }) normalizeArabic(raw) else raw
        val parts = mutableListOf<String>()
        val word = StringBuilder()
        val cjk = StringBuilder()

        fun flushWord() {
            if (word.isNotEmpty()) {
                parts.add("\"${word.toString().lowercase()}\"*")
                word.clear()
            }
        }

        fun flushCjk() {
            if (cjk.isNotEmpty()) {
                parts.add("\"" + cjk.toString().toList().joinToString(" ") + "\"")
                cjk.clear()
            }
        }

        for (ch in text) {
            when {
                isCjk(ch) -> {
                    flushWord()
                    cjk.append(ch)
                }

                ch.isLetterOrDigit() -> {
                    flushCjk()
                    word.append(ch)
                }

                else -> {
                    flushWord()
                    flushCjk()
                }
            }
        }
        flushWord()
        flushCjk()

        if (parts.isEmpty()) return null
        return parts.take(12).joinToString(" ")
    }

    private fun isCjk(ch: Char): Boolean {
        val code = ch.code
        return code in 0x3400..0x4DBF || code in 0x4E00..0x9FFF || code in 0xF900..0xFAFF
    }

    private fun normalizeArabic(input: String): String {
        val out = StringBuilder(input.length)
        for (ch in input) {
            when (ch) {
                '\u0622', '\u0623', '\u0625', '\u0671' -> out.append('\u0627')
                '\u0649' -> out.append('\u064A')
                '\u0640' -> Unit
                else -> {
                    val type = Character.getType(ch)
                    val isMark = type == Character.NON_SPACING_MARK.toInt() ||
                        type == Character.ENCLOSING_MARK.toInt() ||
                        type == Character.COMBINING_SPACING_MARK.toInt()
                    if (!isMark) out.append(ch)
                }
            }
        }
        return out.toString()
    }

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    private class UserDb(context: Context) : SQLiteOpenHelper(context, USER_DB, null, 2) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE bookmarks (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    edition_id INTEGER NOT NULL DEFAULT 1,
                    book_id INTEGER NOT NULL,
                    chapter INTEGER NOT NULL,
                    verse INTEGER NOT NULL,
                    text TEXT NOT NULL,
                    secondary_text TEXT,
                    note TEXT,
                    created_at INTEGER NOT NULL,
                    UNIQUE (edition_id, book_id, chapter, verse)
                )
                """.trimIndent(),
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 2) {
                db.execSQL("ALTER TABLE bookmarks ADD COLUMN edition_id INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE bookmarks ADD COLUMN secondary_text TEXT")
            }
        }
    }

    private companion object {
        const val PREFS = "reader_prefs"
        const val CONTENT_DB = "library.db"
        const val USER_DB = "user.db"
        const val ASSET_CONTENT_VERSION = 3
        const val MIN_CONTENT_BYTES = 40L * 1024 * 1024
        const val DEFAULT_FONT_SIZE = 18

        const val KEY_CONTENT_VERSION = "content_version"
        const val KEY_FONT_SIZE = "font_size"
        const val KEY_EDITION = "edition_id"
        const val KEY_LAST_EDITION = "last_edition"
        const val KEY_LAST_BOOK = "last_book"
        const val KEY_LAST_CHAPTER = "last_chapter"
    }
}
