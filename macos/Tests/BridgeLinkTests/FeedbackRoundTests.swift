import Foundation
import Network
import SwiftUI
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// Round feedback2: the owner's 1.3.4 photos. Progress rows piled up in Notifications, Photos tiles
/// stayed empty, the menu-bar panel ran off the screen, the phone could not stop a Mac send, and
/// files from the phone never asked where to save. Everything goes through the real LinkModel.
@MainActor
final class FeedbackRoundTests: XCTestCase {
    private let conn = NWConnection(host: "127.0.0.1", port: 9, using: .tcp)
    private var made: [URL] = []

    override func tearDown() {
        for url in made { try? FileManager.default.removeItem(at: url) }
        made = []
        SharedFolderGate.on = false
        super.tearDown()
    }

    private func quietModel() -> LinkModel {
        setenv("BRIDGELINK_SHOTS", "1", 1)
        let model = LinkModel()
        model.pointerExplained = true
        return model
    }

    private func phone(_ model: LinkModel, _ type: String, _ payload: [String: String]) {
        let id = UUID()
        model.liveID = id
        model.handle(EnvelopeCodec.json(type: type, from: "android", payload: payload), connection: conn, id: id, pending: false)
    }

    private func waitUntil(_ seconds: TimeInterval, _ check: () -> Bool) -> Bool {
        let end = Date().addingTimeInterval(seconds)
        while Date() < end {
            if check() { return true }
            RunLoop.current.run(until: Date().addingTimeInterval(0.02))
        }
        return check()
    }

    private func temp(_ tag: String) -> URL {
        let url = URL(fileURLWithPath: NSTemporaryDirectory()).appendingPathComponent("bl-fb2-\(tag)-\(UUID().uuidString)")
        try? FileManager.default.createDirectory(at: url, withIntermediateDirectories: true)
        made.append(url)
        return url
    }

    private func newId(_ prefix: String) -> String {
        prefix + String(UUID().uuidString.lowercased().replacingOccurrences(of: "-", with: "").prefix(12))
    }

    // MARK: 4. Progress rows do not pile up

    func testProgressAndCancelLinesNeverBecomeHistoryRows() {
        let model = quietModel()
        let before = model.lines
        model.note("Sending Antigravity.dmg — 49%")
        model.note("Receiving clip.mov — 12%")
        model.note("Cancelling the file send")
        XCTAssertEqual(model.lines, before, "a progress or button line was saved to History")
        XCTAssertFalse(model.activity.contains { ActivityTidy.isProgress($0.line) })
    }

    func testOldProgressRowsAndRepeatsAreFoldedWhenShown() {
        let rows = [
            HistoryFile.Entry(at: 9, line: "Cancelling the file send"),
            HistoryFile.Entry(at: 8, line: "Cancelling the file send"),
            HistoryFile.Entry(at: 7, line: "Sent Antigravity.dmg"),
            HistoryFile.Entry(at: 6, line: "Sending Antigravity.dmg — 100%"),
            HistoryFile.Entry(at: 5, line: "Sending Antigravity.dmg — 99%"),
            HistoryFile.Entry(at: 4, line: "Sending Antigravity.dmg — 89%"),
            HistoryFile.Entry(at: 3, line: "Ringing the phone"),
            HistoryFile.Entry(at: 2, line: "Ringing the phone"),
        ]
        XCTAssertEqual(ActivityTidy.tidy(rows).map(\.line), ["Sent Antigravity.dmg", "Ringing the phone"])
        XCTAssertTrue(ActivityTidy.keep("Sending notes — a plan"), "an ordinary line that only starts with Sending stays")
    }

