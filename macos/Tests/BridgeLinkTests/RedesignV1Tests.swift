import AppKit
import BridgeLinkCore
import SwiftUI
import XCTest
@testable import BridgeLink

@MainActor
final class RedesignV1Tests: XCTestCase {
    func testCmd6NeverOpensHiddenSharedFolder() {
        XCTAssertFalse(ShortcutMap.order.contains("shared"))
        XCTAssertEqual(ShortcutMap.page("6"), "devices")
        XCTAssertEqual(ShortcutMap.command("6"), "devices")
        for key in (1...ShortcutMap.order.count).map(String.init) {
            let page = ShortcutMap.page(key)
            XCTAssertNotNil(page)
            let tab = page.flatMap(DeskTab.init(rawValue:))
            XCTAssertNotNil(tab, "Shortcut \(key) must map to a real DeskTab")
            XCTAssertTrue(tab?.visible == true, "Shortcut \(key) must map to a visible tab")
        }
    }

    func testSavedFileHistoryRowsFormatConsistentlyForAnyFolder() {
        let now = Date(timeIntervalSince1970: 1_700_000_010)
        let at: TimeInterval = 1_700_000_000
        let inDownloads = HistoryWords.row(line: "Saved report.pdf in Downloads/BridgeLink · 12 KB", at: at, now: now)
        let inDesktop = HistoryWords.row(line: "Saved report.pdf in Desktop", at: at, now: now)

        XCTAssertEqual(inDownloads, "report.pdf\nFrom the phone · Saved in Downloads/BridgeLink · 12 KB · Just now")
        XCTAssertEqual(inDesktop, "report.pdf\nFrom the phone · Saved in Desktop · Just now")
        XCTAssertEqual(DeskWords.fileName("Saved report.pdf in Desktop"), "report.pdf")
        XCTAssertEqual(DeskWords.fileName("Saved report.pdf in Downloads/BridgeLink"), "report.pdf")
    }

    func testNativeHeroAndPopoverStayCleanAndWithinBudget() throws {
        let root = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent()
            .deletingLastPathComponent()
            .deletingLastPathComponent()
            .appendingPathComponent("Sources/BridgeLink")
        let homeParts = try String(contentsOf: root.appendingPathComponent("HomeParts.swift"), encoding: .utf8)
        let popover = try String(contentsOf: root.appendingPathComponent("PopoverView.swift"), encoding: .utf8)
        let deskMore = try String(contentsOf: root.appendingPathComponent("DeskMore.swift"), encoding: .utf8)
        let polish = try String(contentsOf: root.appendingPathComponent("Polish.swift"), encoding: .utf8)
        let deskWindow = try String(contentsOf: root.appendingPathComponent("DeskWindow.swift"), encoding: .utf8)

        XCTAssertFalse(homeParts.contains(".background(Theme.hero)") || homeParts.contains("Theme.hero\n"), "HomeParts (HomeHero and SongArt) should use solid native surfaces, not Theme.hero gradient")
        XCTAssertFalse(popover.contains(".background(Theme.hero)"), "Popover header should use a solid native card, not a gradient")
        XCTAssertFalse(deskMore.contains("MediaButtons(model: model)"), "Settings should not duplicate Music controls")
        XCTAssertFalse(deskMore.contains("ThemeStat("), "Devices card should use flat rows, not nested stat boxes")
        XCTAssertFalse(polish.contains(".font(.title2"), "FirstRunView should use Theme typography tokens")
        XCTAssertTrue(deskWindow.contains("group(\"Connect\""))
        XCTAssertTrue(deskWindow.contains("group(\"Share\""))
        XCTAssertTrue(deskWindow.contains("group(\"Tools\""))

        let model = LinkModel()
        let host = NSHostingView(rootView: PopoverView(model: model))
        host.layoutSubtreeIfNeeded()
        XCTAssertLessThanOrEqual(host.fittingSize.height, CGFloat(PopoverFit.tallest) + 1)
    }
}
