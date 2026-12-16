import AppKit
import Foundation
import SwiftUI
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// 1.3 Mac redesign: the words, the two-column layout, the fonts, and the pages still wired to the model.
@MainActor
final class RoundCTests: XCTestCase {
    override func setUp() {
        super.setUp()
        // Shared Folder is hidden in the app for now (round feedback2). These tests still check its rules.
        SharedFolderGate.on = true
    }

    override func tearDown() {
        SharedFolderGate.on = false
        super.tearDown()
    }

    private func quietModel() -> LinkModel {
        setenv("BRIDGELINK_SHOTS", "1", 1)
        let model = LinkModel()
        model.pointerExplained = true
        return model
    }

    func testRowPartsSplitsTitleAndGreyLine() {
        let parts = DeskWords.rowParts("report.pdf\nFrom the phone · 12 KB")
        XCTAssertEqual(parts.title, "report.pdf")
        XCTAssertEqual(parts.sub, "From the phone · 12 KB")
        let single = DeskWords.rowParts("Paired with Pixel")
        XCTAssertEqual(single.title, "Paired with Pixel")
        XCTAssertEqual(single.sub, "")
    }

    func testFileKindAndNamePickTheBadge() {
        XCTAssertEqual(DeskWords.fileKind("report.PDF"), .pdf)
        XCTAssertEqual(DeskWords.fileKind("budget.xlsx"), .sheet)
        XCTAssertEqual(DeskWords.fileKind("song.mp3"), .audio)
        XCTAssertEqual(DeskWords.fileKind("clip.mov"), .video)
        XCTAssertEqual(DeskWords.fileKind("photos.zip"), .zip)
        XCTAssertEqual(DeskWords.fileKind("IMG_1.heic"), .photo)
        XCTAssertEqual(DeskWords.fileKind("https://example.com"), .link)
        XCTAssertEqual(DeskWords.fileKind("Sent a note"), .note)
        XCTAssertEqual(DeskWords.fileName("Received file budget.xlsx · 88 KB"), "budget.xlsx")
        XCTAssertEqual(DeskWords.fileName("Sent holiday-photo.jpg · 3.4 MB"), "holiday-photo.jpg")
        XCTAssertEqual(DeskWords.fileName("Saved report.pdf in Downloads/BridgeLink"), "report.pdf")
    }

    func testFileFilterKeepsDirection() {
        let received = "report.pdf\nFrom the phone · 12 KB"
        let sent = "Sent holiday-photo.jpg\nToday, 9:00"
        XCTAssertTrue(DeskWords.fileMatches(received, filter: "all"))
        XCTAssertTrue(DeskWords.fileMatches(received, filter: "received"))
        XCTAssertFalse(DeskWords.fileMatches(received, filter: "sent"))
        XCTAssertTrue(DeskWords.fileMatches(sent, filter: "sent"))
        XCTAssertFalse(DeskWords.fileMatches(sent, filter: "received"))
    }

    func testConversationsGroupByNumberNewestFirst() {
        let texts = [
            StageFive.Sms(id: "1", address: "+1555", body: "old", incoming: true, sim: 0, at: 10),
            StageFive.Sms(id: "2", address: "+1666", body: "other", incoming: true, sim: 0, at: 20),
            StageFive.Sms(id: "3", address: "+1555", body: "new", incoming: false, sim: 0, at: 30),
        ]
        let list = DeskWords.conversations(texts)
        XCTAssertEqual(list.map(\.address), ["+1555", "+1666"])
        XCTAssertEqual(list.first?.last.body, "new")
        XCTAssertEqual(list.first?.count, 2)
        XCTAssertEqual(DeskWords.thread(texts, address: "+1555").map(\.id), ["1", "3"])
        XCTAssertEqual(DeskWords.searchConversations(list, "other").map(\.address), ["+1666"])
        XCTAssertEqual(DeskWords.searchConversations(list, " ").count, 2)
    }

    func testSmallWordsForClipboardFolderAndAvatars() {
        XCTAssertEqual(DeskWords.clipKind("https://bridgelink.app"), "link")
        XCTAssertEqual(DeskWords.clipKind("+1 555 0100"), "number")
        XCTAssertEqual(DeskWords.clipKind("Grocery list"), "text")
        XCTAssertEqual(DeskWords.folderState(on: false, paused: false), "Off")
        XCTAssertEqual(DeskWords.folderState(on: true, paused: true), "Paused")
        XCTAssertEqual(DeskWords.folderState(on: true, paused: false), "In sync")
        XCTAssertEqual(DeskWords.initials("Ada Lovelace"), "AL")
        XCTAssertEqual(DeskWords.initials("+15551212"), "")
        let count = ThemeTokens.badge.avatars.count
        let index = DeskWords.colorIndex("+15551212", count: count)
        XCTAssertEqual(index, DeskWords.colorIndex("+15551212", count: count))
        XCTAssertTrue((0..<count).contains(index))
    }

