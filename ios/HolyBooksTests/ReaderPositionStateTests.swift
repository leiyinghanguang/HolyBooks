import XCTest
@testable import HolyBooks

final class ReaderPositionStateTests: XCTestCase {
    func testSearchOrSavedTargetConsumesOnlyOnceAfterRowsExist() {
        var state = ReaderPositionState(focusVerse: 255)
        XCTAssertEqual(state.consumeTarget(bookId: 1002, chapter: 1, availableVerses: Set(1...286)), 255)
        XCTAssertNil(state.consumeTarget(bookId: 1002, chapter: 1, availableVerses: Set(1...286)))
    }

    func testMissingTargetFallsBackWithoutScrollingAndIsConsumed() {
        var state = ReaderPositionState(focusVerse: 999)
        XCTAssertNil(state.consumeTarget(bookId: 1, chapter: 1, availableVerses: [1, 2, 3]))
        XCTAssertNil(state.consumeTarget(bookId: 1, chapter: 1, availableVerses: [1, 2, 3]))
    }

    func testChapterChangeDropsOldTargetAndAllowsANewOne() {
        var state = ReaderPositionState(focusVerse: 24)
        state.chapterDidChange()
        XCTAssertNil(state.consumeTarget(bookId: 1, chapter: 2, availableVerses: [1, 2]))

        var newTarget = ReaderPositionState(focusVerse: 9)
        XCTAssertEqual(newTarget.consumeTarget(bookId: 1, chapter: 9, availableVerses: [1, 9, 129]), 9)
    }

    func testNewTargetAfterAnEarlierPositionIsNotRepeatedAfterManualScroll() {
        var state = ReaderPositionState(focusVerse: 3)
        XCTAssertEqual(state.consumeTarget(bookId: 1, chapter: 1, availableVerses: [1, 2, 3, 4]), 3)
        XCTAssertNil(state.consumeTarget(bookId: 1, chapter: 1, availableVerses: [1, 2, 3, 4]))

        var different = ReaderPositionState(focusVerse: 4)
        XCTAssertEqual(different.consumeTarget(bookId: 1, chapter: 1, availableVerses: [1, 2, 3, 4]), 4)
    }
}
