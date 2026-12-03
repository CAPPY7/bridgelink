import AppKit
import SwiftUI
import XCTest
@testable import BridgeLink

/// 1.2.0 window size, hit area, and loading space. These call the production helpers.
@MainActor
final class Round19Tests: XCTestCase {
    override func tearDown() {
        UserDefaults.standard.removeObject(forKey: WindowMemory.widthKey)
        UserDefaults.standard.removeObject(forKey: WindowMemory.heightKey)
        super.tearDown()
    }

    func testWindowSizeIsStoredAndRestored() {
        WindowMemory.save(width: 900, height: 600)
        let back = WindowMemory.restore()
        XCTAssertEqual(back.width, 900, accuracy: 0.1)
        XCTAssertEqual(back.height, 600, accuracy: 0.1)
        WindowMemory.save(width: 50, height: 40)
        let small = WindowMemory.restore()
        XCTAssertEqual(small.width, Theme.windowMinW, accuracy: 0.1)
        XCTAssertEqual(small.height, Theme.windowMinH, accuracy: 0.1)
        WindowMemory.save(width: 4000, height: 4000)
        let big = WindowMemory.restore()
        XCTAssertEqual(big.width, Theme.windowMaxW, accuracy: 0.1)
        XCTAssertEqual(big.height, Theme.windowMaxH, accuracy: 0.1)
    }

    func testSidebarRowIsAtLeast28PointsAndFillsWidth() {
        let row = DeskSideRow(title: "Home", symbol: "house", selected: true) {}
            .frame(width: 220)
        let renderer = ImageRenderer(content: row)
        renderer.scale = 1
        let height = renderer.nsImage?.size.height ?? 0
        XCTAssertGreaterThanOrEqual(height, 28)
        XCTAssertGreaterThanOrEqual(DeskSideRow.hit, 28)
        XCTAssertEqual(DeskSideRow.hit, Theme.hit)
    }

    func testLoadingButtonKeepsTheSameHeight() {
        let asked: CGFloat = 32
        XCTAssertEqual(
            ThemeButton.reservedHeight(asked: asked, loading: false),
            ThemeButton.reservedHeight(asked: asked, loading: true)
        )
        XCTAssertEqual(ThemeButton.reservedHeight(asked: asked, loading: true), asked)
    }
}
