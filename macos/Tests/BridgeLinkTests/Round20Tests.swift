import AppKit
import Foundation
import Network
import SwiftUI
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

@MainActor
final class Round20Tests: XCTestCase {
    private func quietModel() -> LinkModel {
        setenv("BRIDGELINK_SHOTS", "1", 1)
        let model = LinkModel()
        model.pointerExplained = true
        return model
    }

    func testColorTokenIsTheSameObject() {
        let first = Theme.cachedColor(ThemeTokens.hex.text)
        let second = Theme.cachedColor(ThemeTokens.hex.text)
        XCTAssertTrue(first === second)
    }

    func testPerfSidebarAlone() {
        var tab: DeskTab? = .home
        PerfReport.measure("mac.sidebar", limitMs: 8000) {
            let host = NSHostingView(rootView: DeskSidebar(tab: Binding(get: { tab }, set: { tab = $0 })).frame(width: 240, height: 640))
            host.frame = NSRect(x: 0, y: 0, width: 240, height: 640)
            host.layoutSubtreeIfNeeded()
        }
    }

    func testPerfOnePageWithoutTheSplit() {
        let model = quietModel()
        var tab = DeskTab.home
        PerfReport.measure("mac.pageBody.Home", limitMs: 8000) {
            let host = NSHostingView(rootView: DeskDetail(model: model, tab: Binding(get: { tab }, set: { tab = $0 })).frame(width: 740, height: 640))
            host.frame = NSRect(x: 0, y: 0, width: 740, height: 640)
            host.layoutSubtreeIfNeeded()
        }
    }

    func testPerfColorTokens() {
        PerfReport.measure("mac.colorTokens.10000", limitMs: 8000) {
            var last: NSColor?
            for _ in 0..<10_000 {
                last = Theme.cachedColor(ThemeTokens.hex.text)
            }
            XCTAssertNotNil(last)
        }
    }