    func testARealSendShowsProgressOnTheCardButOnlyOneHistoryLine() throws {
        let model = quietModel()
        model.phase = .paired("Pixel")
        let folder = temp("send")
        let file = folder.appendingPathComponent("big.bin")
        try Data((0..<200_000).map { UInt8($0 % 251) }).write(to: file)
        var percents: Set<Int> = []
        model.sendFile(file)
        XCTAssertEqual(model.toast.text, ButtonWords.sending("big.bin"))
        let finished = waitUntil(10) {
            percents.insert(model.transfer.percent)
            return !model.fileSending
        }
        XCTAssertTrue(finished, "the send never finished")
        XCTAssertTrue(percents.contains { $0 > 0 }, "the card never moved: \(percents)")
        XCTAssertFalse(model.lines.contains { ActivityTidy.isProgress($0) }, "\(model.lines.prefix(5))")
        XCTAssertEqual(model.lines.filter { $0 == "Sent big.bin" }.count, 1)
        XCTAssertEqual(model.toast.text, "Sent big.bin")
        XCTAssertFalse(model.transfer.remaining.isEmpty, "no 'MB left' on the card")
    }

    // MARK: 1. Cancel on both sides

    func testCancelWithNothingSendingSaysSoAndDoesNotArmTheFlag() {
        let model = quietModel()
        model.cancelSend()
        XCTAssertEqual(model.toast.text, ButtonWords.nothingSending)
        XCTAssertFalse(model.fileCancel.on)
    }

    func testPhoneCancelStopsTheFileThisMacIsSending() {
        let model = quietModel()
        model.outgoingId = "abc123"
        model.fileSending = true
        model.fileCancel.on = false
        phone(model, "file_cancel", ["id": "abc123"])
        XCTAssertTrue(model.fileCancel.on, "the Mac kept sending after the phone pressed Cancel")
        XCTAssertEqual(model.toast.text, ButtonWords.phoneStopped)
    }

    func testCancelOnTheMacStopsTheSendLoop() {
        let model = quietModel()
        model.fileSending = true
        model.fileCancel.on = false
        model.cancelSend()
        XCTAssertTrue(model.fileCancel.on)
        XCTAssertEqual(model.toast.text, ButtonWords.cancelling)
        XCTAssertFalse(model.lines.contains("Cancelling the file send"))
    }

    // MARK: 1. Ask where to save

    private func receive(_ model: LinkModel, id: String, name: String, bytes: Data) {
        phone(model, "file_begin", ["id": id, "name": name, "size": String(bytes.count)])
        XCTAssertTrue(waitUntil(3) { model.fileArea.receiveId == id }, "no receive card")
        phone(model, "file_chunk", ["id": id, "offset": "0", "data": bytes.base64EncodedString()])
        _ = waitUntil(0.3) { false }
        phone(model, "file_end", ["id": id, "sha256": Transfers.sha256Hex(bytes)])
    }

    func testFileFromThePhoneAsksWhereAndMovesThere() {
        let model = quietModel()
        let root = temp("root")
        let picked = temp("picked")
        model.files.saveRoot = root
        var asked: [String] = []
        var answer: ((URL?) -> Void)?
        model.pickSavePlace = { _, name, done in
            asked.append(name)
            answer = done
        }
        let id = newId("e1")
        let bytes = Data("hello from the phone".utf8)
        phone(model, "file_begin", ["id": id, "name": "letter.txt", "size": String(bytes.count)])
        XCTAssertTrue(waitUntil(3) { !asked.isEmpty }, "no save question when the file started")
        XCTAssertEqual(asked, ["letter.txt"])
        let dest = picked.appendingPathComponent("letter.txt")
        answer?(dest)
        _ = waitUntil(0.3) { false }
        phone(model, "file_chunk", ["id": id, "offset": "0", "data": bytes.base64EncodedString()])
        _ = waitUntil(0.3) { false }
        phone(model, "file_end", ["id": id, "sha256": Transfers.sha256Hex(bytes)])
        XCTAssertTrue(waitUntil(5) { FileManager.default.fileExists(atPath: dest.path) }, "file was not moved to the picked place")
        XCTAssertEqual(try? Data(contentsOf: dest), bytes)
        XCTAssertFalse(FileManager.default.fileExists(atPath: root.appendingPathComponent("BridgeLink/letter.txt").path))
        XCTAssertTrue(model.lines.contains(ButtonWords.saved("letter.txt", folder: picked.lastPathComponent)), "\(model.lines.prefix(3))")
    }