    func testNowPlayingSplitsSongAndArtist() {
        let playing = DeskWords.nowParts(StageFour.nowLine("Sunny", "Ada", true))
        XCTAssertEqual(playing.title, "Sunny")
        XCTAssertEqual(playing.artist, "Ada")
        XCTAssertTrue(playing.playing)
        let paused = DeskWords.nowParts(StageFour.nowLine("Sunny", "", false))
        XCTAssertEqual(paused.title, "Sunny")
        XCTAssertEqual(paused.artist, "")
        XCTAssertFalse(paused.playing)
        XCTAssertEqual(DeskWords.nowParts("Nothing is playing").title, "Nothing is playing")
    }

    func testHeroPillsShowOnlyKnownBatteries() {
        XCTAssertEqual(DeskWords.heroPills(phoneBattery: "86%", macBattery: "91% charging"), ["Phone battery 86%", "Mac battery 91% charging"])
        XCTAssertEqual(DeskWords.heroPills(phoneBattery: "Phone battery 50%", macBattery: ""), ["Phone battery 50%"])
        XCTAssertEqual(DeskWords.heroPills(phoneBattery: "", macBattery: ""), [])
    }

    func testShortcutCardMatchesTheRealShortcuts() {
        let titles = DeskWords.shortcuts.map(\.title)
        XCTAssertEqual(DeskWords.shortcuts.first?.keys, ["⌘", ","])
        XCTAssertEqual(ShortcutMap.command(","), "settings")
        XCTAssertTrue(titles.contains("Go to page 1–\(ShortcutMap.order.count)"))
        XCTAssertEqual(ShortcutMap.order.count, 9)
        XCTAssertTrue(titles.contains("Close window"))
        XCTAssertEqual(ShortcutMap.command("w"), "close")
        XCTAssertTrue(titles.contains("Search"))
        XCTAssertTrue(titles.contains("Send note"))
        XCTAssertTrue(titles.contains("Open the menu panel"))
    }

    func testDateLineIsDayAndMonth() {
        var parts = DateComponents()
        parts.year = 2026
        parts.month = 12
        parts.day = 4
        parts.hour = 12
        let date = Calendar(identifier: .gregorian).date(from: parts) ?? Date()
        XCTAssertEqual(DeskWords.dateLine(date), "Friday 4 December")
    }

    func testSplitColumnsSitsSideBySideOnlyWhenWide() {
        func height(_ width: CGFloat) -> CGFloat {
            let view = SplitColumns(fixed: 300, spacing: 16, minimum: 820) {
                Color.red.frame(height: 100)
                Color.blue.frame(height: 50)
            }
            .frame(width: width)
            let host = NSHostingView(rootView: view)
            host.frame = NSRect(x: 0, y: 0, width: width, height: 400)
            host.layoutSubtreeIfNeeded()
            return host.fittingSize.height
        }
        XCTAssertEqual(height(1000), 100, accuracy: 1)
        XCTAssertEqual(height(600), 166, accuracy: 1)
    }

    func testFontNamesMatchTheBundledFiles() {
        XCTAssertEqual(BridgeFonts.postScriptName(.regular), "PlusJakartaSans-Regular")
        XCTAssertEqual(BridgeFonts.postScriptName(.medium), "PlusJakartaSans-Medium")
        XCTAssertEqual(BridgeFonts.postScriptName(.semibold), "PlusJakartaSans-SemiBold")
        XCTAssertEqual(BridgeFonts.postScriptName(.bold), "PlusJakartaSans-Bold")
        // No app bundle under swift test: the system font is used and nothing crashes.
        _ = BridgeFonts.font(13, .medium)
    }

