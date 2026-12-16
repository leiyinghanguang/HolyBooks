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
                        ReaderView(book: route.book, chapter: route.chapter, focusVerse: route.focusVerse)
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
        .onChange(of: model.tab) { newTab in
            if newTab == .search {
                model.resumeSearchIfNeeded()
            } else {
                model.pauseSearch()
            }
        }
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
        VStack(spacing: 0) {
            ScrollView {
                LazyVGrid(columns: columns, spacing: 12) {
                    ForEach(1...book.chapters, id: \.self) { chapter in
                        NavigationLink("\(chapter)") { ReaderView(book: book, chapter: chapter) }
                            .frame(height: 48).background(.quaternary, in: RoundedRectangle(cornerRadius: 10))
                    }
                }.padding()
            }
            Divider()
            Button { model.searchInBook(book) } label: {
                Label("search_this_book".localized(model.language), systemImage: "magnifyingglass")
                    .frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent)
            .padding(.horizontal).padding(.vertical, 8)
            .background(.bar)
        }
        .navigationTitle(model.name(book))
    }
}

struct ReaderRoute: Hashable {
    let book: Book
    let chapter: Int
    var focusVerse: Int? = nil
}

struct ReaderView: View {
    @EnvironmentObject private var model: ReaderViewModel
    let book: Book
    let chapter: Int
    let focusVerse: Int?
    @State private var verses: [Verse] = []
    @State private var bismillah: String?
    @State private var selected: Verse?
    @State private var editingNote = false
    @State private var chapterNumber: Int
    @State private var positionState: ReaderPositionState
    @State private var archived: SavedVerse?
    @State private var confirmDeleteNote = false
    init(book: Book, chapter: Int, focusVerse: Int? = nil) {
        self.book = book
        self.chapter = chapter
        self.focusVerse = focusVerse
        _chapterNumber = State(initialValue: chapter)
        _positionState = State(initialValue: ReaderPositionState(focusVerse: focusVerse))
    }
    var body: some View {
        ScrollViewReader { proxy in
            VStack(spacing: 0) {
                if let revised = revisedSavedEntry {
                    Button { archived = revised } label: {
                        HStack {
                            Text("revised_since_saved".localized(model.language)).font(.footnote.weight(.semibold))
                            Spacer()
                            Text("view_saved_text".localized(model.language)).font(.footnote)
                            Image(systemName: "chevron.forward")
                        }.padding(.horizontal).padding(.vertical, 9).background(.thinMaterial)
                    }
                    .buttonStyle(.plain)
                }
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
                .onChange(of: verses) { _ in positionPendingVerse(proxy) }
            .navigationTitle(model.name(book))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { toolbar }
            .safeAreaInset(edge: .bottom) {
                HStack {
                    Button { navigate(-1) } label: { Label("previous_chapter".localized(model.language), systemImage: "chevron.left") }
                    Spacer()
                    Button { model.speakBook(book, bismillah: bismillah) } label: {
                        Image(systemName: model.isSpeaking ? "pause.fill" : "speaker.wave.2.fill")
                    }
                    .accessibilityLabel("listen_chapter".localized(model.language))
                    Spacer()
                    Button { navigate(1) } label: { Label("next_chapter".localized(model.language), systemImage: "chevron.right") }
                }.padding().background(.bar)
            }
            .onAppear { load() }
            .onChange(of: chapterNumber) { _ in load() }
            .onChange(of: model.edition?.code) { _ in
                positionState = ReaderPositionState()
                load()
            }
            .onChange(of: model.speakingChapter) { newChapter in
                guard let newChapter, newChapter != chapterNumber, model.speakingVerse != nil,
                      (1...book.chapters).contains(newChapter) else { return }
                selected = nil
                positionState = ReaderPositionState(focusVerse: model.speakingVerse)
                chapterNumber = newChapter
            }
            .onDisappear { model.stopSpeech() }
            .confirmationDialog(model.reference(book, chapter: chapterNumber, verse: selected?.verse ?? 1), isPresented: Binding(get: { selected != nil }, set: { if !$0 { selected = nil } }), titleVisibility: .visible) {
                if let selected {
                    Button("listen_verse".localized(model.language)) {
                        model.speakFromVerse(selected, book: book, chapter: chapterNumber)
                    }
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
                        .toolbar {
                            ToolbarItem(placement: .topBarLeading) {
                                if let selected, let existing = model.library?.note(edition: model.edition!, book: book, chapter: chapterNumber, verse: selected.verse),
                                   !existing.isEmpty {
                                    Button("delete_note".localized(model.language), role: .destructive) {
                                        confirmDeleteNote = true
                                    }
                                }
                            }
                            ToolbarItem(placement: .topBarTrailing) {
                                Button("save".localized(model.language)) {
                                    if let selected {
                                        let existing = model.library?.note(edition: model.edition!, book: book, chapter: chapterNumber, verse: selected.verse)
                                        if model.noteDraft.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
                                           existing?.isEmpty == false {
                                            confirmDeleteNote = true
                                        } else {
                                            model.saveNote(book, chapter: chapterNumber, verse: selected)
                                            editingNote = false
                                        }
                                    }
                                }
                            }
                        }
                }
            }
            .confirmationDialog("delete_note".localized(model.language), isPresented: $confirmDeleteNote, titleVisibility: .visible) {
                if let selected {
                    Button("delete_note".localized(model.language), role: .destructive) {
                        model.saveNote(book, chapter: chapterNumber, verse: selected, note: "")
                        editingNote = false
                    }
                }
                Button("cancel".localized(model.language), role: .cancel) {}
            } message: {
                Text((model.isSaved(book, chapter: chapterNumber, verse: selected?.verse ?? 1)
                      ? "delete_note_confirm" : "delete_note_confirm_empty").localized(model.language))
            }
            .sheet(item: $archived) { saved in
                SavedOriginalView(item: saved)
            }
            }
        }
    }