    func testAnswerAfterTheFileArrivedStillMovesIt() {
        let model = quietModel()
        let root = temp("root")
        let picked = temp("late")
        model.files.saveRoot = root
        var answer: ((URL?) -> Void)?
        model.pickSavePlace = { _, _, done in answer = done }
        let id = newId("e2")
        let bytes = Data("late answer".utf8)
        receive(model, id: id, name: "late.txt", bytes: bytes)
        let saved = root.appendingPathComponent("BridgeLink/late.txt")
        XCTAssertTrue(waitUntil(5) { FileManager.default.fileExists(atPath: saved.path) })
        XCTAssertTrue(model.saveChoice.asking(id) || answer != nil)
        let dest = picked.appendingPathComponent("late.txt")
        answer?(dest)
        XCTAssertTrue(waitUntil(5) { FileManager.default.fileExists(atPath: dest.path) }, "late answer did not move the file")
        XCTAssertFalse(FileManager.default.fileExists(atPath: saved.path))
    }

    func testCancelInTheSavePanelKeepsTheFileInDownloads() {
        let model = quietModel()
        let root = temp("root")
        model.files.saveRoot = root
        model.pickSavePlace = { _, _, done in done(nil) }
        let id = newId("e3")
        let bytes = Data("keep me".utf8)
        receive(model, id: id, name: "keep.txt", bytes: bytes)
        let saved = root.appendingPathComponent("BridgeLink/keep.txt")
        XCTAssertTrue(waitUntil(5) { FileManager.default.fileExists(atPath: saved.path) })
        XCTAssertTrue(waitUntil(2) { model.toast.text == "Saved keep.txt in Downloads/BridgeLink" }, model.toast.text)
    }

    func testCancelledFileClosesItsSaveQuestion() {
        let model = quietModel()
        model.files.saveRoot = temp("root")
        model.pickSavePlace = { _, _, _ in }
        let id = newId("e4")
        phone(model, "file_begin", ["id": id, "name": "gone.bin", "size": "100"])
        XCTAssertTrue(waitUntil(3) { model.saveChoice.asking(id) })
        phone(model, "file_cancel", ["id": id])
        XCTAssertFalse(model.saveChoice.asking(id))
        XCTAssertEqual(model.toast.text, "The phone stopped sending gone.bin.")
    }

    // MARK: 3. Photos

    func testAThumbnailThatArrivesLaterRedrawsTheTile() {
        let model = quietModel()
        model.photosOn = true
        model.applyPhotoPage("0", "11,12", false)
        let before = photoStamp(model.photos, model.photoGrid, model.loads)
        model.applyPhotoThumb("11", "IMG_11.jpg", Data([0xFF, 0xD8, 0xFF, 0xD9]).base64EncodedString())
        let after = photoStamp(model.photos, model.photoGrid, model.loads)
        XCTAssertNotEqual(before, after, "a new thumbnail did not change the Photos page stamp, so the tile stayed empty")
    }

    // MARK: 6, 7, 8. Sidebar, Shared Folder, menu-bar panel

    func testSharedFolderIsHiddenAndSyncStaysOff() {
        SharedFolderGate.on = false
        XCTAssertFalse(DeskTab.shown(DeskTab.sidebarOrder).contains(.shared))
        XCTAssertFalse(DeskTab.shared.visible)
        let flags = FolderFlags()
        flags.update(on: true, paused: false)
        flags.setLinked(true)
        XCTAssertFalse(flags.allows(), "a hidden Shared Folder still synced")
        XCTAssertFalse(flags.live())
        SharedFolderGate.on = true
        XCTAssertTrue(DeskTab.shown(DeskTab.sidebarOrder).contains(.shared), "the one flag does not bring it back")
        XCTAssertTrue(flags.allows())
    }

    func testMenuPanelFitsA13InchScreen() {
        // A 13-inch MacBook Air at the default size has about 870 points below the menu bar.
        XCTAssertLessThanOrEqual(PopoverFit.height(visible: 870), 822)
        XCTAssertLessThanOrEqual(PopoverFit.height(visible: 600), 552)
        XCTAssertEqual(PopoverFit.recentRows, 3)
        let model = quietModel()
        let host = NSHostingView(rootView: PopoverView(model: model))
        host.layoutSubtreeIfNeeded()
        XCTAssertLessThanOrEqual(host.fittingSize.height, CGFloat(PopoverFit.tallest) + 1, "the panel is taller than its cap")
        withExtendedLifetime(host) {}
    }

