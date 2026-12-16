import SwiftUI
import AVFoundation
import Combine

@MainActor
final class ReaderViewModel: ObservableObject {
    enum Tab { case read, search, bookmarks }
    @Published private(set) var library: ScriptureLibrary?
    @Published var error: String?
    @Published var edition: Edition? {
        didSet {
            guard let edition else { return }
            UserDefaults.standard.set(edition.id, forKey: "edition")
            synthesizer.stop()
            speakingVerse = nil
            speakingChapter = nil
            searchBookId = nil
            searchChapter = nil
            query = ""
            hits = []
            tab = .read
        }
    }
    @Published var tab: Tab = .read
    @Published var query = "" { didSet { performSearch() } }
    @Published var hits: [SearchHit] = []
    @Published var searchTotal = 0
    @Published var searchTotalKnown = false
    @Published var countingSearch = false
    @Published var searching = false
    @Published var loadingMore = false
    @Published var searchBookId: Int? = nil
    @Published var searchChapter: Int? = nil
    @Published var saved: [SavedVerse] = []
    @Published var fontSize = 18.0
    @Published var noteDraft = ""
    @Published var speechMessage: String?
    @Published var navigationPath = NavigationPath()
    @Published var speakingVerse: Int?
    @Published var speakingChapter: Int?
    private let synthesizer = OfflineSpeaker()
    private var searchGeneration = 0
    private var queuedSearch: DispatchWorkItem?

    init() {
        do {
            let library = try ScriptureLibrary()
            self.library = library
            let id = UserDefaults.standard.integer(forKey: "edition")
            edition = library.editions.first { $0.id == id }
            saved = library.saved()
        } catch { self.error = error.localizedDescription }
    }

    var language: String { edition?.language ?? Locale.current.language.languageCode?.identifier ?? "en" }
    var books: [Book] { library.map { $0.books(for: edition!) } ?? [] }
    func name(_ book: Book) -> String { library!.name(of: book, edition: edition!) }
    func reference(_ book: Book, chapter: Int, verse: Int) -> String {
        edition!.isQuran ? "\(name(book)) \(book.sort):\(verse)" : "\(name(book)) \(chapter):\(verse)"
    }
    func performSearch() {
        searchGeneration += 1
        queuedSearch?.cancel()
        let generation = searchGeneration
        let requestedQuery = query
        let requestedBookId = searchBookId
        let requestedChapter = searchChapter
        hits = []
        searchTotal = 0
        searchTotalKnown = false
        countingSearch = false
        loadingMore = false
        guard !requestedQuery.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
              let library, let requestedEdition = edition else { searching = false; return }
        searching = true
        let work = DispatchWorkItem { [weak self] in
            let hits = library.searchHits(requestedQuery, edition: requestedEdition,
                                          bookId: requestedBookId, chapter: requestedChapter)
            DispatchQueue.main.async { [weak self] in
                guard let self, self.searchGeneration == generation,
                      self.edition?.code == requestedEdition.code, self.query == requestedQuery,
                      self.searchBookId == requestedBookId, self.searchChapter == requestedChapter else { return }
                self.hits = hits
                self.searching = false
                if hits.count < 50 {
                    self.searchTotal = hits.count
                    self.searchTotalKnown = true
                } else {
                    self.startSearchCount(generation: generation, query: requestedQuery,
                                          edition: requestedEdition, bookId: requestedBookId,
                                          chapter: requestedChapter)
                    self.startSearchStreaming(generation: generation, query: requestedQuery,
                                              edition: requestedEdition, bookId: requestedBookId,
                                              chapter: requestedChapter, offset: 50)
                }
            }
        }
        queuedSearch = work
        DispatchQueue.global(qos: .userInitiated).asyncAfter(deadline: .now() + 0.25, execute: work)
    }

