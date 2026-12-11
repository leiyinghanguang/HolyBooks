import SwiftUI

@main
struct HolyBooksApp: App {
    @StateObject private var model = ReaderViewModel()
    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(model)
                .environment(\.locale, Locale(identifier: model.language))
                .environment(\.layoutDirection, model.language == "ar" ? .rightToLeft : .leftToRight)
                .id(model.language)
        }
    }
}

struct RootView: View {
    @EnvironmentObject private var model: ReaderViewModel
    var body: some View {
        if let error = model.error { ContentUnavailableView("Database error", systemImage: "exclamationmark.triangle", description: Text(error)) }
        else if model.library == nil { ProgressView() }
        else if model.edition == nil { EditionPicker() }
        else { HomeView() }
    }
}

struct EditionPicker: View {
    @EnvironmentObject private var model: ReaderViewModel
    @Environment(\.dismiss) private var dismiss
    var body: some View {
        NavigationStack {
            List {
                Section("圣经 / Bible") {
                    ForEach(model.library?.editions.filter { !$0.isQuran } ?? []) { edition in
                        Button { model.edition = edition; dismiss() } label: {
                            EditionLabel(edition: edition, selected: model.edition == edition)
                        }
                    }
                }
                Section("古兰经 / Quran") {
                    ForEach(model.library?.editions.filter(\.isQuran) ?? []) { edition in
                        Button { model.edition = edition; dismiss() } label: {
                            EditionLabel(edition: edition, selected: model.edition == edition)
                        }
                    }
                }
            }
            .navigationTitle("choose_edition".localized(model.language))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                if model.edition != nil { Button("close".localized(model.language)) { dismiss() } }
            }
        }
    }
}

private struct EditionLabel: View {
    let edition: Edition
    let selected: Bool
    var body: some View {
        HStack {
            Text(edition.displayName).font(.headline)
            Spacer()
            Text(edition.badge).font(.caption).foregroundStyle(.secondary)
            if selected { Image(systemName: "checkmark.circle.fill").foregroundStyle(.tint) }
        }
        .padding(.vertical, 6)
    }
}

struct HomeView: View {
    @EnvironmentObject private var model: ReaderViewModel
    @State private var picker = false
    @State private var about = false
    var body: some View {
        TabView(selection: $model.tab) {
            NavigationStack(path: $model.navigationPath) {
                LibraryView(picker: $picker)
                    .navigationDestination(for: ReaderRoute.self) { route in
                        ReaderView(book: route.book, chapter: route.chapter)
                    }
                    .navigationDestination(for: Book.self) { book in
                        if book.collection == 2 || book.chapters <= 1 { ReaderView(book: book, chapter: 1) }
                        else { ChaptersView(book: book) }
                    }
            }
            .tabItem { Label("tab_read".localized(model.language), systemImage: "book") }
            .tag(ReaderViewModel.Tab.read)
            NavigationStack { SearchView() }
                .tabItem { Label("tab_search".localized(model.language), systemImage: "magnifyingglass") }
                .tag(ReaderViewModel.Tab.search)
            NavigationStack { SavedView() }
                .tabItem { Label("tab_bookmarks".localized(model.language), systemImage: "bookmark") }
                .tag(ReaderViewModel.Tab.bookmarks)
        }
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) { Button { picker = true } label: { Image(systemName: "translate") } }
                .accessibilityLabel("switch_edition".localized(model.language))
            ToolbarItem(placement: .topBarTrailing) { Button { about = true } label: { Image(systemName: "info.circle") } }
        }
        .sheet(isPresented: $picker) { EditionPicker() }
        .alert("about".localized(model.language), isPresented: $about) {
            Button("close".localized(model.language), role: .cancel) {}
        } message: { Text("about_text".localized(model.language)) }
    }
}

struct LibraryView: View {
    @EnvironmentObject private var model: ReaderViewModel
    @Binding var picker: Bool
    var body: some View {
        List {
            Button { picker = true } label: {
                VStack(alignment: .leading, spacing: 10) {
                    Text(model.edition!.displayName).font(.headline).foregroundStyle(.primary)
                    Label("switch_edition".localized(model.language), systemImage: "translate")
                        .font(.callout.weight(.semibold))
                }
            }
            .accessibilityHint("switch_edition_hint".localized(model.language))
            if let edition = model.edition, edition.isQuran {
                Section("quran_collection".localized(model.language)) {
                    ForEach(model.books) { book in BookLink(book: book) }
                }
            } else {
                Section("old_testament".localized(model.language)) {
                    ForEach(model.books.filter { $0.sort <= 39 }) { book in BookLink(book: book) }
                }
                Section("new_testament".localized(model.language)) {
                    ForEach(model.books.filter { $0.sort > 39 }) { book in BookLink(book: book) }
                }
            }
        }
        .navigationTitle("tab_read".localized(model.language))
        .navigationBarTitleDisplayMode(.inline)
    }
}