    func testMenuPanelMiddleKeepsItsOwnHeightUnderTheCap() throws {
        // A plain ScrollView grew to the cap and left a big empty gap in the menu-bar panel.
        let file = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("Sources/BridgeLink/PopoverView.swift")
        let source = try String(contentsOf: file, encoding: .utf8)
        // Only the code counts, not the comments that explain why.
        let text = source.split(separator: "\n").filter { !$0.trimmingCharacters(in: .whitespaces).hasPrefix("//") }.joined(separator: "\n")
        XCTAssertFalse(text.contains("ScrollView"), "a ScrollView in the panel draws as an empty box and grows to the cap")
        XCTAssertFalse(text.contains("ViewThatFits"), "ViewThatFits can pick the empty ScrollView in the screenshot tool")
        XCTAssertFalse(text.contains(".frame(maxHeight: middleCap"), "a max-height frame grows to the cap and leaves an empty gap")
        XCTAssertFalse(text.contains("CapLayout"), "the custom layout drew Recent under the Open BridgeLink button")
        let model = quietModel()
        model.shown = ["Sent a.pdf", "Received b.pdf", "Sent c.pdf", "Sent d.pdf", "Sent e.pdf"]
        let short = NSHostingView(rootView: PopoverView(model: model))
        short.layoutSubtreeIfNeeded()
        model.shown = []
        let empty = NSHostingView(rootView: PopoverView(model: model))
        empty.layoutSubtreeIfNeeded()
        XCTAssertGreaterThan(short.fittingSize.height, empty.fittingSize.height + 40, "Recent rows must add their own height, not be cut or drawn under the buttons")
        withExtendedLifetime((short, empty)) {}
        let host = NSHostingView(rootView: PopoverView(model: model))
        host.layoutSubtreeIfNeeded()
        XCTAssertGreaterThan(host.fittingSize.height, 200, "the panel lost its middle")
        XCTAssertLessThanOrEqual(host.fittingSize.height, CGFloat(PopoverFit.tallest) + 1)
        withExtendedLifetime(host) {}
    }

    func testMenuPanelRedrawsForSendsAndRecent() {
        let model = quietModel()
        let first = popoverStamp(model.session, model.notes, model.settings, model.media, model.fileArea)
        model.fileSending = true
        let sending = popoverStamp(model.session, model.notes, model.settings, model.media, model.fileArea)
        XCTAssertNotEqual(first, sending, "the panel did not redraw when a send started")
        model.note("Renamed the phone \(UUID().uuidString.prefix(4))")
        XCTAssertNotEqual(sending, popoverStamp(model.session, model.notes, model.settings, model.media, model.fileArea))
    }

    // MARK: 2. Buttons answer at once

    func testButtonsAnswerWithAPopUpWhenThePhoneIsNotThere() {
        let model = quietModel()
        model.phase = .listening
        model.ring()
        XCTAssertEqual(model.toast.text, ButtonWords.notConnected)
        model.toast.show("x")
        model.stopRing()
        XCTAssertEqual(model.toast.text, ButtonWords.notConnected)
        model.toast.show("x")
        model.sendFile(URL(fileURLWithPath: "/tmp/none.txt"))
        XCTAssertEqual(model.toast.text, ButtonWords.notConnected)
        model.toast.show("x")
        model.renamePhone(id: "nobody")
        XCTAssertEqual(model.toast.text, "Pair a phone before renaming it")
    }

    func testTransferCardsSayWhereAndHowMuchIsLeft() {
        let pace = TransferPace.advance(name: "a.mov", sent: 12_000_000, total: 40_000_000, startedMs: 0, nowMs: 4_000)
        XCTAssertEqual(pace.remaining, "28.0 MB left")
        XCTAssertEqual(pace.amountLine, "12.0 MB of 40.0 MB · 28.0 MB left")
        XCTAssertEqual(DeskWords.toPhone("LE2111"), "To LE2111")
        XCTAssertEqual(DeskWords.fromPhone("No phone"), "From your phone")
    }
}
