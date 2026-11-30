import AppKit
import Combine
import SwiftUI
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

@MainActor
final class Round17Tests: XCTestCase {
    private func quietModel() -> LinkModel {
        setenv("BRIDGELINK_SHOTS", "1", 1)
        let model = LinkModel()
        model.pointerExplained = true
        return model
    }

    func testMirrorChangeDoesNotPublishPhotosOrMessages() {
        let model = quietModel()
        var photoTicks = 0
        var textTicks = 0
        let photosBag = model.photos.objectWillChange.sink { photoTicks += 1 }
        let textBag = model.texts.objectWillChange.sink { textTicks += 1 }
        model.six.mirrorStatus = "Picture is live"
        model.six.mirrorOn = true
        XCTAssertEqual(photoTicks, 0)
        XCTAssertEqual(textTicks, 0)
        model.photos.phonePhotos = [PhonePhoto(id: "9", name: "Tile", thumb: nil)]
        XCTAssertGreaterThan(photoTicks, 0)
        XCTAssertEqual(textTicks, 0)
        withExtendedLifetime((photosBag, textBag)) {}
    }

    func testHangTimesThePublishedUpdate() {
        let board = InboxBoard()
        let bag = board.objectWillChange.sink { _ in
            Thread.sleep(forTimeInterval: 0.3)
        }
        let item = StageFive.Sms(id: "1", address: "1", body: "m", incoming: true, sim: 0, at: 1)
        board.accept(item, nowMs: 0)
        XCTAssertGreaterThanOrEqual(board.pace.hangsOver250ms, 1)
        XCTAssertEqual(board.messages.count, 1)
        withExtendedLifetime(bag) {}
    }

    func testTransferSpeedAndTimeLeft() {
        let pace = TransferPace.advance(name: "notes.pdf", sent: 2_300_000, total: 10_000_000, startedMs: 0, nowMs: 1000)
        XCTAssertEqual(pace.percent, 23)
        XCTAssertEqual(pace.speed, "2.3 MB/s")
        XCTAssertEqual(pace.left, "3 s left")
        XCTAssertEqual(pace.detail, "23% · 2.3 MB/s · 3 s left")
        XCTAssertFalse(pace.sizeLine.isEmpty)
        let model = quietModel()
        model.fileSending = true
        model.transfer = pace
        let view = DeskWindow(tab: .home).environmentObject(model).frame(width: 980, height: 640)
        let renderer = ImageRenderer(content: view)
        XCTAssertNotNil(renderer.nsImage)
        XCTAssertEqual(model.transfer.detail, "23% · 2.3 MB/s · 3 s left")
    }

    func testPhotosMessagesAndNotificationsShowLoadState() {
        let model = quietModel()
        model.askPhotos(0)
        XCTAssertTrue(model.loads.failed("photos"))
        XCTAssertEqual(model.loads.sentence("photos"), EmptyCopy.failed)
        let photos = PhotosPane().environmentObject(model).frame(width: 700, height: 420)
        XCTAssertNotNil(ImageRenderer(content: photos).nsImage)
        model.askSms()
        XCTAssertTrue(model.loads.failed("messages"))
        XCTAssertEqual(model.loads.sentence("messages"), EmptyCopy.failed)
        let messages = MessagesPane().environmentObject(model).frame(width: 700, height: 420)
        XCTAssertNotNil(ImageRenderer(content: messages).nsImage)
        model.reloadNotes()
        XCTAssertFalse(model.loads.loading("notifications"))
        model.loads.fail("notifications")
        XCTAssertEqual(model.loads.sentence("notifications"), EmptyCopy.failed)
        let notes = DeskWindow(tab: .notifications).environmentObject(model).frame(width: 980, height: 640)
        XCTAssertNotNil(ImageRenderer(content: notes).nsImage)
    }

    func testPerfOpenMainWindow() {
        let model = quietModel()
        PerfReport.measure("mac.openWindow", limitMs: 15000) {
            let host = NSHostingView(rootView: DeskWindow(tab: .home).environmentObject(model).frame(width: 980, height: 640))
            host.frame = NSRect(x: 0, y: 0, width: 980, height: 640)
            host.layoutSubtreeIfNeeded()
        }
    }

    func testPerfPageSwitches() {
        let model = quietModel()
        for tab in DeskTab.allCases {
            PerfReport.measure("mac.pageSwitch.\(tab.title)", limitMs: 8000) {
                let host = NSHostingView(rootView: DeskWindow(tab: tab).environmentObject(model).frame(width: 980, height: 640))
                host.frame = NSRect(x: 0, y: 0, width: 980, height: 640)
                host.layoutSubtreeIfNeeded()
            }
        }
    }

    func testPerfThousandMessages() {
        let board = InboxBoard()
        PerfReport.measure("mac.messages.1000", limitMs: 5000) {
            for i in 0..<1_000 {
                let item = StageFive.Sms(id: "\(i)", address: "1", body: "m", incoming: true, sim: 0, at: Int64(i))
                board.accept(item, nowMs: Int64(i) * 100)
            }
        }
        XCTAssertLessThanOrEqual(board.publishes, 100)
    }

    func testPerfTwoHundredThumbs() throws {
        let url = Bundle.module.url(forResource: "tile", withExtension: "png", subdirectory: "Fixtures")
            ?? Bundle.module.url(forResource: "tile", withExtension: "png")
        let data = try Data(contentsOf: try XCTUnwrap(url))
        let cache = PhotoThumbCache()
        PerfReport.measure("mac.photoThumbs.200", limitMs: 8000) {
            for i in 0..<200 {
                XCTAssertNotNil(cache.image(id: "p\(i)", data: data))
            }
        }
    }

    func testPerfHeartbeatTick() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.lastRx = Date()
        PerfReport.measure("mac.heartbeatTick", limitMs: 2000) {
            model.heartbeatTick()
        }
    }
}

enum PerfReport {
    static func measure(_ name: String, limitMs: Double, _ body: () -> Void) {
        let start = DispatchTime.now().uptimeNanoseconds
        body()
        let ms = Double(DispatchTime.now().uptimeNanoseconds &- start) / 1_000_000.0
        let line = String(format: "PERF %@ %.1f ms", name, ms)
        print(line)
        fflush(stdout)
        let url = URL(fileURLWithPath: "/tmp/bridgelink-perf.txt")
        let data = (line + "\n").data(using: .utf8) ?? Data()
        if FileManager.default.fileExists(atPath: url.path), let handle = try? FileHandle(forWritingTo: url) {
            handle.seekToEndOfFile()
            handle.write(data)
            try? handle.close()
        } else {
            try? data.write(to: url)
        }
        XCTAssertLessThan(ms, limitMs, name)
    }
}
