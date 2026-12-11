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
            query = ""
            hits = []
            tab = .read
        }
    }
    @Published var tab: Tab = .read
    @Published var query = "" { didSet { performSearch() } }
    @Published var hits: [SearchHit] = []
    @Published var saved: [SavedVerse] = []
    @Published var fontSize = 18.0
    @Published var noteDraft = ""
    @Published var speechMessage: String?
    @Published var navigationPath = NavigationPath()
    @Published var speakingVerse: Int?
    private let synthesizer = OfflineSpeaker()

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
        guard !query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty, let library, let edition else { hits = []; return }
        hits = library.search(query, edition: edition)
    }
    func refreshSaved() { saved = library?.saved() ?? [] }
    func openSaved(_ item: SavedVerse) {
        guard let library, let edition = library.editions.first(where: { $0.id == item.editionId }),
              let book = library.books.first(where: { $0.id == item.bookId }) else { return }
        if self.edition?.id != edition.id { self.edition = edition }
        tab = .read
        navigationPath = NavigationPath()
        navigationPath.append(ReaderRoute(book: book, chapter: item.chapter))
    }
    func name(of book: Book, edition: Edition) -> String? {
        library?.name(of: book, edition: edition)
    }
    func isSaved(_ book: Book, chapter: Int, verse: Int) -> Bool {
        saved.contains { $0.editionId == edition!.id && $0.bookId == book.id && $0.chapter == chapter && $0.verse == verse }
    }
    func toggleBookmark(_ book: Book, chapter: Int, verse: Verse) {
        guard let library, let edition else { return }
        if isSaved(book, chapter: chapter, verse: verse.verse) { library.delete(edition: edition, book: book, chapter: chapter, verse: verse.verse) }
        else { library.save(edition: edition, book: book, chapter: chapter, verse: verse) }
        refreshSaved()
    }
    func saveNote(_ book: Book, chapter: Int, verse: Verse) {
        library?.save(edition: edition!, book: book, chapter: chapter, verse: verse, note: noteDraft.trimmingCharacters(in: .whitespacesAndNewlines))
        refreshSaved()
    }
    func loadNote(_ book: Book, chapter: Int, verse: Verse) { noteDraft = library?.note(edition: edition!, book: book, chapter: chapter, verse: verse.verse) ?? "" }
    func speak(_ verses: [Verse], bismillah: String? = nil) {
        if synthesizer.isChapter && (synthesizer.isPlaying || synthesizer.isPaused) {
            synthesizer.pauseResume()
            objectWillChange.send()
            return
        }
        guard let edition else { return }
        let rows = (bismillah.map { [Verse(verse: 1, text: $0, paragraphStart: false)] } ?? []) + verses
        synthesizer.start(rows, language: edition.speechLanguage, chapter: true) { [weak self] verse in
            Task { @MainActor in self?.speakingVerse = verse }
        } completion: { [weak self] in Task { @MainActor in self?.speakingVerse = nil } }
        objectWillChange.send()
    }
    func speak(_ verse: Verse) {
        if !synthesizer.isChapter && synthesizer.currentVerse == verse.verse { synthesizer.pauseResume(); return }
        guard let edition else { return }
        synthesizer.start([verse], language: edition.speechLanguage, chapter: false) { [weak self] _ in
            Task { @MainActor in self?.speakingVerse = verse.verse }
        } completion: { [weak self] in Task { @MainActor in self?.speakingVerse = nil } }
        objectWillChange.send()
    }
    var isSpeaking: Bool { synthesizer.isPlaying }
    func stopSpeech() { synthesizer.stop(); speakingVerse = nil }
}

final class OfflineSpeaker: NSObject, AVSpeechSynthesizerDelegate {
    private let synth = AVSpeechSynthesizer()
    private var queue: [(Verse, AVSpeechUtterance)] = []
    private var onVerse: ((Int) -> Void)?
    private var completion: (() -> Void)?
    private var stopped = false
    private(set) var isChapter = false
    private(set) var currentVerse: Int?
    var isPlaying: Bool { synth.isSpeaking && !synth.isPaused }
    var isPaused: Bool { synth.isPaused }

    override init() { super.init(); synth.delegate = self }
    func start(_ verses: [Verse], language: String, chapter: Bool, onVerse: @escaping (Int) -> Void, completion: @escaping () -> Void) {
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
        currentVerse = nil; onVerse = nil; completion?(); completion = nil
    }
    func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didStart utterance: AVSpeechUtterance) {
        guard let row = queue.first(where: { $0.1 === utterance }) else { return }
        currentVerse = row.0.verse; onVerse?(row.0.verse)
    }
    func speechSynthesizer(_ synthesizer: AVSpeechSynthesizer, didFinish utterance: AVSpeechUtterance) {
        if !stopped && queue.last?.1 === utterance { stopped = true; currentVerse = nil; completion?() }
    }
}
