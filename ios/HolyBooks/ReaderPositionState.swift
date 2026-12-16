import Foundation

/// One-shot state for a verse navigation target. Consuming a target prevents
/// later layout updates or the user's manual scroll from pulling the reader back.
struct ReaderPositionState: Equatable {
    private var pendingVerse: Int?
    private var positionedToken: String?

    init(focusVerse: Int? = nil) {
        pendingVerse = focusVerse
    }

    mutating func chapterDidChange() {
        pendingVerse = nil
        positionedToken = nil
    }

    /// Call after the loaded list has supplied its actual verse row IDs.
    mutating func consumeTarget(bookId: Int, chapter: Int, availableVerses: Set<Int>) -> Int? {
        guard let target = pendingVerse else { return nil }
        let token = "\(bookId):\(chapter):\(target)"
        guard positionedToken != token else { return nil }
        pendingVerse = nil
        positionedToken = token
        return availableVerses.contains(target) ? target : nil
    }
}