    func testLightPaletteKeepsReadableText() {
        XCTAssertGreaterThanOrEqual(Contrast.ratio(fg: ThemeTokens.light.faint, bg: ThemeTokens.light.sidebar), 4.5)
        XCTAssertGreaterThanOrEqual(Contrast.ratio(fg: ThemeTokens.hex.faint, bg: ThemeTokens.hex.sidebar), 4.5)
        XCTAssertGreaterThanOrEqual(Contrast.ratio(fg: ThemeTokens.light.selectedText, bg: ThemeTokens.light.selected), 4.5)
        XCTAssertGreaterThanOrEqual(Contrast.ratio(fg: ThemeTokens.badge.onHero, bg: ThemeTokens.light.heroStart), 4.5)
        XCTAssertGreaterThanOrEqual(Contrast.ratio(fg: ThemeTokens.badge.onHero, bg: ThemeTokens.light.heroEnd), 4.5)
        XCTAssertGreaterThanOrEqual(Contrast.ratio(fg: ThemeTokens.light.secondary, bg: ThemeTokens.light.card), 4.5)
    }

    func testEveryRedesignedPageStillDraws() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.texts.replace([
            StageFive.Sms(id: "1", address: "+15551212", body: "On my way", incoming: true, sim: 0, at: 5),
            StageFive.Sms(id: "2", address: "+15551212", body: "Great", incoming: false, sim: 0, at: 6),
        ])
        model.folderOn = true
        model.activity = [HistoryFile.Entry(at: Date().timeIntervalSince1970, line: "Sent report.pdf · 12 KB")]
        for tab in DeskTab.allCases {
            var current = tab
            let host = NSHostingView(rootView: DeskDetail(model: model, tab: Binding(get: { current }, set: { current = $0 })).frame(width: 1048, height: 760))
            host.frame = NSRect(x: 0, y: 0, width: 1048, height: 760)
            host.layoutSubtreeIfNeeded()
            XCTAssertGreaterThan(host.fittingSize.width, 0, "\(tab.title) did not lay out")
        }
    }

    /// The folder event stream is handed an unretained pointer to its callback box. If the box dies
    /// while the stream is alive, the next file event reads freed memory and the test process dies with
    /// signal 10 or 11 at a random later test (Release run 47325415194, CI run 47309204030).
    func testFolderEventStreamKeepsItsCallbackBoxAlive() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.folderPaused = false
        model.folderOn = true
        weak var box = model.folderWatchBox
        XCTAssertNotNil(box, "a paired Mac with the shared folder on should be watching it")
        // What happens when a model goes away without stopFolderWatch: its reference to the box is dropped.
        model.folderWatchBox = nil
        XCTAssertNotNil(box, "the event stream must keep the callback box alive on its own")
        model.stopFolderWatch()
    }

    func testHomeHeroButtonOpensDevices() {
        let model = quietModel()
        model.phase = .listening
        var tab = DeskTab.home
        let hero = HomeHero(phase: model.phase, host: "192.168.1.20", port: 8787, phoneBattery: "", macBattery: "") { tab = .devices }
        hero.openDevices()
        XCTAssertEqual(tab, .devices)
    }

    func testNarrowHomeHidesTheHeroArtAndStacksTheTiles() {
        // 800×500 window: sidebar + page padding leave about 512 pt for Home.
        XCTAssertFalse(HomeLayout.showsHeroArt(width: 512))
        XCTAssertFalse(HomeLayout.showsHeroArt(width: HomeLayout.artMinWidth - 1))
        XCTAssertTrue(HomeLayout.showsHeroArt(width: HomeLayout.artMinWidth))
        XCTAssertTrue(HomeLayout.showsHeroArt(width: 992))
        XCTAssertEqual(HomeLayout.tileColumns(width: 512), 2)
        XCTAssertEqual(HomeLayout.tileColumns(width: HomeLayout.fourTilesMinWidth - 1), 2)
        XCTAssertEqual(HomeLayout.tileColumns(width: HomeLayout.fourTilesMinWidth), 4)
        XCTAssertEqual(HomeLayout.tileColumns(width: 992), 4)
        // The 800×500 window leaves about 512 pt for Home. Art would crowd the line,
        // and four tiles in a row would clip the captions, so the hero text keeps
        // textMinWidth and the tiles go to two columns.
        XCTAssertGreaterThanOrEqual(HomeLayout.textMinWidth, 280)
        XCTAssertGreaterThan(HomeLayout.fourTilesMinWidth, 512)
        XCTAssertLessThanOrEqual(HomeLayout.fourTilesMinWidth, 992)
    }

    func testSidebarRowsStayAtLeastTheHitSize() {
        XCTAssertGreaterThanOrEqual(Theme.sideRow, Theme.hit)
        let row = DeskSideRow(title: "Messages", symbol: DeskTab.messages.symbol, selected: false) {}
        let host = NSHostingView(rootView: row.frame(width: 232))
        host.layoutSubtreeIfNeeded()
        XCTAssertGreaterThanOrEqual(host.fittingSize.height, Theme.sideRow - 0.5)
    }
}