    @ToolbarContentBuilder private var toolbar: some ToolbarContent {
        ToolbarItemGroup(placement: .topBarTrailing) {
            Button { model.searchInChapter(book, chapter: chapterNumber) } label: {
                Image(systemName: "magnifyingglass")
            }
            .accessibilityLabel("search_this_chapter".localized(model.language))
            Button { model.fontSize = max(13, model.fontSize - 1) } label: { Text("A−") }
            Button { model.fontSize = min(32, model.fontSize + 1) } label: { Text("A+") }
            if model.speakingVerse != nil { Button { model.stopSpeech() } label: { Image(systemName: "stop.fill") } }
        }
    }

    private var revisedSavedEntry: SavedVerse? {
        guard let edition = model.edition else { return nil }
        return model.saved.first { item in
            item.editionCode == edition.code && item.bookId == book.id && item.chapter == chapterNumber &&
                (item.bookmarked || !(item.note ?? "").isEmpty) &&
                model.currentText(of: item, edition: edition).map { $0 != item.text } == true
        }
    }

    private func positionPendingVerse(_ proxy: ScrollViewProxy) {
        let available = Set(verses.map(\.verse))
        var updatedState = positionState
        let target = updatedState.consumeTarget(bookId: book.id, chapter: chapterNumber, availableVerses: available)
        positionState = updatedState
        guard let target else { return }
        // The target row now exists in the loaded List. One main-queue turn lets
        // SwiftUI attach row IDs before ScrollViewProxy resolves that exact ID.
        DispatchQueue.main.async {
            proxy.scrollTo(target, anchor: .center)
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
            if (1...book.chapters).contains(next) {
                positionState = ReaderPositionState()
                chapterNumber = next
            }
        }
    }
}

private extension Array { subscript(safe index: Int) -> Element? { indices.contains(index) ? self[index] : nil } }