struct BookLink: View {
    @EnvironmentObject private var model: ReaderViewModel
    let book: Book
    var body: some View {
        NavigationLink(value: book) {
            HStack {
                Text(model.name(book))
                Spacer()
                Text("\(book.verseCount) " + "verses".localized(model.language))
                    .font(.caption).foregroundStyle(.secondary)
            }
        }
    }
}

struct ChaptersView: View {
    @EnvironmentObject private var model: ReaderViewModel
    let book: Book
    private let columns = [GridItem(.adaptive(minimum: 56))]
    var body: some View {
        ScrollView {
            LazyVGrid(columns: columns, spacing: 12) {
                ForEach(1...book.chapters, id: \.self) { chapter in
                    NavigationLink("\(chapter)") { ReaderView(book: book, chapter: chapter) }
                        .frame(height: 48).background(.quaternary, in: RoundedRectangle(cornerRadius: 10))
                }
            }.padding()
        }
        .navigationTitle(model.name(book))
    }
}

struct ReaderRoute: Hashable {
    let book: Book
    let chapter: Int
}

struct ReaderView: View {
    @EnvironmentObject private var model: ReaderViewModel
    let book: Book
    let chapter: Int
    @State private var verses: [Verse] = []
    @State private var bismillah: String?
    @State private var selected: Verse?
    @State private var editingNote = false
    @State private var chapterNumber: Int
    init(book: Book, chapter: Int) { self.book = book; self.chapter = chapter; _chapterNumber = State(initialValue: chapter) }
    var body: some View {
        ScrollViewReader { proxy in
            List {
                if model.edition!.code == "quran_ar", let bismillah {
                    Text(bismillah).font(.title3).multilineTextAlignment(.center)
                        .frame(maxWidth: .infinity).environment(\.layoutDirection, .rightToLeft)
                }
                ForEach(verses) { verse in
                    HStack(alignment: .top, spacing: 10) {
                        Text("\(verse.verse)").font(.caption).foregroundStyle(.tint).frame(width: 28, alignment: .leading)
                        Text(verse.text)
                            .font(.system(size: model.fontSize, design: .serif))
                            .lineSpacing(model.fontSize * 0.45)
                            .frame(maxWidth: .infinity, alignment: model.language == "ar" ? .trailing : .leading)
                            .multilineTextAlignment(model.language == "ar" ? .trailing : .leading)
                            .environment(\.layoutDirection, model.language == "ar" ? .rightToLeft : .leftToRight)
                    }
                    .padding(.vertical, 5)
                    .listRowBackground(model.speakingVerse == verse.verse ? Color.accentColor.opacity(0.12) : Color.clear)
                    .contentShape(Rectangle())
                    .onTapGesture { selected = verse }
                    .id(verse.id)
                }
            }
            .listStyle(.plain)
            .navigationTitle(model.name(book))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { toolbar }
            .safeAreaInset(edge: .bottom) {
                HStack {
                    Button { navigate(-1) } label: { Label("previous_chapter".localized(model.language), systemImage: "chevron.left") }
                    Spacer()
                    Button { model.speak(verses, bismillah: bismillah) } label: {
                        Image(systemName: model.isSpeaking ? "pause.fill" : "speaker.wave.2.fill")
                    }
                    .accessibilityLabel("listen_chapter".localized(model.language))
                    Spacer()
                    Button { navigate(1) } label: { Label("next_chapter".localized(model.language), systemImage: "chevron.right") }
                }.padding().background(.bar)
            }
            .onAppear { load() }
            .onDisappear { model.stopSpeech() }
            .confirmationDialog(model.reference(book, chapter: chapterNumber, verse: selected?.verse ?? 1), isPresented: Binding(get: { selected != nil }, set: { if !$0 { selected = nil } }), titleVisibility: .visible) {
                if let selected {
                    Button("listen_verse".localized(model.language)) { model.speak(selected) }
                    Button(model.isSaved(book, chapter: chapterNumber, verse: selected.verse) ? "remove_bookmark".localized(model.language) : "bookmark".localized(model.language)) {
                        model.toggleBookmark(book, chapter: chapterNumber, verse: selected)
                    }
                    Button("note".localized(model.language)) { model.loadNote(book, chapter: chapterNumber, verse: selected); editingNote = true }
                    Button("copy".localized(model.language)) { UIPasteboard.general.string = selected.text }
                    Button("share".localized(model.language)) {
                        let activity = UIActivityViewController(activityItems: [selected.text + "\n\n" + model.reference(book, chapter: chapterNumber, verse: selected.verse)], applicationActivities: nil)
                        UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow }.first?.rootViewController?.present(activity, animated: true)
                    }
                    Button("cancel".localized(model.language), role: .cancel) { self.selected = nil }
                }
            }
            .sheet(isPresented: $editingNote) {
                NavigationStack {
                    TextEditor(text: $model.noteDraft).padding()
                        .navigationTitle("note".localized(model.language))
                        .toolbar { Button("save".localized(model.language)) {
                            if let selected { model.saveNote(book, chapter: chapterNumber, verse: selected) }
                            editingNote = false
                        } }
                }
            }
        }
    }

    @ToolbarContentBuilder private var toolbar: some ToolbarContent {
        ToolbarItemGroup(placement: .topBarTrailing) {
            Button { model.fontSize = max(13, model.fontSize - 1) } label: { Text("A−") }
            Button { model.fontSize = min(32, model.fontSize + 1) } label: { Text("A+") }
            if model.speakingVerse != nil { Button { model.stopSpeech() } label: { Image(systemName: "stop.fill") } }
        }
    }

    private func load() {
        verses = model.library!.chapter(edition: model.edition!, book: book, chapter: chapterNumber)
        bismillah = model.library!.bismillah(book: book, edition: model.edition!)
        model.refreshSaved()
    }
    private func navigate(_ delta: Int) {
        model.stopSpeech()
        if book.collection == 2 {
            guard let index = model.books.firstIndex(of: book), let next = model.books[safe: index + delta] else { return }
            model.navigationPath = NavigationPath()
            model.navigationPath.append(ReaderRoute(book: next, chapter: 1))
        } else {
            let next = chapterNumber + delta
            if (1...book.chapters).contains(next) { chapterNumber = next; load() }
        }
    }
}

