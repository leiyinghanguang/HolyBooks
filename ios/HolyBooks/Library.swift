import Foundation
import SQLite3
import UIKit
private let SQLITE_TRANSIENT = unsafeBitCast(-1, to: sqlite3_destructor_type.self)

struct Edition: Identifiable, Hashable {
    let id: Int
    let code: String
    let collection: Int
    let name: String
    let shortName: String
    let language: String
    let version: Int
    let sort: Int

    var isQuran: Bool { collection == 2 }
    var speechLanguage: String { language }
    var displayName: String {
        switch code {
        case "quran_ar": "القرآن الكريم"
        case "quran_deepseek_zh": "古兰经 · DeepSeek Flash 2"
        case "quran_ds_en": "Quran · DS V4 Pro English"
        default: name
        }
    }
    var badge: String {
        switch code {
        case "quran_ar": "العربية"
        case "quran_deepseek_zh": "中文"
        case "quran_ds_en": "English"
        default: shortName
        }
    }
}

struct Book: Identifiable, Hashable {
    let id: Int
    let collection: Int
    let englishName: String
    let chineseName: String?
    let arabicName: String?
    let chapters: Int
    let verseCount: Int
    let sort: Int
}

struct Verse: Identifiable, Hashable {
    var id: Int { verse }
    let verse: Int
    let text: String
    let paragraphStart: Bool
}

struct SearchHit: Identifiable {
    var id: String { "\(book.id):\(verse)" }
    let book: Book
    let chapter: Int
    let verse: Int
    let text: String
}

struct SavedVerse: Identifiable, Hashable {
    let id: Int64
    let editionId: Int
    let bookId: Int
    let chapter: Int
    let verse: Int
    let text: String
    let note: String?
}

final class ScriptureLibrary {
    private var db: OpaquePointer?
    private var user: OpaquePointer?
    private let lock = NSLock()
    let editions: [Edition]
    let books: [Book]
    let englishSurahNames: [String] = Self.placeholderNames
    static let placeholderNames: [String] = [
        "The Opening", "The Cow", "The Family of Imran", "Women", "The Table Spread", "Cattle",
        "The Heights", "The Spoils of War", "Repentance", "Jonah", "Hud", "Joseph", "The Thunder",
        "Abraham", "The Rocky Tract", "The Bee", "The Night Journey", "The Cave", "Mary", "Ta-Ha",
        "The Prophets", "The Pilgrimage", "The Believers", "The Light", "The Criterion", "The Poets",
        "The Ants", "The Stories", "The Spider", "The Romans", "Luqman", "The Prostration",
        "The Combined Forces", "Sheba", "The Originator", "Ya-Sin", "Those Ranged in Ranks", "Sad",
        "The Groups", "The Forgiver", "Explained in Detail", "Consultation", "The Gold Adornments",
        "The Smoke", "The Kneeling", "The Wind-Curved Sandhills", "Muhammad", "The Victory", "The Rooms",
        "Qaf", "The Scattering Winds", "The Mount", "The Star", "The Moon", "The Most Merciful",
        "The Inevitable", "Iron", "The Pleading Woman", "The Exile", "The Woman Tested", "The Ranks",
        "Friday", "The Hypocrites", "Mutual Disillusion", "Divorce", "The Prohibition", "The Sovereignty",
        "The Pen", "The Reality", "The Ascending Stairways", "Noah", "The Jinn", "The Enshrouded One",
        "The Cloaked One", "The Resurrection", "Man", "The Emissaries", "The Tidings", "Those Who Drag Forth",
        "He Frowned", "The Overthrowing", "The Cleaving", "The Defrauders", "The Splitting Open",
        "The Mansions of the Stars", "The Nightcomer", "The Most High", "The Overwhelming", "The Dawn",
        "The City", "The Sun", "The Night", "The Morning Hours", "The Relief", "The Fig", "The Clot",
        "The Decree", "The Clear Proof", "The Earthquake", "The Courser", "The Calamity",
        "Rivalry in Worldly Increase", "The Declining Day", "The Slanderer", "The Elephant", "Quraysh",
        "Small Kindnesses", "Abundance", "The Disbelievers", "Divine Support", "The Palm Fiber",
        "Sincerity", "The Daybreak", "Mankind"
    ]

    private func copyBundledLibraryIfNeeded(to libraryURL: URL) throws {
        let bundledVersion = 5
        let installedVersion = UserDefaults.standard.integer(forKey: "libraryVersion")
        let valid = FileManager.default.fileExists(atPath: libraryURL.path) && installedVersion == bundledVersion
        if valid { return }
        guard let bundled = Bundle.main.url(forResource: "library", withExtension: "db") else {
            throw LibraryError.missingAsset
        }
        if FileManager.default.fileExists(atPath: libraryURL.path) { try FileManager.default.removeItem(at: libraryURL) }
        try FileManager.default.copyItem(at: bundled, to: libraryURL)
        UserDefaults.standard.set(bundledVersion, forKey: "libraryVersion")
    }

