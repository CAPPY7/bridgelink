import AppKit
import SwiftUI
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// 1.1.8 fixes from the owner's device test.
@MainActor
final class Round18Tests: XCTestCase {
    private func quietModel() -> LinkModel {
        setenv("BRIDGELINK_SHOTS", "1", 1)
        let model = LinkModel()
        model.pointerExplained = true
        return model
    }

    private func spin(_ seconds: TimeInterval = 0.3) {
        RunLoop.main.run(until: Date().addingTimeInterval(seconds))
    }

    /// The page must not be rebuilt when a store changes. A rebuild runs onAppear again,
    /// resets the scroll position, and loses a click. The Photos page used to reload in a loop this way.
    func testWatchedPageKeepsItsIdentityButStillRedraws() {
        let model = quietModel()
        let probe = AppearProbe()
        let root = PhotoWatch(photos: model.photos, grid: model.photoGrid, loads: model.loads) {
            ProbeView(probe: probe, photos: model.photos)
        }
        let host = NSHostingView(rootView: root.frame(width: 400, height: 300))
        host.frame = NSRect(x: 0, y: 0, width: 400, height: 300)
        let window = NSWindow(contentRect: host.frame, styleMask: [.borderless], backing: .buffered, defer: false)
        window.contentView = host
        host.layoutSubtreeIfNeeded()
        spin()
        XCTAssertEqual(probe.appeared, 1)
        let drawsBefore = probe.draws
        model.photos.phonePhotos = [PhonePhoto(id: "1", name: "a", thumb: nil)]
        spin()
        host.layoutSubtreeIfNeeded()
        model.photos.phonePhotos.append(PhonePhoto(id: "2", name: "b", thumb: nil))
        spin()
        host.layoutSubtreeIfNeeded()
        XCTAssertEqual(probe.appeared, 1, "the page was rebuilt; onAppear ran again")
        XCTAssertGreaterThan(probe.draws, drawsBefore, "the page did not redraw for the new photos")
        XCTAssertEqual(probe.lastCount, 2)
        withExtendedLifetime(window) {}
    }

    func testPageWatchNoLongerUsesId() throws {
        let file = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("Sources/BridgeLink/PageWatch.swift")
        let text = try String(contentsOf: file, encoding: .utf8)
        XCTAssertFalse(text.contains("content.id("), "a watch must not rebuild the page with .id")
        XCTAssertFalse(text.contains("ViewModifier"))
    }

    func testHistoryOlderThanADayDeletesItself() throws {
        let url = URL(fileURLWithPath: NSTemporaryDirectory()).appendingPathComponent("bridgelink-r18-history.json")
        try? FileManager.default.removeItem(at: url)
        let now = Date(timeIntervalSince1970: 1_800_000_000)
        let old = [HistoryFile.Entry(at: now.timeIntervalSince1970 - HistoryFile.keepSeconds - 60, line: "old line")]
        try JSONEncoder().encode(old).write(to: url)
        XCTAssertEqual(HistoryFile.append(line: "new line", url: url, now: now), ["new line"])
        XCTAssertEqual(HistoryFile.load(from: url, now: now), ["new line"])
        let later = now.addingTimeInterval(HistoryFile.keepSeconds + 1)
        XCTAssertEqual(HistoryFile.prune(url: url, now: later), [])
        XCTAssertEqual(HistoryFile.load(from: url, now: later), [])
    }

    func testOldHistoryFileUsesTheFileTime() throws {
        let url = URL(fileURLWithPath: NSTemporaryDirectory()).appendingPathComponent("bridgelink-r18-legacy.json")
        try JSONEncoder().encode(["a", "b"]).write(to: url)
        XCTAssertEqual(HistoryFile.load(from: url), ["a", "b"])
        let tomorrow = Date().addingTimeInterval(HistoryFile.keepSeconds + 60)
        XCTAssertEqual(HistoryFile.load(from: url, now: tomorrow), [])
    }

    func testNewLinkAlwaysSendsTheMacBattery() {
        XCTAssertFalse(BatteryResend.sawAfterNewLink())
        let model = quietModel()
        model.sawMacBattery = true
        model.macLevel = 50
        // Same reset promote() runs on a new link.
        model.sawMacBattery = BatteryResend.sawAfterNewLink()
        XCTAssertTrue(Features.batteryChanged(previousLevel: 50, previousCharging: false, hadSample: model.sawMacBattery, level: 50, charging: false))
        let source = try? String(contentsOf: URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("Sources/BridgeLink/LinkSession.swift"), encoding: .utf8)
        XCTAssertTrue(source?.contains("sawMacBattery = BatteryResend.sawAfterNewLink()") == true)
    }

    func testVolumeSteps() {
        XCTAssertEqual(VolumeStep.parse(" 40 "), 40)
        XCTAssertEqual(VolumeStep.parse("150"), 100)
        XCTAssertNil(VolumeStep.parse("loud"))
        XCTAssertEqual(VolumeStep.nudge("95", by: 10), 100)
        XCTAssertEqual(VolumeStep.nudge("5", by: -10), 0)
    }

    func testTapsShowAToast() {
        let model = quietModel()
        model.dismissNotification()
        XCTAssertEqual(model.toast.text, ToastWords.dismiss(sent: false))
        model.setMirror(true)
        XCTAssertEqual(model.toast.text, "Notification mirroring is on")
        model.setMirror(false)
        XCTAssertEqual(model.toast.text, "Notification mirroring is off")
        let view = DeskWindow(tab: .notifications).environmentObject(model).frame(width: 980, height: 640)
        XCTAssertNotNil(ImageRenderer(content: view).nsImage)
        let expect = expectation(description: "toast hides")
        DispatchQueue.main.asyncAfter(deadline: .now() + ToastWords.seconds + 0.4) { expect.fulfill() }
        wait(for: [expect], timeout: ToastWords.seconds + 2)
        XCTAssertEqual(model.toast.text, "")
    }

    func testFirstClickHostTakesTheFirstClick() {
        let controller = FirstClickController(rootView: Text("x"))
        XCTAssertTrue(controller.view.acceptsFirstMouse(for: nil))
    }
}

@MainActor
final class AppearProbe {
    var appeared = 0
    var draws = 0
    var lastCount = 0
}

private struct ProbeView: View {
    let probe: AppearProbe
    @ObservedObject var photos: PhotoArea

    var body: some View {
        let _ = record()
        Text("\(photos.phonePhotos.count)")
            .onAppear { probe.appeared += 1 }
    }

    private func record() {
        probe.draws += 1
        probe.lastCount = photos.phonePhotos.count
    }
}