    func testHomeVolumeControlSendsVolume() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.volumeText = "40"
        var tab = DeskTab.home
        var labels: [String] = []
        XCTAssertTrue(press("Phone louder", DeskDetail(model: model, tab: Binding(get: { tab }, set: { tab = $0 })), &labels), "saw \(labels)")
        XCTAssertEqual(model.lastMedia, "volume:50")
        XCTAssertTrue(model.sent.contains("media"))
    }

    func testSettingsVolumeControlSendsVolume() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.volumeText = "40"
        var labels: [String] = []
        XCTAssertTrue(press("Phone louder", MediaButtons(model: model).frame(width: 640, height: 280), &labels), "saw \(labels)")
        XCTAssertEqual(model.lastMedia, "volume:50")
        XCTAssertFalse(model.lastMedia.contains("Volume 0"))
    }

    func testTrackpadAllowToastsThroughTheBanner() {
        let model = quietModel()
        model.trackpadAsk = true
        var labels: [String] = []
        XCTAssertTrue(press("Allow", TrackpadAskBanner(model: model).frame(width: 640, height: 220), &labels), "saw \(labels)")
        XCTAssertFalse(model.trackpadAsk)
        XCTAssertTrue(model.trackpadOn)
        XCTAssertEqual(model.toast.text, "Phone trackpad is on")
    }

    func testActivityRowTheUserSeesHasATimeAndNoDirectionCode() {
        let model = quietModel()
        model.note("Saved report.pdf in Downloads/BridgeLink · 12 KB")
        let row = model.shown.first ?? ""
        XCTAssertTrue(row.contains("report.pdf"))
        XCTAssertTrue(row.contains("From the phone"))
        XCTAssertTrue(row.contains("12 KB"))
        XCTAssertTrue(row.contains("Today,") || row.contains("Just now") || row.contains(":"))
        XCTAssertFalse(row.hasPrefix("in "))
        XCTAssertFalse(row.hasPrefix("out "))
        var tab = DeskTab.home
        let host = NSHostingView(rootView: DeskDetail(model: model, tab: Binding(get: { tab }, set: { tab = $0 })).frame(width: 980, height: 640))
        host.frame = NSRect(x: 0, y: 0, width: 980, height: 640)
        host.layoutSubtreeIfNeeded()
        XCTAssertNotNil(host)
    }

    func testFolderIndexThenPartWritesTheSharedFile() throws {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.folderOn = true
        model.folderPaused = false
        let raw = Data("hello-round20".utf8)
        let sha = Transfers.sha256Hex(raw)
        let name = "round20-\(UUID().uuidString.prefix(8)).txt"
        let index = StageFive.encodeIndex([
            StageFive.Entry(path: name, size: Int64(raw.count), mtime: 1, sha: sha, deleted: false),
        ])
        let conn = NWConnection(host: "127.0.0.1", port: 9, using: .tcp)
        let listed = ParsedEnvelope(id: "idx", type: "folder_index", from: "android", ts: 1, payload: ["body": index])
        XCTAssertTrue(model.handleFive(listed, conn))
        let part = ParsedEnvelope(id: "part", type: "folder_part", from: "android", ts: 2, payload: [
            "path": name,
            "offset": "0",
            "size": String(raw.count),
            "mtime": "1",
            "sha": sha,
            "data": raw.base64EncodedString(),
        ])
        XCTAssertTrue(model.handleFive(part, conn))
        let file = model.sharedBox.root().appendingPathComponent(name)
        let appeared = waitUntil(2.0) { FileManager.default.fileExists(atPath: file.path) }
        XCTAssertTrue(appeared, "shared file was not written")
        let asked = waitUntil(2.0) { model.sent.contains("folder_want") }
        XCTAssertTrue(asked, "folder_index did not ask for the file: \(model.sent)")
        XCTAssertEqual(try Data(contentsOf: file), raw)
        try? FileManager.default.removeItem(at: file)
    }

    func testAskPhotosSendsPhotoList() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.photosOn = true
        model.askPhotos(0)
        XCTAssertTrue(model.sent.contains("photo_list"))
        XCTAssertTrue(model.loads.loading("photos"))
    }

    func testPhotoPageAndThumbAndOff() {
        let model = quietModel()
        model.photosOn = true
        model.applyPhotoPage("0", "4,5,nope", true)
        XCTAssertEqual(model.phonePhotos.map(\.id), ["4", "5"])
        XCTAssertTrue(model.photoMore)
        model.applyPhotoPage("2", "5,6", false)
        XCTAssertEqual(model.phonePhotos.map(\.id), ["4", "5", "6"])
        XCTAssertFalse(model.photoMore)
        let bytes = Data([1, 2, 3, 4])
        model.applyPhotoThumb("5", "Tile", bytes.base64EncodedString())
        XCTAssertEqual(model.phonePhotos.first { $0.id == "5" }?.name, "Tile")
        XCTAssertEqual(model.phonePhotos.first { $0.id == "5" }?.thumb, bytes)
        model.applyPhotoThumb("5", "Big", Data(repeating: 9, count: 80_001).base64EncodedString())
        XCTAssertEqual(model.phonePhotos.first { $0.id == "5" }?.thumb, bytes)
        model.setPhotos(false)
        XCTAssertTrue(model.phonePhotos.isEmpty)
        XCTAssertFalse(model.photoMore)
        XCTAssertEqual(model.toast.text, "Phone photos are off")
    }

    func testSaveSelectedPhotosAsksForEachId() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.photosOn = true
        model.phonePhotos = [PhonePhoto(id: "8", name: "A", thumb: nil), PhonePhoto(id: "9", name: "B", thumb: nil)]
        model.togglePhoto("8")
        model.togglePhoto("9")
        model.saveSelectedPhotos()
        XCTAssertEqual(model.sent.filter { $0 == "photo_get" }.count, 2)
    }

    func testClipboardPageRedrawsWhenALinkArrives() {
        let model = quietModel()
        let probe = LinkProbe()
        let root = ClipWatch(clips: model.clipsArea, notify: model.notify, notes: model.notes) {
            LinkProbeView(probe: probe, text: model.pendingLink)
        }
        let host = NSHostingView(rootView: root.frame(width: 420, height: 240))
        host.frame = NSRect(x: 0, y: 0, width: 420, height: 240)
        let window = NSWindow(contentRect: host.frame, styleMask: [.borderless], backing: .buffered, defer: false)
        window.contentView = host
        host.layoutSubtreeIfNeeded()
        RunLoop.current.run(until: Date().addingTimeInterval(0.2))
        let drawsBefore = probe.draws
        model.pendingLink = "https://example.com/round20"
        RunLoop.current.run(until: Date().addingTimeInterval(0.3))
        host.layoutSubtreeIfNeeded()
        XCTAssertGreaterThan(probe.draws, drawsBefore, "clipboard page did not redraw")
        XCTAssertEqual(probe.last, "https://example.com/round20")
        withExtendedLifetime(window) {}
    }

    func testBadEnvelopeIsRefused() {
        XCTAssertThrowsError(try EnvelopeCodec.parse(Data("{".utf8)))
        XCTAssertThrowsError(try EnvelopeCodec.parse(Data(#"{"v":2}"#.utf8)))
    }

    private func waitUntil(_ seconds: TimeInterval, _ check: () -> Bool) -> Bool {
        let end = Date().addingTimeInterval(seconds)
        while Date() < end {
            if check() { return true }
            RunLoop.current.run(until: Date().addingTimeInterval(0.05))
        }
        return check()
    }

    private func press(_ label: String, _ view: some View, _ found: inout [String]) -> Bool {
        let host = NSHostingView(rootView: AnyView(view))
        host.frame = NSRect(x: 0, y: 0, width: 980, height: 640)
        let window = NSWindow(
            contentRect: host.frame,
            styleMask: [.titled],
            backing: .buffered,
            defer: false
        )
        window.contentView = host
        window.setFrameOrigin(NSPoint(x: -6000, y: -6000))
        window.makeKeyAndOrderFront(nil)
        host.layoutSubtreeIfNeeded()
        RunLoop.current.run(until: Date().addingTimeInterval(0.35))
        var seen = Set<ObjectIdentifier>()
        let hit = clickAny(label, host, &found, &seen, 0)
        withExtendedLifetime(window) {}
        return hit
    }

    private func clickAny(_ label: String, _ obj: NSObject, _ found: inout [String], _ seen: inout Set<ObjectIdentifier>, _ depth: Int) -> Bool {
        if depth > 30 { return false }
        let id = ObjectIdentifier(obj)
        if seen.contains(id) { return false }
        seen.insert(id)
        var names: [String] = []
        let access = axLabel(obj)
        if !access.isEmpty { names.append(access) }
        if let button = obj as? NSButton, !button.title.isEmpty { names.append(button.title) }
        found.append(contentsOf: names)
        if names.contains(label) {
            if let button = obj as? NSButton {
                button.performClick(nil)
            } else {
                _ = axPress(obj)
            }
            return true
        }
        if let view = obj as? NSView {
            for child in view.subviews where clickAny(label, child, &found, &seen, depth + 1) {
                return true
            }
        }
        for child in axChildren(obj) where clickAny(label, child, &found, &seen, depth + 1) {
            return true
        }
        return false
    }

    /// SwiftUI buttons are not always NSView. These selectors are the AppKit accessibility methods.
    private func axLabel(_ obj: NSObject) -> String {
        let sel = NSSelectorFromString("accessibilityLabel")
        guard obj.responds(to: sel) else { return "" }
        return obj.perform(sel)?.takeUnretainedValue() as? String ?? ""
    }

    private func axPress(_ obj: NSObject) -> Bool {
        let sel = NSSelectorFromString("accessibilityPerformPress")
        guard obj.responds(to: sel) else { return false }
        _ = obj.perform(sel)
        return true
    }

    private func axChildren(_ obj: NSObject) -> [NSObject] {
        let sel = NSSelectorFromString("accessibilityChildren")
        guard obj.responds(to: sel), let raw = obj.perform(sel)?.takeUnretainedValue() else { return [] }
        let list = raw as? [Any] ?? (raw as? NSArray).map { Array($0) } ?? []
        return list.compactMap { $0 as? NSObject }
    }
}

@MainActor
final class LinkProbe {
    var draws = 0
    var last = ""
}

private struct LinkProbeView: View {
    let probe: LinkProbe
    let text: String

    var body: some View {
        let _ = record()
        Text(text.isEmpty ? "none" : text)
    }

    private func record() {
        probe.draws += 1
        probe.last = text
    }
}