struct SearchView: View {
    @EnvironmentObject private var model: ReaderViewModel
    @State private var showScope = false
    private var scopeDescription: String {
        guard let id = model.searchBookId, let book = model.books.first(where: { $0.id == id }) else {
            return "search_scope_edition".localized(model.language)
        }
        if model.edition?.isQuran == true { return model.name(book) }
        if let chapter = model.searchChapter { return "\(model.name(book)) \(chapter)" }
        return model.name(book)
    }
    var body: some View {
        List {
            Button { showScope = true } label: {
                Label(String(format: "search_scope".localized(model.language), scopeDescription),
                      systemImage: "line.3.horizontal.decrease.circle")
                    .frame(maxWidth: .infinity, alignment: .leading)
            }
            if model.searchTotalKnown && model.searchTotal > 0 {
                Text(String(format: "search_progress".localized(model.language), model.hits.count, model.searchTotal))
                    .font(.caption).foregroundStyle(.secondary)
            } else if !model.hits.isEmpty {
                Text(String(format: "search_progress_counting".localized(model.language), model.hits.count))
                    .font(.caption).foregroundStyle(.secondary)
            }
            ForEach(model.hits) { hit in
                NavigationLink {
                    ReaderView(book: hit.book, chapter: hit.chapter, focusVerse: hit.verse)
                } label: {
                    VStack(alignment: .leading, spacing: 5) {
                        Text(model.reference(hit.book, chapter: hit.chapter, verse: hit.verse)).font(.caption).foregroundStyle(.tint)
                        Text(hit.text).lineLimit(3)
                            .environment(\.layoutDirection, model.language == "ar" ? .rightToLeft : .leftToRight)
                    }
                }
            }
            if !model.loadingMore && !model.hits.isEmpty &&
                (!model.searchTotalKnown || model.hits.count < model.searchTotal) {
                HStack {
                    Spacer()
                    Button("load_more".localized(model.language)) { model.loadMoreSearch() }
                    Spacer()
                }
                .listRowSeparator(.hidden)
            }
        }
        .overlay { if model.query.isEmpty { ContentUnavailableView("search_empty".localized(model.language), systemImage: "magnifyingglass") }
            else if model.searching { ProgressView() }
            else if model.hits.isEmpty { ContentUnavailableView("no_results".localized(model.language), systemImage: "text.magnifyingglass") } }
        .searchable(text: $model.query, prompt: "search_hint".localized(model.language))
        .navigationTitle("tab_search".localized(model.language))
        .sheet(isPresented: $showScope) { SearchScopeView() }
        .onAppear { model.resumeSearchIfNeeded() }
        .onDisappear { model.pauseSearch() }
    }
}

struct SearchScopeView: View {
    @EnvironmentObject private var model: ReaderViewModel
    @Environment(\.dismiss) private var dismiss
    @State private var chapterBookId: Int?

    var body: some View {
        NavigationStack {
            List {
                if let bookId = chapterBookId, let book = model.books.first(where: { $0.id == bookId }) {
                    Button { chapterBookId = nil } label: {
                        Label("back_to_books".localized(model.language), systemImage: "chevron.backward")
                    }
                    Section(model.name(book)) {
                        ForEach(1...book.chapters, id: \.self) { chapter in
                            Button("\(model.name(book)) \(chapter)") {
                                model.setSearchScope(bookId: book.id, chapter: chapter)
                                dismiss()
                            }
                        }
                    }
                } else {
                    Section {
                        Button("search_scope_edition".localized(model.language)) {
                            model.setSearchScope(bookId: nil, chapter: nil)
                            dismiss()
                        }
                    }
                    Section("search_scope_book_section".localized(model.language)) {
                        ForEach(model.books) { book in
                            HStack {
                                Button(model.name(book)) {
                                    model.setSearchScope(bookId: book.id, chapter: nil)
                                    dismiss()
                                }
                                .buttonStyle(.borderless)
                                Spacer()
                                if book.chapters > 1 {
                                    Button("choose_chapter".localized(model.language)) {
                                        chapterBookId = book.id
                                    }
                                    .font(.caption)
                                    .buttonStyle(.borderless)
                                }
                            }
                        }
                    }
                }
            }
            .navigationTitle("choose_search_scope".localized(model.language))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar { Button("close".localized(model.language)) { dismiss() } }
        }
    }
}

