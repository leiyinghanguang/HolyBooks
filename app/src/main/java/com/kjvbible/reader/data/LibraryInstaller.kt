package com.kjvbible.reader.data

import android.content.Context
import android.content.SharedPreferences
import android.database.sqlite.SQLiteDatabase
import androidx.core.content.edit
import java.io.DataInputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import org.tukaani.xz.XZInputStream

sealed interface LibrarySetup {
    data class Unpacking(val percent: Int) : LibrarySetup
    data object Indexing : LibrarySetup
}

/** Called on the repository's I/O dispatcher. Never open a partially indexed library. */
internal object LibraryInstaller {
    private const val NAME = "library.db"
    private const val VERSION_KEY = "content_version"
    // Only the packaging changed. The full version 7 library is still valid on upgrade.
    private const val VERSION = 7
    private const val MIN_BYTES = 40L * 1024 * 1024
    private const val BUFFER_BYTES = 64 * 1024

    @Synchronized
    fun open(context: Context, prefs: SharedPreferences, report: (LibrarySetup) -> Unit): SQLiteDatabase {
        val file = context.getDatabasePath(NAME)
        if (file.length() <= MIN_BYTES || prefs.getInt(VERSION_KEY, 0) != VERSION) {
            val dir = requireNotNull(file.parentFile)
            dir.mkdirs()
            val staging = File(dir, "$NAME.tmp")
            // A killed process can leave both a partial file and SQLite sidecars.
            SQLiteDatabase.deleteDatabase(staging)
            try {
                unpack(context, staging, report)
                report(LibrarySetup.Indexing)
                val flags = SQLiteDatabase.OPEN_READWRITE or SQLiteDatabase.NO_LOCALIZED_COLLATORS
                SQLiteDatabase.openDatabase(staging.path, null, flags).use { db ->
                    db.disableWriteAheadLogging()
                    check(db.version == VERSION) { "Unexpected library version" }
                    db.execSQL(
                        """CREATE VIRTUAL TABLE verses_fts USING fts4(
                            content='verses', search_text, tokenize=unicode61 "remove_diacritics=1"
                        )""",
                    )
                    db.execSQL("INSERT INTO verses_fts(verses_fts) VALUES ('rebuild')")
                    db.rawQuery("SELECT rowid FROM verses_fts WHERE verses_fts MATCH 'God' LIMIT 1", null)
                        .use { check(it.moveToFirst()) { "Empty search index" } }
                }
                Files.move(
                    staging.toPath(), file.toPath(),
                    StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING,
                )
                prefs.edit { putInt(VERSION_KEY, VERSION) }
            } finally {
                SQLiteDatabase.deleteDatabase(staging)
            }
        }
        return SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
    }

    private fun unpack(context: Context, staging: File, report: (LibrarySetup) -> Unit) {
        report(LibrarySetup.Unpacking(0))
        context.assets.open("$NAME.xz").use { asset ->
            val decoder = XZInputStream(asset.buffered(BUFFER_BYTES), 16 * 1024)
            DataInputStream(decoder).use { input ->
                val header = ByteArray(100)
                input.readFully(header)
                // SQLite's big-endian header gives the exact uncompressed size in pages.
                val fields = ByteBuffer.wrap(header)
                val pageSize = (fields.getShort(16).toInt() and 0xffff).let { if (it == 1) 65536 else it }
                val length = fields.getInt(28).toLong() * pageSize
                check(length > MIN_BYTES) { "Invalid library header" }
                staging.outputStream().buffered(BUFFER_BYTES).use { out ->
                    out.write(header)
                    val buffer = ByteArray(BUFFER_BYTES)
                    var written = header.size.toLong()
                    var percent = 0
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        written += count
                        check(written <= length) { "Unexpected library length" }
                        out.write(buffer, 0, count)
                        val next = (written * 100 / length).toInt()
                        if (next != percent) {
                            percent = next
                            report(LibrarySetup.Unpacking(percent))
                        }
                    }
                    check(written == length) { "Incomplete library" }
                }
            }
        }
    }
}