    private func startSearchCount(generation: Int, query: String, edition: Edition, bookId: Int?, chapter: Int?) {
        countingSearch = true
        guard let library else { countingSearch = false; return }
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            let total = library.searchCount(query, edition: edition, bookId: bookId, chapter: chapter)
            DispatchQueue.main.async { [weak self] in
                guard let self, self.searchGeneration == generation,
                      self.edition?.code == edition.code, self.query == query,
                      self.searchBookId == bookId, self.searchChapter == chapter else { return }
                self.searchTotal = total
                self.searchTotalKnown = true
                self.countingSearch = false
            }
        }
    }

    private func startSearchStreaming(
        generation: Int, query: String, edition: Edition, bookId: Int?, chapter: Int?, offset: Int
    ) {
        guard let library else { loadingMore = false; return }
        loadingMore = true
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            let page = library.searchHits(query, edition: edition, offset: offset, limit: 20,
                                          bookId: bookId, chapter: chapter)
            DispatchQueue.main.async { [weak self] in
                guard let self, self.searchGeneration == generation,
                      self.edition?.code == edition.code, self.query == query,
                      self.searchBookId == bookId, self.searchChapter == chapter else { return }
                if page.isEmpty {
                    self.searchTotal = self.hits.count
                    self.searchTotalKnown = true
                    self.countingSearch = false
                    self.loadingMore = false
                    return
                }
                self.hits += page
                if page.count < 20 || (self.searchTotalKnown && self.hits.count >= self.searchTotal) {
                    if page.count < 20 {
                        self.searchTotal = self.hits.count
                        self.searchTotalKnown = true
                        self.countingSearch = false
                    }
                    self.loadingMore = false
                    return
                }
                self.startSearchStreaming(generation: generation, query: query, edition: edition,
                                          bookId: bookId, chapter: chapter, offset: self.hits.count)
            }
        }
    }

    func loadMoreSearch() {
        guard !searching, !loadingMore, (!searchTotalKnown || hits.count < searchTotal),
              let library, let requestedEdition = edition else { return }
        let generation = searchGeneration
        let requestedQuery = query
        let requestedBookId = searchBookId
        let requestedChapter = searchChapter
        let offset = hits.count
        loadingMore = true
        DispatchQueue.global(qos: .userInitiated).async { [weak self] in
            let hits = library.searchHits(requestedQuery, edition: requestedEdition, offset: offset,
                                          bookId: requestedBookId, chapter: requestedChapter)
            DispatchQueue.main.async { [weak self] in
                guard let self, self.searchGeneration == generation,
                      self.edition?.code == requestedEdition.code, self.query == requestedQuery,
                      self.searchBookId == requestedBookId, self.searchChapter == requestedChapter else { return }
                var known = Set(self.hits.map(\.id))
                self.hits += hits.filter { known.insert($0.id).inserted }
                if hits.count < 50 {
                    self.searchTotal = self.hits.count
                    self.searchTotalKnown = true
                    self.countingSearch = false
                }
                self.loadingMore = false
            }
        }
    }
    func setSearchScope(bookId: Int?, chapter: Int?) {
        let book = bookId.flatMap { id in books.first { $0.id == id } }
        searchBookId = book?.id
        searchChapter = book.flatMap { selected in
            chapter.flatMap { (1...selected.chapters).contains($0) ? $0 : nil }
        }
        performSearch()
    }

    func pauseSearch() {
        searchGeneration += 1
        queuedSearch?.cancel()
        searching = false
        loadingMore = false
        countingSearch = false
    }

    func resumeSearchIfNeeded() {
        if !query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
           !searching, !loadingMore,
           (!searchTotalKnown || hits.count < searchTotal) {
            performSearch()
        }
    }

    func searchInBook(_ book: Book) { openSearchScope(bookId: book.id, chapter: nil) }

    func searchInChapter(_ book: Book, chapter: Int) { openSearchScope(bookId: book.id, chapter: chapter) }

    private func openSearchScope(bookId: Int, chapter: Int?) {
        guard let book = books.first(where: { $0.id == bookId }) else { return }
        stopSpeech()
        tab = .search
        searchBookId = book.id
        searchChapter = chapter.flatMap { (1...book.chapters).contains($0) ? $0 : nil }
        query = ""
        performSearch()
    }
    func refreshSaved() { saved = library?.saved() ?? [] }
    func openSaved(_ item: SavedVerse) {
        guard let library, let code = item.editionCode,
              let edition = library.editions.first(where: { $0.code == code }),
              let book = library.books.first(where: { $0.id == item.bookId }) else { return }
        if self.edition?.id != edition.id { self.edition = edition }
        tab = .read
        navigationPath = NavigationPath()
        navigationPath.append(ReaderRoute(book: book, chapter: item.chapter, focusVerse: item.verse))
    }
    func openCurrentVerse(bookId: Int, chapter: Int, verse: Int) {
        guard let library, let book = library.books.first(where: { $0.id == bookId }) else { return }
        if edition?.collection != book.collection {
            let preferredCode = book.collection == 2 ? "quran_deepseek_zh" : edition?.code ?? "kjv"
            guard let target = library.editions.first(where: { $0.code == preferredCode && $0.collection == book.collection })
                    ?? library.editions.first(where: { $0.collection == book.collection }) else { return }
            edition = target
        }
        tab = .read
        navigationPath = NavigationPath()
        navigationPath.append(ReaderRoute(book: book, chapter: chapter, focusVerse: verse))
    }
    func name(of book: Book, edition: Edition) -> String? {
        library?.name(of: book, edition: edition)
    }
    func isSaved(_ book: Book, chapter: Int, verse: Int) -> Bool {
        saved.contains { $0.editionCode == edition?.code && $0.bookId == book.id && $0.chapter == chapter && $0.verse == verse && $0.bookmarked }
    }
    func toggleBookmark(_ book: Book, chapter: Int, verse: Verse) {
        guard let library, let edition else { return }
        library.setBookmarked(edition: edition, book: book, chapter: chapter, verse: verse,
                              bookmarked: !isSaved(book, chapter: chapter, verse: verse.verse))
        refreshSaved()
    }
    func saveNote(_ book: Book, chapter: Int, verse: Verse, note: String? = nil) {
        let value = note ?? noteDraft
        library?.saveNote(edition: edition!, book: book, chapter: chapter, verse: verse, note: value)
        refreshSaved()
    }
    func loadNote(_ book: Book, chapter: Int, verse: Verse) { noteDraft = library?.note(edition: edition!, book: book, chapter: chapter, verse: verse.verse) ?? "" }
    func deleteNote(_ item: SavedVerse) { library?.deleteNote(item); refreshSaved() }
    func currentText(of item: SavedVerse, edition: Edition) -> String? {
        guard let book = library?.books.first(where: { $0.id == item.bookId }) else { return nil }
        return library?.currentText(edition: edition, book: book, chapter: item.chapter, verse: item.verse)
    }
    func savedReference(_ item: SavedVerse, edition: Edition) -> String {
        guard let book = library?.books.first(where: { $0.id == item.bookId }) else { return "?" }
        let name = library?.name(of: book, edition: edition) ?? book.englishName
        return edition.isQuran ? "\(name) \(book.sort):\(item.verse)" : "\(name) \(item.chapter):\(item.verse)"
    }
    func speakBook(_ book: Book, bismillah: String? = nil) {
        if synthesizer.isChapter && (synthesizer.isPlaying || synthesizer.isPaused) {
            synthesizer.pauseResume()
            objectWillChange.send()
            return
        }
        startBookSpeech(book, chapter: 1, verse: 1, bismillah: bismillah)
    }

    func speakFromVerse(_ verse: Verse, book: Book, chapter: Int) {
        if synthesizer.currentChapter == chapter && synthesizer.currentVerse == verse.verse &&
            (synthesizer.isPlaying || synthesizer.isPaused) {
            synthesizer.pauseResume()
            objectWillChange.send()
            return
        }
        startBookSpeech(book, chapter: chapter, verse: verse.verse, bismillah: nil)
    }

    private func startBookSpeech(_ book: Book, chapter: Int, verse: Int, bismillah: String?) {
        guard let edition, let library else { return }
        var rows = library.bookVerses(edition: edition, book: book, fromChapter: chapter, fromVerse: verse)
        if verse == 1, let bismillah, !bismillah.isEmpty {
            rows.insert(SpokenVerse(bookId: book.id, chapter: chapter, verse: 1, text: bismillah), at: 0)
        }
        guard !rows.isEmpty else { return }
        synthesizer.start(rows, language: edition.speechLanguage, chapter: true) { [weak self] spokenChapter, spokenVerse in
            Task { @MainActor in
                self?.speakingVerse = spokenVerse
                self?.speakingChapter = spokenChapter
            }
        } completion: { [weak self] in
            Task { @MainActor in
                self?.speakingVerse = nil
                self?.speakingChapter = nil
            }
        }
        objectWillChange.send()
    }
    var isSpeaking: Bool { synthesizer.isPlaying }
    func stopSpeech() { synthesizer.stop(); speakingVerse = nil; speakingChapter = nil }
}