    init() throws {
        let folder = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
            .appendingPathComponent("HolyBooks", isDirectory: true)
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let libraryURL = folder.appendingPathComponent("library.db")
        try copyBundledLibraryIfNeeded(to: libraryURL)
        guard sqlite3_open_v2(libraryURL.path, &db, SQLITE_OPEN_READONLY, nil) == SQLITE_OK else {
            throw LibraryError.database
        }
        let userURL = folder.appendingPathComponent("user.sqlite")
        guard sqlite3_open(userURL.path, &user) == SQLITE_OK else { throw LibraryError.database }
        sqlite3_exec(user, """
            CREATE TABLE IF NOT EXISTS bookmarks (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                edition_id INTEGER NOT NULL, book_id INTEGER NOT NULL,
                chapter INTEGER NOT NULL, verse INTEGER NOT NULL,
                text TEXT NOT NULL, note TEXT, created_at INTEGER NOT NULL,
                UNIQUE (edition_id, book_id, chapter, verse)
            )
            """, nil, nil, nil)
        editions = query("""
            SELECT id, code, collection_id, name, short_name, language,
                   primary_version_id, sort FROM editions ORDER BY sort
            """) { row in
            Edition(id: Int(row.int(0)), code: row.string(1), collection: Int(row.int(2)),
                    name: row.string(3), shortName: row.string(4), language: row.string(5),
                    version: Int(row.int(6)), sort: Int(row.int(7)))
        }
        books = query("""
            SELECT id, collection_id, name, name_zh, name_ar, chapters, verse_count, sort
            FROM books ORDER BY collection_id, sort
            """) { row in
            Book(id: Int(row.int(0)), collection: Int(row.int(1)), englishName: row.string(2),
                 chineseName: row.optional(3), arabicName: row.optional(4), chapters: Int(row.int(5)),
                 verseCount: Int(row.int(6)), sort: Int(row.int(7)))
        }
    }

    func books(for edition: Edition) -> [Book] { books.filter { $0.collection == edition.collection } }

    func name(of book: Book, edition: Edition) -> String {
        if edition.code == "quran_ds_en" { return englishSurahNames[book.sort - 1] }
        if edition.language == "ar" { return book.arabicName ?? book.englishName }
        if edition.language == "zh" { return book.chineseName ?? book.englishName }
        return book.englishName
    }

    func chapter(edition: Edition, book: Book, chapter: Int) -> [Verse] {
        query("SELECT verse, text, para FROM verses WHERE version_id=? AND book_id=? AND chapter=? ORDER BY verse") {
            Verse(verse: Int($0.int(0)), text: $0.string(1), paragraphStart: $0.int(2) == 1)
        } bindings: {
            $0.bind(edition.version, at: 1); $0.bind(book.id, at: 2); $0.bind(chapter, at: 3)
        }
    }

    func bismillah(book: Book, edition: Edition) -> String? {
        guard edition.code == "quran_ar" else { return nil }
        return query("SELECT text FROM quran_bismillah WHERE book_id=?", { $0.string(0) }) { $0.bind(book.id, at: 1) }.first
    }

    func search(_ raw: String, edition: Edition) -> [SearchHit] {
        guard let match = Self.matchQuery(raw) else { return [] }
        let rows: [(Int, Int, Int, String)] = query("""
            SELECT v.book_id, v.chapter, v.verse, v.text FROM verses_fts f
            JOIN verses v ON v.id=f.rowid WHERE f.search_text MATCH ? AND v.version_id=?
            ORDER BY v.book_id, v.chapter, v.verse LIMIT 200
            """) { (Int($0.int(0)), Int($0.int(1)), Int($0.int(2)), $0.string(3)) } bindings: {
            $0.bind(match, at: 1); $0.bind(edition.version, at: 2)
        }
        return rows.compactMap { bookId, chapter, verse, text in
            guard let book = books.first(where: { $0.id == bookId }) else { return nil }
            return SearchHit(book: book, chapter: chapter, verse: verse, text: text)
        }
    }

    func saved() -> [SavedVerse] {
        queryUser("SELECT id, edition_id, book_id, chapter, verse, text, note FROM bookmarks ORDER BY created_at DESC") {
            SavedVerse(id: $0.int64(0), editionId: Int($0.int(1)), bookId: Int($0.int(2)),
                       chapter: Int($0.int(3)), verse: Int($0.int(4)), text: $0.string(5), note: $0.optional(6))
        }
    }

    func save(edition: Edition, book: Book, chapter: Int, verse: Verse, note: String? = nil) {
        executeUser("INSERT INTO bookmarks (edition_id,book_id,chapter,verse,text,note,created_at) VALUES(?,?,?,?,?,?,strftime('%s','now')*1000) ON CONFLICT(edition_id,book_id,chapter,verse) DO UPDATE SET text=excluded.text,note=excluded.note") {
            $0.bind(edition.id, at: 1); $0.bind(book.id, at: 2); $0.bind(chapter, at: 3)
            $0.bind(verse.verse, at: 4); $0.bind(verse.text, at: 5); $0.bind(note, at: 6)
        }
    }