private extension Array { subscript(safe index: Int) -> Element? { indices.contains(index) ? self[index] : nil } }

struct SearchView: View {
    @EnvironmentObject private var model: ReaderViewModel
    var body: some View {
        List(model.hits) { hit in
            NavigationLink {
                ReaderView(book: hit.book, chapter: hit.chapter)
            } label: {
                VStack(alignment: .leading, spacing: 5) {
                    Text(model.reference(hit.book, chapter: hit.chapter, verse: hit.verse)).font(.caption).foregroundStyle(.tint)
                    Text(hit.text).lineLimit(3)
                        .environment(\.layoutDirection, model.language == "ar" ? .rightToLeft : .leftToRight)
                }
            }
        }
        .overlay { if model.query.isEmpty { ContentUnavailableView("search_empty".localized(model.language), systemImage: "magnifyingglass") }
            else if model.hits.isEmpty { ContentUnavailableView("no_results".localized(model.language), systemImage: "text.magnifyingglass") } }
        .searchable(text: $model.query, prompt: "search_hint".localized(model.language))
        .navigationTitle("tab_search".localized(model.language))
    }
}

struct SavedView: View {
    @EnvironmentObject private var model: ReaderViewModel
    var body: some View {
        List {
            ForEach(model.saved) { item in
                if let edition = model.library?.editions.first(where: { $0.id == item.editionId }),
                   let book = model.library?.books.first(where: { $0.id == item.bookId }),
                   let name = model.name(of: book, edition: edition) {
                    Button { model.openSaved(item) } label: {
                        VStack(alignment: .leading, spacing: 5) {
                            Text("\(edition.badge) · \(name) \(item.chapter):\(item.verse)").font(.caption).foregroundStyle(.tint)
                            Text(item.text).lineLimit(3)
                            if let note = item.note, !note.isEmpty { Text(note).font(.caption).foregroundStyle(.secondary).lineLimit(2) }
                        }
                    }
                }
            }.onDelete { indexSet in indexSet.forEach { model.library?.delete(model.saved[$0]) }; model.refreshSaved() }
        }
        .overlay { if model.saved.isEmpty { ContentUnavailableView("no_bookmarks".localized(model.language), systemImage: "bookmark") } }
        .navigationTitle("tab_bookmarks".localized(model.language))
        .onAppear { model.refreshSaved() }
    }
}

private extension String {
    func localized(_ language: String) -> String {
        let table = LocaleStrings.values[language] ?? LocaleStrings.values["en"]!
        return table[self] ?? self
    }
}