final class OfflineSpeaker: NSObject, AVSpeechSynthesizerDelegate {
    private let synth = AVSpeechSynthesizer()
    private var queue: [(SpokenVerse, AVSpeechUtterance)] = []
    private var onVerse: ((Int, Int) -> Void)?
    private var completion: (() -> Void)?
    private var stopped = false
    private(set) var isChapter = false
    private(set) var currentVerse: Int?
    private(set) var currentChapter: Int?
    var isPlaying: Bool { synth.isSpeaking && !synth.isPaused }
    var isPaused: Bool { synth.isPaused }

    override init() { super.init(); synth.delegate = self }
    func start(_ verses: [SpokenVerse], language: String, chapter: Bool, onVerse: @escaping (Int, Int) -> Void, completion: @escaping () -> Void) {
        stop()
        guard let voice = AVSpeechSynthesisVoice(language: language), AVSpeechSynthesisVoice.speechVoices().contains(where: { $0.language == voice.language }) else { return }
        isChapter = chapter; self.onVerse = onVerse; self.completion = completion; stopped = false
        queue = verses.map { verse in
            let utterance = AVSpeechUtterance(string: verse.text)
            utterance.voice = voice; utterance.rate = AVSpeechUtteranceDefaultSpeechRate
            return (verse, utterance)
        }
        for (_, utterance) in queue { synth.speak(utterance) }
    }
    func pauseResume() {
        if synth.isPaused { synth.continueSpeaking() } else { synth.pauseSpeaking(at: .word) }
    }
    func stop() {
        stopped = true; synth.stopSpeaking(at: .immediate); queue = []
        currentVerse = nil; currentChapter = nil; onVerse = nil; completion?(); completion = nil
    }
    func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didStart utterance: AVSpeechUtterance) {
        guard let row = queue.first(where: { $0.1 === utterance }) else { return }
        currentVerse = row.0.verse; currentChapter = row.0.chapter; onVerse?(row.0.chapter, row.0.verse)
    }
    func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        if !stopped && queue.last?.1 === utterance {
            stopped = true; currentVerse = nil; currentChapter = nil; completion?()
        }
    }
}