    func note(edition: Edition, book: Book, chapter: Int, verse: Int) -> String? {
        queryUser("SELECT note FROM bookmarks WHERE edition_id=? AND book_id=? AND chapter=? AND verse=?", { $0.optional(0) }) {
            $0.bind(edition.id, at: 1); $0.bind(book.id, at: 2); $0.bind(chapter, at: 3); $0.bind(verse, at: 4)
        }.first ?? nil
    }

    func delete(_ item: SavedVerse) {
        executeUser("DELETE FROM bookmarks WHERE id=?") { $0.bind(Int(item.id), at: 1) }
    }

    func delete(edition: Edition, book: Book, chapter: Int, verse: Int) {
        executeUser("DELETE FROM bookmarks WHERE edition_id=? AND book_id=? AND chapter=? AND verse=?") {
            $0.bind(edition.id, at: 1); $0.bind(book.id, at: 2); $0.bind(chapter, at: 3); $0.bind(verse, at: 4)
        }
    }

    private struct Row { let statement: OpaquePointer? }
    private func query<T>(_ sql: String, map: (Row) -> T, bindings: (StatementBinder) -> Void = { _ in }) -> [T] {
        query(on: db, sql: sql, map: map, bindings: bindings)
    }
    private func queryUser<T>(_ sql: String, map: (Row) -> T, bindings: (StatementBinder) -> Void = { _ in }) -> [T] {
        query(on: user, sql: sql, map: map, bindings: bindings)
    }
    private func query<T>(on database: OpaquePointer?, sql: String, map: (Row) -> T,
                          bindings: (StatementBinder) -> Void) -> [T] {
        lock.lock(); defer { lock.unlock() }
        var statement: OpaquePointer?
        guard sqlite3_prepare_v2(database, sql, -1, &statement, nil) == SQLITE_OK else { return [] }
        defer { sqlite3_finalize(statement) }
        bindings(StatementBinder(statement: statement))
        var result: [T] = []
        while sqlite3_step(statement) == SQLITE_ROW { result.append(map(Row(statement: statement))) }
        return result
    }
    private func executeUser(_ sql: String, bindings: (StatementBinder) -> Void) {
        lock.lock(); defer { lock.unlock() }
        var statement: OpaquePointer?
        guard sqlite3_prepare_v2(user, sql, -1, &statement, nil) == SQLITE_OK else { return }
        defer { sqlite3_finalize(statement) }
        bindings(StatementBinder(statement: statement)); sqlite3_step(statement)
    }

    private static func matchQuery(_ raw: String) -> String? {
        let isArabic = raw.unicodeScalars.contains { (0x0600...0x06ff).contains($0.value) }
        let text = isArabic ? raw.folding(options: .diacriticInsensitive, locale: Locale(identifier: "ar"))
            .replacingOccurrences(of: "[\u{0640}]", with: "", options: .regularExpression)
            .replacingOccurrences(of: "[\u{0649}]", with: "ي", options: .regularExpression) : raw
        var words = "", chinese = "", parts: [String] = []
        func flushWords() { if !words.isEmpty { parts.append("\"\(words.lowercased())\"*"); words = "" } }
        func flushChinese() {
            if !chinese.isEmpty { parts.append("\"\(chinese.map(String.init).joined(separator: " "))\""); chinese = "" }
        }
        for char in text {
            if char.isCJK { flushWords(); chinese.append(char) }
            else if char.isLetter || char.isNumber { flushChinese(); words.append(char) }
            else { flushWords(); flushChinese() }
        }
        flushWords(); flushChinese()
        return parts.isEmpty ? nil : parts.prefix(12).joined(separator: " ")
    }

    enum LibraryError: LocalizedError {
        case missingAsset, database
        var errorDescription: String? {
            switch self {
            case .missingAsset: return "The offline library is missing."
            case .database: return "Cannot open the offline library."
            }
        }
    }
}

private struct StatementBinder {
    let statement: OpaquePointer?
    func bind(_ value: Int, at index: Int32) { sqlite3_bind_int64(statement, index, Int64(value)) }
    func bind(_ value: String, at index: Int32) { sqlite3_bind_text(statement, index, value, -1, SQLITE_TRANSIENT) }
    func bind(_ value: String?, at index: Int32) {
        if let value { bind(value, at: index) } else { sqlite3_bind_null(statement, index) }
    }
}

private extension ScriptureLibrary.Row {
    func int(_ index: Int32) -> Int32 { sqlite3_column_int(statement, index) }
    func int64(_ index: Int32) -> Int64 { sqlite3_column_int64(statement, index) }
    func string(_ index: Int32) -> String { String(cString: sqlite3_column_text(statement, index)) }
    func optional(_ index: Int32) -> String? { sqlite3_column_type(statement, index) == SQLITE_NULL ? nil : string(index) }
}

private extension Character {
    var isCJK: Bool { unicodeScalars.contains { (0x3400...0x4dbf).contains($0.value) || (0x4e00...0x9fff).contains($0.value) || (0xf900...0xfaff).contains($0.value) } }
}
