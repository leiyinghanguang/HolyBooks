package com.kjvbible.reader.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.os.CancellationSignal
import androidx.core.content.edit
import java.io.File
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.zip.GZIPInputStream
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/**
 * Two databases:
 *  - library.db is shipped gzipped inside assets, expanded once and opened read-only.
 *  - user.db holds bookmarks and notes so content updates never touch user data.
 */
class BibleRepository(private val context: Context) {

    private val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    private val contentDelegate = lazy { openContent() }
    private val content: SQLiteDatabase by contentDelegate
    private val userHelperDelegate = lazy { UserDb(context.applicationContext) }
    private val userHelper: SQLiteOpenHelper by userHelperDelegate
    private val user: SQLiteDatabase get() = userHelper.writableDatabase
    private val downloadsDelegate = lazy { DownloadedBibleStore(context.applicationContext) }
    private val downloads: DownloadedBibleStore by downloadsDelegate
    private val remoteDownloader = RemoteBibleDownloader(context.applicationContext)

    fun close() {
        if (userHelperDelegate.isInitialized()) userHelperDelegate.value.close()
        if (contentDelegate.isInitialized()) contentDelegate.value.close()
        if (downloadsDelegate.isInitialized()) downloadsDelegate.value.close()
    }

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
        val bundled = content.rawQuery(
            "SELECT id, code, collection_id, name, short_name, subtitle, language, " +
                "primary_version_id, secondary_version_id, sort, content_revision, revised_at, " +
                "revision_note FROM editions ORDER BY sort",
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
                            subtitle = c.getString(5).orEmpty(),
                            language = c.getString(6),
                            primaryVersionId = c.getInt(7),
                            secondaryVersionId = if (c.isNull(8)) null else c.getInt(8),
                            sort = c.getInt(9),
                            contentRevision = c.getString(10),
                            revisedAt = c.getString(11),
                            revisionNote = c.getString(12),
                        ),
                    )
                }
            }
        }
        bundled + downloads.editions()
    }

    suspend fun booksForEdition(edition: Edition): List<Book> = io {
        if (downloads.hasVersion(edition.primaryVersionId)) {
            downloads.books(edition.primaryVersionId)
        } else {
            content.rawQuery(
                "SELECT id, collection_id, name, name_zh, name_ar, abbrev, chapters, verse_count, sort " +
                    "FROM books WHERE collection_id=? ORDER BY sort",
                arrayOf(edition.collectionId.toString()),
            ).use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(Book(c.getInt(0), c.getInt(1), c.getString(2), c.getString(3), c.getString(4), c.getString(5), c.getInt(6), c.getInt(7), c.getInt(8)))
                    }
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
        if (downloads.hasVersion(versionId)) return@io downloads.chapter(versionId, bookId, chapter)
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

    /** All verses of one book in reading order, used for continuous TTS across chapters. */
    suspend fun bookVerses(versionId: Int, bookId: Int): List<Verse> = io {
        if (downloads.hasVersion(versionId)) return@io downloads.bookVerses(versionId, bookId)
        content.rawQuery(
            "SELECT book_id, chapter, verse, text, para FROM verses " +
                "WHERE version_id = ? AND book_id = ? ORDER BY chapter, verse",
            arrayOf(versionId.toString(), bookId.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(Verse(c.getInt(0), c.getInt(1), c.getInt(2), c.getString(3), c.getInt(4) == 1))
                }
            }
        }
    }

    /** All verses in an edition, ordered across book and chapter boundaries. */
    suspend fun versionVerses(versionId: Int): List<Verse> = io {
        if (downloads.hasVersion(versionId)) return@io downloads.versionVerses(versionId)
        content.rawQuery(
            "SELECT book_id, chapter, verse, text, para FROM verses " +
                "WHERE version_id = ? ORDER BY book_id, chapter, verse",
            arrayOf(versionId.toString()),
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(Verse(c.getInt(0), c.getInt(1), c.getInt(2), c.getString(3), c.getInt(4) == 1))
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

    suspend fun searchPage(
        versionId: Int,
        rawQuery: String,
        offset: Int = 0,
        limit: Int = SEARCH_PAGE_SIZE,
        bookId: Int? = null,
        chapter: Int? = null,
    ): SearchPage = io {
        val match = buildMatchQuery(rawQuery) ?: return@io SearchPage(emptyList(), 0)
        if (downloads.hasVersion(versionId)) {
            return@io SearchPage(
                downloads.searchHits(versionId, match, offset, limit, bookId, chapter),
                downloads.searchCount(versionId, match, bookId, chapter),
            )
        }
        val filter = searchFilter(match, versionId, bookId, chapter)
        SearchPage(searchHitsSync(filter, offset, limit), searchCountSync(filter))
    }

    suspend fun searchCount(
        versionId: Int,
        rawQuery: String,
        bookId: Int? = null,
        chapter: Int? = null,
    ): Int = cancellableIo { signal ->
        val match = buildMatchQuery(rawQuery) ?: return@cancellableIo 0
        if (downloads.hasVersion(versionId)) {
            return@cancellableIo downloads.searchCount(versionId, match, bookId, chapter, signal)
        }
        searchCountSync(searchFilter(match, versionId, bookId, chapter), signal)
    }

    suspend fun searchHits(
        versionId: Int,
        rawQuery: String,
        offset: Int = 0,
        limit: Int = SEARCH_PAGE_SIZE,
        bookId: Int? = null,
        chapter: Int? = null,
        afterId: Long? = null,
    ): List<SearchHit> = cancellableIo { signal ->
        val match = buildMatchQuery(rawQuery) ?: return@cancellableIo emptyList()
        if (downloads.hasVersion(versionId)) {
            return@cancellableIo downloads.searchHits(
                versionId, match, offset, limit, bookId, chapter, afterId, signal,
            )
        }
        val baseFilter = searchFilter(match, versionId, bookId, chapter)
        val filter = if (afterId == null) {
            baseFilter
        } else {
            baseFilter.copy(
                where = baseFilter.where + " AND f.rowid > ?",
                args = baseFilter.args + afterId.toString(),
            )
        }
        // OFFSET must scan and discard every preceding matching row. Once the
        // first page is shown, a row-id cursor keeps later pages at a stable cost.
        searchHitsSync(filter, if (afterId == null) offset else 0, limit, signal)
    }

    private data class SearchFilter(val where: String, val args: List<String>)

    private fun searchFilter(match: String, versionId: Int, bookId: Int?, chapter: Int?): SearchFilter {
        var where = "WHERE f.search_text MATCH ? AND v.version_id = ?"
        val args = mutableListOf(match, versionId.toString())
        if (bookId != null) {
            where += " AND v.book_id = ?"
            args += bookId.toString()
        }
        if (chapter != null) {
            where += " AND v.chapter = ?"
            args += chapter.toString()
        }
        return SearchFilter(where, args)
    }

    private fun searchCountSync(filter: SearchFilter, signal: CancellationSignal? = null): Int = content.rawQuery(
        "SELECT COUNT(*) FROM verses_fts f JOIN verses v ON v.id = f.rowid ${filter.where}",
        filter.args.toTypedArray(),
        signal,
    ).use { c -> if (c.moveToFirst()) c.getInt(0) else 0 }

    private fun searchHitsSync(
        filter: SearchFilter,
        offset: Int,
        limit: Int,
        signal: CancellationSignal? = null,
    ): List<SearchHit> {
        val safeOffset = offset.coerceAtLeast(0)
        val safeLimit = limit.coerceIn(1, 200)
        return content.rawQuery(
            "SELECT v.id, v.book_id, b.name, b.name_zh, v.chapter, v.verse, v.text " +
                "FROM verses_fts f JOIN verses v ON v.id = f.rowid " +
                "JOIN books b ON b.id = v.book_id ${filter.where} ORDER BY f.rowid LIMIT ? OFFSET ?",
            (filter.args + listOf(safeLimit.toString(), safeOffset.toString())).toTypedArray(),
            signal,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    add(
                        SearchHit(
                            rowId = c.getLong(0),
                            bookId = c.getInt(1),
                            bookName = c.getString(2),
                            bookNameZh = c.getString(3),
                            chapter = c.getInt(4),
                            verse = c.getInt(5),
                            text = c.getString(6),
                        ),
                    )
                }
            }
        }
    }

    suspend fun search(versionId: Int, rawQuery: String, limit: Int = SEARCH_PAGE_SIZE): List<SearchHit> =
        searchPage(versionId, rawQuery, limit = limit).hits

    // --------------------------------------------------- bookmarks and notes

    suspend fun bookmarks(): List<Bookmark> = io {
        val editionsByCode = content.rawQuery(
            "SELECT id, code, primary_version_id FROM editions",
            null,
        ).use { c ->
            buildMap<String, Pair<Int, Int>> {
                while (c.moveToNext()) put(c.getString(1), c.getInt(0) to c.getInt(2))
            }
        }.toMutableMap()
        downloads.editions().forEach { editionsByCode[it.code] = it.id to it.primaryVersionId }
        user.rawQuery(
            "SELECT id, edition_code, content_revision, content_fingerprint, book_id, chapter, " +
                "verse, text, secondary_text, note, is_bookmarked, created_at, updated_at " +
                "FROM saved_entries ORDER BY updated_at DESC, id DESC",
            null,
        ).use { c ->
            buildList {
                while (c.moveToNext()) {
                    val code = c.getString(1)
                    val editionInfo = code?.let(editionsByCode::get)
                    val bookId = c.getInt(4)
                    val chapter = c.getInt(5)
                    val verse = c.getInt(6)
                    val currentText = editionInfo?.let { (_, versionId) ->
                        if (downloads.hasVersion(versionId)) {
                            downloads.currentText(versionId, bookId, chapter, verse)
                        } else {
                            content.rawQuery(
                                "SELECT text FROM verses WHERE version_id=? AND book_id=? AND chapter=? AND verse=?",
                                arrayOf(versionId.toString(), bookId.toString(), chapter.toString(), verse.toString()),
                            ).use { v -> if (v.moveToFirst()) v.getString(0) else null }
                        }
                    }
                    add(
                        Bookmark(
                            id = c.getLong(0),
                            editionId = editionInfo?.first,
                            editionCode = code,
                            contentRevision = c.getString(2),
                            contentFingerprint = c.getString(3),
                            bookId = bookId,
                            chapter = chapter,
                            verse = verse,
                            text = c.getString(7),
                            secondaryText = c.getString(8),
                            note = c.getString(9),
                            currentText = currentText,
                            bookmarked = c.getInt(10) == 1,
                            createdAt = c.getLong(11),
                            updatedAt = c.getLong(12),
                        ),
                    )
                }
            }
        }
    }

    suspend fun bookmarkIds(editionCode: String, bookId: Int, chapter: Int): Set<Int> = io {
        user.rawQuery(
            "SELECT verse FROM saved_entries WHERE edition_code = ? AND is_bookmarked = 1 " +
                "AND book_id = ? AND chapter = ?",
            arrayOf(editionCode, bookId.toString(), chapter.toString()),
        ).use { c -> buildSet { while (c.moveToNext()) add(c.getInt(0)) } }
    }

    suspend fun setBookmarked(
        edition: Edition,
        bookId: Int,
        chapter: Int,
        verse: Int,
        text: String,
        secondaryText: String?,
        bookmarked: Boolean,
    ) = io {
        val now = System.currentTimeMillis()
        user.beginTransaction()
        try {
            val existing = user.rawQuery(
                "SELECT id FROM saved_entries WHERE edition_code=? AND book_id=? AND chapter=? AND verse=?",
                arrayOf(edition.code, bookId.toString(), chapter.toString(), verse.toString()),
            ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
            if (existing != null) {
                user.execSQL(
                    "UPDATE saved_entries SET is_bookmarked=?, updated_at=? WHERE id=?",
                    arrayOf<Any?>(if (bookmarked) 1 else 0, now, existing),
                )
            } else if (bookmarked) {
                val values = ContentValues().apply {
                    put("edition_code", edition.code)
                    put("content_revision", edition.contentRevision)
                    put("content_fingerprint", fingerprint(text))
                    put("book_id", bookId)
                    put("chapter", chapter)
                    put("verse", verse)
                    put("text", text)
                    put("secondary_text", secondaryText)
                    put("note", null as String?)
                    put("is_bookmarked", 1)
                    put("created_at", now)
                    put("updated_at", now)
                }
                user.insertOrThrow("saved_entries", null, values)
            }
            deleteEmptyEntry(existing)
            user.setTransactionSuccessful()
        } finally {
            user.endTransaction()
        }
        Unit
    }

    suspend fun saveNote(
        edition: Edition,
        bookId: Int,
        chapter: Int,
        verse: Int,
        text: String,
        secondaryText: String?,
        note: String?,
    ) = io {
        val trimmed = note?.trim()?.takeIf { it.isNotEmpty() }
        val now = System.currentTimeMillis()
        user.beginTransaction()
        try {
            val existing = user.rawQuery(
                "SELECT id FROM saved_entries WHERE edition_code=? AND book_id=? AND chapter=? AND verse=?",
                arrayOf(edition.code, bookId.toString(), chapter.toString(), verse.toString()),
            ).use { c -> if (c.moveToFirst()) c.getLong(0) else null }
            if (existing != null) {
                user.execSQL(
                    "UPDATE saved_entries SET note=?, updated_at=? WHERE id=?",
                    arrayOf<Any?>(trimmed, now, existing),
                )
            } else if (trimmed != null) {
                val values = ContentValues().apply {
                    put("edition_code", edition.code)
                    put("content_revision", edition.contentRevision)
                    put("content_fingerprint", fingerprint(text))
                    put("book_id", bookId)
                    put("chapter", chapter)
                    put("verse", verse)
                    put("text", text)
                    put("secondary_text", secondaryText)
                    put("note", trimmed)
                    put("is_bookmarked", 0)
                    put("created_at", now)
                    put("updated_at", now)
                }
                user.insertOrThrow("saved_entries", null, values)
            }
            deleteEmptyEntry(existing)
            user.setTransactionSuccessful()
        } finally {
            user.endTransaction()
        }
        Unit
    }

    suspend fun deleteBookmark(id: Long) = io {
        user.beginTransaction()
        try {
            user.execSQL(
                "UPDATE saved_entries SET is_bookmarked=0, updated_at=? WHERE id=?",
                arrayOf(System.currentTimeMillis(), id),
            )
            deleteEmptyEntry(id)
            user.setTransactionSuccessful()
        } finally {
            user.endTransaction()
        }
        Unit
    }

    suspend fun deleteNote(id: Long) = io {
        user.beginTransaction()
        try {
            user.execSQL(
                "UPDATE saved_entries SET note=NULL, updated_at=? WHERE id=?",
                arrayOf(System.currentTimeMillis(), id),
            )
            deleteEmptyEntry(id)
            user.setTransactionSuccessful()
        } finally {
            user.endTransaction()
        }
        Unit
    }

    suspend fun installRemoteEdition(
        remote: RemoteBibleVersion,
        commit: String,
        onProgress: (Long, Long?) -> Unit,
    ): Edition = withContext(Dispatchers.IO) {
        downloads.editions().firstOrNull { it.code == remote.code }?.let { return@withContext it }
        val file = remoteDownloader.download(remote, onProgress)
        try {
            onProgress(-1, null)
            downloads.importVersion(remote, commit, file)
        } finally {
            file.delete()
        }
    }

    private fun deleteEmptyEntry(id: Long?) {
        if (id == null) return
        user.delete(
            "saved_entries",
            "id=? AND is_bookmarked=0 AND (note IS NULL OR trim(note)='')",
            arrayOf(id.toString()),
        )
    }

    // ----------------------------------------------------------- preferences

    /** Absence of an override follows the phone's current light or dark setting. */
    var darkTheme: Boolean?
        get() = if (prefs.contains(KEY_DARK_THEME)) prefs.getBoolean(KEY_DARK_THEME, false) else null
        set(value) = prefs.edit {
            if (value == null) remove(KEY_DARK_THEME) else putBoolean(KEY_DARK_THEME, value)
        }

    var fontSize: Int
        get() = prefs.getInt(KEY_FONT_SIZE, DEFAULT_FONT_SIZE)
        set(value) = prefs.edit { putInt(KEY_FONT_SIZE, value) }

    var fontFamily: String
        get() = prefs.getString(KEY_FONT_FAMILY, "serif") ?: "serif"
        set(value) = prefs.edit { putString(KEY_FONT_FAMILY, value) }

    var editionId: Int
        get() = prefs.getInt(KEY_EDITION, 0)
        set(value) = prefs.edit { putInt(KEY_EDITION, value) }

    var audioMode: String
        get() = prefs.getString(KEY_AUDIO_MODE, "auto") ?: "auto"
        set(value) = prefs.edit { putString(KEY_AUDIO_MODE, value) }

    fun quranAudioMode(code: String): String? = prefs.getString("audio_mode_$code", null)

    fun saveQuranAudioMode(code: String, mode: String) {
        prefs.edit { putString("audio_mode_$code", mode) }
    }

    var hiddenEditionCodes: Set<String>
        get() = prefs.getStringSet(KEY_HIDDEN_EDITIONS, emptySet())?.toSet().orEmpty()
        set(value) = prefs.edit { putStringSet(KEY_HIDDEN_EDITIONS, value.toSet()) }

    fun saveLastRead(editionCode: String, bookId: Int, chapter: Int, verse: Int) {
        prefs.edit {
            putString(KEY_LAST_READ_PREFIX + editionCode, "$bookId|$chapter|$verse")
        }
    }

    fun lastRead(edition: Edition): LastRead? {
        val encoded = prefs.getString(KEY_LAST_READ_PREFIX + edition.code, null)
        if (encoded != null) {
            val parts = encoded.split('|').mapNotNull(String::toIntOrNull)
            if (parts.size == 3) return LastRead(parts[0], parts[1], parts[2])
        }
        // 0.5.3 stored one chapter-only position for the last selected numeric edition.
        if (prefs.getInt(KEY_LAST_EDITION, Int.MIN_VALUE) == edition.id) {
            val bookId = prefs.getInt(KEY_LAST_BOOK, Int.MIN_VALUE)
            val chapter = prefs.getInt(KEY_LAST_CHAPTER, Int.MIN_VALUE)
            if (bookId != Int.MIN_VALUE && chapter != Int.MIN_VALUE) {
                return LastRead(bookId, chapter, verse = 1, legacyChapterOnly = true)
            }
        }
        return null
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

    internal suspend fun exportStudy(settings:android.content.SharedPreferences):ByteArray {
        val saved=bookmarks()
        return io { Archive.encode(saved,settings) }
    }

    internal suspend fun importStudy(data:ByteArray,settings:android.content.SharedPreferences)=io {
        Archive.merge(data,user,settings,::fingerprint)
    }

    private fun fingerprint(text: String): String {
        val bytes = MessageDigest.getInstance("SHA-256").digest(text.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private suspend fun <T> io(block: () -> T): T = withContext(Dispatchers.IO) { block() }

    private suspend fun <T> cancellableIo(block: (CancellationSignal) -> T): T = withContext(Dispatchers.IO) {
        suspendCancellableCoroutine { continuation ->
            val signal = CancellationSignal()
            // SQLite is synchronous. Cancellation must reach its native query immediately;
            // waiting for the coroutine to complete would leave newer reads blocked.
            continuation.invokeOnCancellation { signal.cancel() }
            try {
                continuation.resume(block(signal))
            } catch (t: Throwable) {
                continuation.resumeWithException(t)
            } finally {
                signal.cancel()
            }
        }
    }

    private data class LegacyClassification(
        val editionCode: String?,
        val revision: String?,
    )

    private fun classifyLegacyEdition(
        editionId: Int,
        bookId: Int,
        chapter: Int,
        verse: Int,
        text: String,
        savedAt: Long,
    ): LegacyClassification {
        if (editionId != 7) {
            return content.rawQuery(
                "SELECT code, content_revision FROM editions WHERE id=?",
                arrayOf(editionId.toString()),
            ).use { c ->
                if (c.moveToFirst()) LegacyClassification(c.getString(0), c.getString(1))
                else LegacyClassification(null, null)
            }
        }

        val digest = fingerprint(text)
        val current = content.rawQuery(
            "SELECT e.content_revision, v.text FROM editions e " +
                "JOIN verses v ON v.version_id=e.primary_version_id " +
                "WHERE e.code='quran_deepseek_zh' AND v.book_id=? AND v.chapter=? AND v.verse=?",
            arrayOf(bookId.toString(), chapter.toString(), verse.toString()),
        ).use { c ->
            if (c.moveToFirst()) c.getString(0) to c.getString(1) else null
        }
        val historical = content.rawQuery(
            "SELECT edition_code, revision FROM historical_verse_fingerprints " +
                "WHERE book_id=? AND chapter=? AND verse=? AND fingerprint=? " +
                "ORDER BY CASE WHEN edition_code='quran_deepseek_zh' THEN 0 ELSE 1 END, revision DESC LIMIT 1",
            arrayOf(bookId.toString(), chapter.toString(), verse.toString(), digest),
        ).use { c ->
            if (c.moveToFirst()) LegacyClassification(c.getString(0), c.getString(1))
            else LegacyClassification(null, null)
        }
        // The retired DS text and the current translation are identical at some
        // verses. The saved timestamp resolves that ambiguity using the commit
        // that replaced the Chinese edition.
        if (savedAt < QURAN_ZH_REPLACED_AT_MS && historical.editionCode == "quran_ds_zh") {
            return historical
        }
        if (current != null && current.second == text) {
            return LegacyClassification("quran_deepseek_zh", current.first)
        }
        return historical
    }

    private inner class UserDb(context: Context) : SQLiteOpenHelper(context, USER_DB, null, 3) {
        override fun onCreate(db: SQLiteDatabase) {
            createSavedEntries(db)
        }

        override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
            if (oldVersion < 3) {
                val ownsTransaction = !db.inTransaction()
                if (ownsTransaction) db.beginTransaction()
                try {
                    migrateOldBookmarks(db, oldVersion)
                    if (ownsTransaction) db.setTransactionSuccessful()
                } finally {
                    if (ownsTransaction) db.endTransaction()
                }
            }
        }

        private fun createSavedEntries(db: SQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE saved_entries (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    edition_code TEXT,
                    content_revision TEXT,
                    content_fingerprint TEXT,
                    legacy_edition_id INTEGER,
                    book_id INTEGER NOT NULL,
                    chapter INTEGER NOT NULL,
                    verse INTEGER NOT NULL,
                    text TEXT NOT NULL,
                    secondary_text TEXT,
                    note TEXT,
                    is_bookmarked INTEGER NOT NULL DEFAULT 1,
                    created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL,
                    UNIQUE (edition_code, book_id, chapter, verse)
                )
                """.trimIndent(),
            )
        }

        private fun migrateOldBookmarks(db: SQLiteDatabase, oldVersion: Int) {
            val columns = db.rawQuery("PRAGMA table_info(bookmarks)", null).use { c ->
                buildSet { while (c.moveToNext()) add(c.getString(1)) }
            }
            createSavedEntries(db)
            val editionColumn = if ("edition_id" in columns) "edition_id" else "1"
            val secondaryColumn = if ("secondary_text" in columns) "secondary_text" else "NULL"
            val rows = db.rawQuery(
                "SELECT $editionColumn, book_id, chapter, verse, text, $secondaryColumn, note, created_at " +
                    "FROM bookmarks ORDER BY id",
                null,
            ).use { c ->
                buildList {
                    while (c.moveToNext()) {
                        add(
                            arrayOf<Any?>(
                                c.getInt(0), c.getInt(1), c.getInt(2), c.getInt(3), c.getString(4),
                                if (c.isNull(5)) null else c.getString(5),
                                if (c.isNull(6)) null else c.getString(6), c.getLong(7),
                            ),
                        )
                    }
                }
            }
            for (row in rows) {
                val legacyEdition = row[0] as Int
                val bookId = row[1] as Int
                val chapter = row[2] as Int
                val verse = row[3] as Int
                val text = row[4] as String
                val savedAt = row[7] as Long
                val classified = classifyLegacyEdition(legacyEdition, bookId, chapter, verse, text, savedAt)
                val values = ContentValues().apply {
                    put("edition_code", classified.editionCode)
                    put("content_revision", classified.revision)
                    put("content_fingerprint", fingerprint(text))
                    put("legacy_edition_id", legacyEdition)
                    put("book_id", bookId)
                    put("chapter", chapter)
                    put("verse", verse)
                    put("text", text)
                    put("secondary_text", row[5] as String?)
                    put("note", row[6] as String?)
                    put("is_bookmarked", 1)
                    put("created_at", savedAt)
                    put("updated_at", savedAt)
                }
                db.insertOrThrow("saved_entries", null, values)
            }
            db.execSQL("DROP TABLE bookmarks")
        }
    }

    private companion object {
        const val PREFS = "reader_prefs"
        const val CONTENT_DB = "library.db"
        const val USER_DB = "user.db"
        const val ASSET_CONTENT_VERSION = 7
        const val MIN_CONTENT_BYTES = 40L * 1024 * 1024
        const val DEFAULT_FONT_SIZE = 18
        const val SEARCH_PAGE_SIZE = 50

        const val KEY_CONTENT_VERSION = "content_version"
        const val KEY_DARK_THEME = "dark_theme"
        const val KEY_FONT_SIZE = "font_size"
        const val KEY_FONT_FAMILY = "font_family"
        const val KEY_EDITION = "edition_id"
        const val KEY_AUDIO_MODE = "audio_mode"
        const val KEY_HIDDEN_EDITIONS = "hidden_editions"
        const val KEY_LAST_EDITION = "last_edition"
        const val KEY_LAST_BOOK = "last_book"
        const val KEY_LAST_CHAPTER = "last_chapter"
        const val KEY_LAST_READ_PREFIX = "last_read_"
        const val QURAN_ZH_REPLACED_AT_MS = 1_796_977_620_000L
    }
}
