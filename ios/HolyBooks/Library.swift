import Foundation
import SQLite3
import UIKit
import CryptoKit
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
    let contentRevision: String
    let revisedAt: String
    let revisionNote: String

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
        case "quran_literal_zh": "中文 · AI 直译初稿"
        case "quran_deepseek_zh": "中文"
        case "quran_literal_en": "English · AI literal draft"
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

struct SpokenVerse: Identifiable, Hashable {
    var id: String { "\(bookId):\(chapter):\(verse)" }
    let bookId: Int
    let chapter: Int
    let verse: Int
    let text: String
}

struct SearchHit: Identifiable {
    var id: String { "\(book.id):\(chapter):\(verse)" }
    let book: Book
    let chapter: Int
    let verse: Int
    let text: String
}

struct SearchPage {
    let hits: [SearchHit]
    let total: Int
}

struct SavedVerse: Identifiable, Hashable {
    let id: Int64
    let editionId: Int
    let editionCode: String?
    let contentRevision: String?
    let contentFingerprint: String?
    let bookId: Int
    let chapter: Int
    let verse: Int
    let text: String
    let note: String?
    let bookmarked: Bool
    let createdAt: Int64
    let updatedAt: Int64
}

final class ScriptureLibrary {
    private var db: OpaquePointer?
    private var user: OpaquePointer?
    private var searchDBPath = ""
    private let lock = NSLock()
    let editions: [Edition]
    let books: [Book]
    let englishSurahNames: [String] = Self.placeholderNames
    private static let literalSurahNames = [
        "开端章", "黄牛章", "仪姆兰的家属章", "妇女章", "筵席章", "牲畜章", "高处章", "战利品章",
        "忏悔章", "约拿章", "呼德章", "约瑟章", "雷霆章", "亚伯拉罕章", "石谷章", "蜜蜂章",
        "夜行章", "山洞章", "马利亚章", "塔哈章", "众先知章", "朝觐章", "信士章", "光明章",
        "准则章", "众诗人章", "蚂蚁章", "故事章", "蜘蛛章", "罗马人章", "鲁格曼章", "叩头章",
        "同盟军章", "赛伯邑章", "创造者章", "雅辛章", "列班者章", "萨德章", "队伍章", "赦宥者章",
        "详明章", "协商章", "金饰章", "烟雾章", "跪伏章", "沙丘章", "穆罕默德章", "胜利章",
        "寝室章", "戛弗章", "播种者章", "山岳章", "星宿章", "月亮章", "至仁主章", "大事章",
        "铁章", "辩诉者章", "放逐章", "受考验的妇人章", "列阵章", "聚礼章", "伪信者章", "相欺章",
        "离婚章", "禁戒章", "国权章", "笔章", "必成真的事章", "天梯章", "挪亚章", "精灵章",
        "裹衣者章", "披衣者章", "复活章", "人章", "被派遣者章", "消息章", "拔出者章", "皱眉章",
        "卷起章", "破裂章", "称量不公章", "绽裂章", "星座章", "夜间来访者章", "至高章", "大灾章",
        "黎明章", "城章", "太阳章", "黑夜章", "晨光章", "开阔章", "无花果章", "附着物章",
        "高贵章", "明证章", "地震章", "奔驰者章", "大难章", "竞赛富庶章", "时光章", "诽谤者章",
        "象章", "古莱什章", "什物章", "多福章", "不信道者章", "援助章", "火焰章", "忠诚章",
        "曙光章", "世人章",
    ]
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
        let bundledVersion = 15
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
        searchDBPath = libraryURL.path
        let userURL = folder.appendingPathComponent("user.sqlite")
        guard sqlite3_open(userURL.path, &user) == SQLITE_OK else { throw LibraryError.database }
        try migrateUserDatabase()
        editions = query("""
            SELECT id, code, collection_id, name, short_name, language,
                   primary_version_id, sort, content_revision, revised_at, revision_note
            FROM editions ORDER BY sort
            """) { row in
            Edition(id: Int(row.int(0)), code: row.string(1), collection: Int(row.int(2)),
                    name: row.string(3), shortName: row.string(4), language: row.string(5),
                    version: Int(row.int(6)), sort: Int(row.int(7)), contentRevision: row.string(8),
                    revisedAt: row.string(9), revisionNote: row.string(10))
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
        if edition.code == "quran_literal_zh" { return Self.literalSurahNames[book.sort - 1] }
        if edition.code == "quran_ds_en" || edition.code == "quran_literal_en" { return englishSurahNames[book.sort - 1] }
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

    func bookVerses(
        edition: Edition,
        book: Book,
        fromChapter: Int = 1,
        fromVerse: Int = 1
    ) -> [SpokenVerse] {
        query("""
            SELECT book_id, chapter, verse, text FROM verses
            WHERE version_id=? AND book_id=?
              AND (chapter>? OR (chapter=? AND verse>=?))
            ORDER BY chapter, verse
            """) {
            SpokenVerse(bookId: Int($0.int(0)), chapter: Int($0.int(1)),
                        verse: Int($0.int(2)), text: $0.string(3))
        } bindings: {
            $0.bind(edition.version, at: 1); $0.bind(book.id, at: 2)
            $0.bind(fromChapter, at: 3); $0.bind(fromChapter, at: 4); $0.bind(fromVerse, at: 5)
        }
    }

    func bismillah(book: Book, edition: Edition) -> String? {
        guard edition.code == "quran_ar" else { return nil }
        return query("SELECT text FROM quran_bismillah WHERE book_id=?", { $0.string(0) }) { $0.bind(book.id, at: 1) }.first
    }

    func search(
        _ raw: String,
        edition: Edition,
        offset: Int = 0,
        limit: Int = 50,
        bookId: Int? = nil,
        chapter: Int? = nil
    ) -> SearchPage {
        let hits = searchHits(raw, edition: edition, offset: offset, limit: limit, bookId: bookId, chapter: chapter)
        let total = searchCount(raw, edition: edition, bookId: bookId, chapter: chapter)
        return SearchPage(hits: hits, total: total)
    }

    func searchCount(_ raw: String, edition: Edition, bookId: Int? = nil, chapter: Int? = nil) -> Int {
        guard let match = Self.matchQuery(raw) else { return 0 }
        let scopeSQL = Self.searchScopeSQL(bookId: bookId, chapter: chapter)
        return querySearch("""
            SELECT COUNT(*) FROM verses_fts f JOIN verses v ON v.id=f.rowid
            WHERE f.search_text MATCH ? AND v.version_id=? \(scopeSQL)
            """) { Int($0.int(0)) } bindings: {
            $0.bind(match, at: 1); $0.bind(edition.version, at: 2)
            var index: Int32 = 3
            if let bookId { $0.bind(bookId, at: index); index += 1 }
            if let chapter { $0.bind(chapter, at: index) }
        }.first ?? 0
    }

    func searchHits(
        _ raw: String,
        edition: Edition,
        offset: Int = 0,
        limit: Int = 50,
        bookId: Int? = nil,
        chapter: Int? = nil
    ) -> [SearchHit] {
        guard let match = Self.matchQuery(raw) else { return [] }
        let rows = searchRows(match, edition: edition, offset: offset, limit: limit,
                              bookId: bookId, chapter: chapter,
                              scopeSQL: Self.searchScopeSQL(bookId: bookId, chapter: chapter))
        return rows.compactMap { bookId, chapter, verse, text in
            guard let book = books.first(where: { $0.id == bookId }) else { return nil }
            return SearchHit(book: book, chapter: chapter, verse: verse, text: text)
        }
    }

    private static func searchScopeSQL(bookId: Int?, chapter: Int?) -> String {
        var scopeSQL = ""
        if bookId != nil { scopeSQL += " AND v.book_id = ?" }
        if chapter != nil { scopeSQL += " AND v.chapter = ?" }
        return scopeSQL
    }

    private func searchRows(
        _ match: String,
        edition: Edition,
        offset: Int,
        limit: Int,
        bookId: Int?,
        chapter: Int?,
        scopeSQL: String
    ) -> [(Int, Int, Int, String)] {
        querySearch("""
            SELECT v.book_id, v.chapter, v.verse, v.text FROM verses_fts f
            JOIN verses v ON v.id=f.rowid JOIN books b ON b.id=v.book_id
            WHERE f.search_text MATCH ? AND v.version_id=? \(scopeSQL)
            ORDER BY v.id LIMIT ? OFFSET ?
            """) { (Int($0.int(0)), Int($0.int(1)), Int($0.int(2)), $0.string(3)) } bindings: {
            $0.bind(match, at: 1); $0.bind(edition.version, at: 2)
            var index: Int32 = 3
            if let bookId { $0.bind(bookId, at: index); index += 1 }
            if let chapter { $0.bind(chapter, at: index); index += 1 }
            $0.bind(max(1, min(limit, 200)), at: index); $0.bind(max(0, offset), at: index + 1)
        }
    }

    func saved() -> [SavedVerse] {
        queryUser("""
            SELECT id, legacy_edition_id, edition_code, content_revision, content_fingerprint,
                   book_id, chapter, verse, text, note, is_bookmarked, created_at, updated_at
            FROM saved_entries ORDER BY updated_at DESC, id DESC
            """) {
            SavedVerse(id: $0.int64(0), editionId: Int($0.int(1)), editionCode: $0.optional(2),
                       contentRevision: $0.optional(3), contentFingerprint: $0.optional(4),
                       bookId: Int($0.int(5)), chapter: Int($0.int(6)), verse: Int($0.int(7)),
                       text: $0.string(8), note: $0.optional(9), bookmarked: $0.int(10) == 1,
                       createdAt: $0.int64(11), updatedAt: $0.int64(12))
        }
    }

    func currentText(edition: Edition, book: Book, chapter: Int, verse: Int) -> String? {
        query("SELECT text FROM verses WHERE version_id=? AND book_id=? AND chapter=? AND verse=?") {
            $0.string(0)
        } bindings: {
            $0.bind(edition.version, at: 1); $0.bind(book.id, at: 2)
            $0.bind(chapter, at: 3); $0.bind(verse, at: 4)
        }.first
    }

    func setBookmarked(edition: Edition, book: Book, chapter: Int, verse: Verse, bookmarked: Bool) {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        if let id = savedId(editionCode: edition.code, book: book, chapter: chapter, verse: verse.verse) {
            executeUser("UPDATE saved_entries SET is_bookmarked=?, updated_at=? WHERE id=?") {
                $0.bind(bookmarked ? 1 : 0, at: 1); $0.bind(now, at: 2); $0.bind(id, at: 3)
            }
            deleteIfEmpty(id)
        } else if bookmarked {
            executeUser("""
                INSERT INTO saved_entries
                (edition_code,content_revision,content_fingerprint,book_id,chapter,verse,text,note,is_bookmarked,created_at,updated_at)
                VALUES(?,?,?,?,?,?,?,NULL,1,?,?)
                """) {
                $0.bind(edition.code, at: 1); $0.bind(edition.contentRevision, at: 2)
                $0.bind(Self.fingerprint(verse.text), at: 3); $0.bind(book.id, at: 4)
                $0.bind(chapter, at: 5); $0.bind(verse.verse, at: 6); $0.bind(verse.text, at: 7)
                $0.bind(now, at: 8); $0.bind(now, at: 9)
            }
        }
    }

    func saveNote(edition: Edition, book: Book, chapter: Int, verse: Verse, note: String?) {
        let trimmed = note?.trimmingCharacters(in: .whitespacesAndNewlines)
        let value = trimmed?.isEmpty == false ? trimmed : nil
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        if let id = savedId(editionCode: edition.code, book: book, chapter: chapter, verse: verse.verse) {
            executeUser("UPDATE saved_entries SET note=?, updated_at=? WHERE id=?") {
                $0.bind(value, at: 1); $0.bind(now, at: 2); $0.bind(id, at: 3)
            }
            deleteIfEmpty(id)
        } else if let value {
            executeUser("""
                INSERT INTO saved_entries
                (edition_code,content_revision,content_fingerprint,book_id,chapter,verse,text,note,is_bookmarked,created_at,updated_at)
                VALUES(?,?,?,?,?,?,?,?,0,?,?)
                """) {
                $0.bind(edition.code, at: 1); $0.bind(edition.contentRevision, at: 2)
                $0.bind(Self.fingerprint(verse.text), at: 3); $0.bind(book.id, at: 4)
                $0.bind(chapter, at: 5); $0.bind(verse.verse, at: 6); $0.bind(verse.text, at: 7)
                $0.bind(value, at: 8); $0.bind(now, at: 9); $0.bind(now, at: 10)
            }
        }
    }

    private func savedId(editionCode: String, book: Book, chapter: Int, verse: Int) -> Int64? {
        queryUser("SELECT id FROM saved_entries WHERE edition_code=? AND book_id=? AND chapter=? AND verse=?") {
            $0.int64(0)
        } bindings: {
            $0.bind(editionCode, at: 1); $0.bind(book.id, at: 2); $0.bind(chapter, at: 3); $0.bind(verse, at: 4)
        }.first
    }

    private func deleteIfEmpty(_ id: Int64) {
        executeUser("DELETE FROM saved_entries WHERE id=? AND is_bookmarked=0 AND (note IS NULL OR trim(note)='')") {
            $0.bind(id, at: 1)
        }
    }

    func note(edition: Edition, book: Book, chapter: Int, verse: Int) -> String? {
        queryUser("SELECT note FROM saved_entries WHERE edition_code=? AND book_id=? AND chapter=? AND verse=?", { $0.optional(0) }) {
            $0.bind(edition.code, at: 1); $0.bind(book.id, at: 2); $0.bind(chapter, at: 3); $0.bind(verse, at: 4)
        }.first ?? nil
    }

    /// Removes only the bookmark flag. A note and saved text snapshot remain.
    func delete(_ item: SavedVerse) {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        executeUser("UPDATE saved_entries SET is_bookmarked=0, updated_at=? WHERE id=?") {
            $0.bind(now, at: 1); $0.bind(item.id, at: 2)
        }
        deleteIfEmpty(item.id)
    }

    /// Removes only the note. Bookmark state and the saved snapshot remain.
    func deleteNote(_ item: SavedVerse) {
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        executeUser("UPDATE saved_entries SET note=NULL, updated_at=? WHERE id=?") {
            $0.bind(now, at: 1); $0.bind(item.id, at: 2)
        }
        deleteIfEmpty(item.id)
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

    /// Search workers use an independent read-only connection so an abandoned
    /// count query can never block a newer query or chapter loading.
    private func querySearch<T>(_ sql: String, map: (Row) -> T, bindings: (StatementBinder) -> Void = { _ in }) -> [T] {
        var connection: OpaquePointer?
        guard sqlite3_open_v2(searchDBPath, &connection, SQLITE_OPEN_READONLY, nil) == SQLITE_OK else { return [] }
        defer { sqlite3_close(connection) }
        var statement: OpaquePointer?
        guard sqlite3_prepare_v2(connection, sql, -1, &statement, nil) == SQLITE_OK else { return [] }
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

    private struct LegacySavedRow {
        let editionId: Int
        let bookId: Int
        let chapter: Int
        let verse: Int
        let text: String
        let secondaryText: String?
        let note: String?
        let createdAt: Int64
    }

    private func migrateUserDatabase() throws {
        let version = queryUser("PRAGMA user_version") { Int($0.int(0)) }.first ?? 0
        if version >= 3 { return }
        let hasLegacyTable = !queryUser("PRAGMA table_info(bookmarks)") { $0.string(1) }.isEmpty
        let legacyColumns = Set(queryUser("PRAGMA table_info(bookmarks)") { $0.string(1) })
        var rows: [LegacySavedRow] = []
        if hasLegacyTable {
            let secondary = legacyColumns.contains("secondary_text") ? "secondary_text" : "NULL"
            let edition = legacyColumns.contains("edition_id") ? "edition_id" : "1"
            rows = queryUser("SELECT \(edition),book_id,chapter,verse,text,\(secondary),note,created_at FROM bookmarks ORDER BY id") {
                LegacySavedRow(editionId: Int($0.int(0)), bookId: Int($0.int(1)), chapter: Int($0.int(2)),
                               verse: Int($0.int(3)), text: $0.string(4), secondaryText: $0.optional(5),
                               note: $0.optional(6), createdAt: $0.int64(7))
            }
        }
        try executeUserOrThrow("BEGIN IMMEDIATE")
        do {
            try executeUserOrThrow("""
                CREATE TABLE saved_entries (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    edition_code TEXT, content_revision TEXT, content_fingerprint TEXT,
                    legacy_edition_id INTEGER, book_id INTEGER NOT NULL, chapter INTEGER NOT NULL,
                    verse INTEGER NOT NULL, text TEXT NOT NULL, secondary_text TEXT, note TEXT,
                    is_bookmarked INTEGER NOT NULL DEFAULT 1, created_at INTEGER NOT NULL,
                    updated_at INTEGER NOT NULL,
                    UNIQUE (edition_code, book_id, chapter, verse)
                )
                """)
            for row in rows {
                let identity = classifyLegacyEdition(row)
                try executeUserOrThrow("""
                    INSERT INTO saved_entries
                    (edition_code,content_revision,content_fingerprint,legacy_edition_id,book_id,chapter,verse,text,secondary_text,note,is_bookmarked,created_at,updated_at)
                    VALUES(?,?,?,?,?,?,?,?,?,?,1,?,?)
                    """) {
                    $0.bind(identity.code, at: 1); $0.bind(identity.revision, at: 2)
                    $0.bind(Self.fingerprint(row.text), at: 3); $0.bind(row.editionId, at: 4)
                    $0.bind(row.bookId, at: 5); $0.bind(row.chapter, at: 6); $0.bind(row.verse, at: 7)
                    $0.bind(row.text, at: 8); $0.bind(row.secondaryText, at: 9); $0.bind(row.note, at: 10)
                    $0.bind(row.createdAt, at: 11); $0.bind(row.createdAt, at: 12)
                }
            }
            if hasLegacyTable { try executeUserOrThrow("DROP TABLE bookmarks") }
            try executeUserOrThrow("PRAGMA user_version = 3")
            try executeUserOrThrow("COMMIT")
        } catch {
            try? executeUserOrThrow("ROLLBACK")
            throw error
        }
    }

    private func classifyLegacyEdition(_ row: LegacySavedRow) -> (code: String?, revision: String?) {
        if row.editionId != 7 {
            return query("SELECT code,content_revision FROM editions WHERE id=?") { ($0.string(0), $0.string(1)) } bindings: {
                $0.bind(row.editionId, at: 1)
            }.first ?? (nil, nil)
        }
        let digest = Self.fingerprint(row.text)
        let current = query("""
            SELECT e.content_revision,v.text FROM editions e JOIN verses v ON v.version_id=e.primary_version_id
            WHERE e.code='quran_deepseek_zh' AND v.book_id=? AND v.chapter=? AND v.verse=?
            """) { ($0.string(0), $0.string(1)) } bindings: {
                $0.bind(row.bookId, at: 1); $0.bind(row.chapter, at: 2); $0.bind(row.verse, at: 3)
            }.first
        let historical = query("""
            SELECT edition_code,revision FROM historical_verse_fingerprints
            WHERE book_id=? AND chapter=? AND verse=? AND fingerprint=?
            ORDER BY CASE WHEN edition_code='quran_deepseek_zh' THEN 0 ELSE 1 END, revision DESC LIMIT 1
            """) { ($0.string(0), $0.string(1)) } bindings: {
                $0.bind(row.bookId, at: 1); $0.bind(row.chapter, at: 2); $0.bind(row.verse, at: 3); $0.bind(digest, at: 4)
            }.first
        let replacedAt: Int64 = 1_796_977_620_000
        if let historical, row.createdAt < replacedAt, historical.0 == "quran_ds_zh" { return historical }
        if let current, current.1 == row.text { return ("quran_deepseek_zh", current.0) }
        return historical ?? (nil, nil)
    }

    private func executeUserOrThrow(_ sql: String) throws {
        guard sqlite3_exec(user, sql, nil, nil, nil) == SQLITE_OK else { throw LibraryError.database }
    }

    private func executeUserOrThrow(_ sql: String, bindings: (StatementBinder) -> Void) throws {
        var statement: OpaquePointer?
        guard sqlite3_prepare_v2(user, sql, -1, &statement, nil) == SQLITE_OK else { throw LibraryError.database }
        defer { sqlite3_finalize(statement) }
        bindings(StatementBinder(statement: statement))
        guard sqlite3_step(statement) == SQLITE_DONE else { throw LibraryError.database }
    }

    private static func fingerprint(_ text: String) -> String {
        SHA256.hash(data: Data(text.utf8)).map { String(format: "%02x", $0) }.joined()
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
    func bind(_ value: Int64, at index: Int32) { sqlite3_bind_int64(statement, index, value) }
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