struct SavedView: View {
    @EnvironmentObject private var model: ReaderViewModel
    @State private var archived: SavedVerse?
    @State private var deletingNote: SavedVerse?
    var body: some View {
        List {
            ForEach(model.saved) { item in
                let edition = model.library?.editions.first { $0.code == item.editionCode }
                let revised = edition.map { model.currentText(of: item, edition: $0).map { current in current != item.text } == true } ?? false
                VStack(alignment: .leading, spacing: 5) {
                    if let edition {
                        Button { model.openSaved(item) } label: {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("\(edition.badge) · \(model.savedReference(item, edition: edition))").font(.caption).foregroundStyle(.tint)
                                Text(item.text).lineLimit(3).foregroundStyle(.primary)
                                    .environment(\.layoutDirection, item.containsArabic ? .rightToLeft : model.language == "ar" ? .rightToLeft : .leftToRight)
                                if let note = item.note, !note.isEmpty { Text(note).font(.caption).foregroundStyle(.secondary).lineLimit(2) }
                            }.frame(maxWidth: .infinity, alignment: .leading)
                        }.buttonStyle(.plain)
                    } else {
                        Button { archived = item } label: {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("historical_edition".localized(model.language)).font(.caption).foregroundStyle(.red)
                                Text(item.text).lineLimit(3).foregroundStyle(.primary)
                                    .environment(\.layoutDirection, item.containsArabic ? .rightToLeft : model.language == "ar" ? .rightToLeft : .leftToRight)
                                if let note = item.note, !note.isEmpty { Text(note).font(.caption).foregroundStyle(.secondary).lineLimit(2) }
                            }.frame(maxWidth: .infinity, alignment: .leading)
                        }.buttonStyle(.plain)
                    }
                    if revised {
                        Button("revised_since_saved".localized(model.language) + " · " + "view_saved_text".localized(model.language)) {
                            archived = item
                        }.font(.caption)
                    }
                }
                .swipeActions(edge: .trailing, allowsFullSwipe: false) {
                    if item.bookmarked {
                        Button("remove_bookmark".localized(model.language), role: .destructive) {
                            model.library?.delete(item)
                            model.refreshSaved()
                        }
                    }
                    if let note = item.note, !note.isEmpty {
                        Button("delete_note".localized(model.language), role: .destructive) {
                            deletingNote = item
                        }
                    }
                }
            }
        }
        .overlay { if model.saved.isEmpty { ContentUnavailableView("no_bookmarks".localized(model.language), systemImage: "bookmark") } }
        .navigationTitle("tab_bookmarks".localized(model.language))
        .onAppear { model.refreshSaved() }
        .sheet(item: $archived) { item in SavedOriginalView(item: item) }
        .confirmationDialog("delete_note".localized(model.language), isPresented: Binding(
            get: { deletingNote != nil }, set: { if !$0 { deletingNote = nil } }), titleVisibility: .visible) {
            if let item = deletingNote {
                Button("delete_note".localized(model.language), role: .destructive) {
                    model.deleteNote(item)
                    deletingNote = nil
                }
            }
            Button("cancel".localized(model.language), role: .cancel) { deletingNote = nil }
        } message: {
            Text(((deletingNote?.bookmarked ?? false) ? "delete_note_confirm" : "delete_note_confirm_empty").localized(model.language))
        }
    }
}

struct SavedOriginalView: View {
    @EnvironmentObject private var model: ReaderViewModel
    @Environment(\.dismiss) private var dismiss
    let item: SavedVerse

    private var installed: Edition? { model.library?.editions.first { $0.code == item.editionCode } }

    var body: some View {
        NavigationStack {
            ScrollView {
                VStack(alignment: .leading, spacing: 14) {
                    if installed == nil {
                        Text((item.editionCode == nil ? "historical_edition" : "edition_not_installed").localized(model.language))
                            .foregroundStyle(.red)
                    }
                    Text("saved_original_text".localized(model.language)).font(.headline)
                    Text(item.text).textSelection(.enabled)
                        .environment(\.layoutDirection, item.containsArabic ? .rightToLeft : model.language == "ar" ? .rightToLeft : .leftToRight)
                    if let revision = item.contentRevision {
                        Text(revision).font(.caption).foregroundStyle(.secondary)
                    }
                    if let note = item.note, !note.isEmpty {
                        Text("note".localized(model.language)).font(.headline)
                        Text(note)
                    }
                    if installed == nil {
                        Button("view_current_verse".localized(model.language)) {
                            dismiss()
                            model.openCurrentVerse(bookId: item.bookId, chapter: item.chapter, verse: item.verse)
                        }.buttonStyle(.borderedProminent)
                    }
                }.padding().frame(maxWidth: .infinity, alignment: .leading)
            }
            .navigationTitle("saved_original".localized(model.language))
            .toolbar { Button("close".localized(model.language)) { dismiss() } }
        }
    }
}

private extension String {
    func localized(_ language: String) -> String {
        let table = LocaleStrings.values[language] ?? LocaleStrings.values["en"]!
        return table[self] ?? self
    }
}

private extension SavedVerse {
    var containsArabic: Bool {
        text.unicodeScalars.contains { (0x0600...0x06FF).contains($0.value) }
    }
}
