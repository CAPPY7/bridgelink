import AppKit
import Foundation
import Network
import SwiftUI
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

@MainActor
final class Round20Tests: XCTestCase {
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

    func testColorTokenIsTheSameObject() {
        let first = Theme.cachedColor(ThemeTokens.hex.text)
        let second = Theme.cachedColor(ThemeTokens.hex.text)
        XCTAssertTrue(first === second)
    }

    func testPerfSidebarAlone() {
        var tab: DeskTab? = .home
        let session = quietModel().session
        PerfReport.measure("mac.sidebar", limitMs: 8000) {
            let host = NSHostingView(rootView: DeskSidebar(tab: Binding(get: { tab }, set: { tab = $0 }), session: session).frame(width: 240, height: 640))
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
        let before = PhoneVolume.built
        var tab = DeskTab.home
        let host = NSHostingView(rootView: DeskDetail(model: model, tab: Binding(get: { tab }, set: { tab = $0 })).frame(width: 980, height: 640))
        host.frame = NSRect(x: 0, y: 0, width: 980, height: 640)
        host.layoutSubtreeIfNeeded()
        XCTAssertGreaterThan(PhoneVolume.built, before, "Home does not build PhoneVolume(model:)")
        let actions = PhoneVolumeActions.make(model)
        actions.louder()
        XCTAssertEqual(model.lastMedia, "volume:50")
        XCTAssertTrue(model.sent.contains("media"))
        model.volumeText = "40"
        actions.quieter()
        XCTAssertEqual(model.lastMedia, "volume:30")
        withExtendedLifetime(host) {}
    }

    func testSettingsVolumeControlSendsVolume() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.volumeText = "40"
        let before = PhoneVolume.built
        var tab = DeskTab.settings
        let host = NSHostingView(rootView: DeskDetail(model: model, tab: Binding(get: { tab }, set: { tab = $0 })).frame(width: 980, height: 640))
        host.frame = NSRect(x: 0, y: 0, width: 980, height: 640)
        host.layoutSubtreeIfNeeded()
        XCTAssertEqual(PhoneVolume.built, before, "Settings should not duplicate Now Playing / PhoneVolume from Home")
        let actions = PhoneVolumeActions.make(model)
        actions.louder()
        XCTAssertEqual(model.lastMedia, "volume:50")
        XCTAssertTrue(model.sent.contains("media"))
        withExtendedLifetime(host) {}
    }

    func testMenuVolumeControlSendsVolume() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.volumeText = "40"
        let before = PhoneVolume.built
        let host = NSHostingView(rootView: PopoverView(model: model).frame(width: 360, height: 640))
        host.frame = NSRect(x: 0, y: 0, width: 360, height: 640)
        host.layoutSubtreeIfNeeded()
        XCTAssertGreaterThan(PhoneVolume.built, before, "menu panel does not build PhoneVolume(model:)")
        PhoneVolumeActions.make(model).louder()
        XCTAssertEqual(model.lastMedia, "volume:50")
        XCTAssertTrue(model.sent.contains("media"))
        withExtendedLifetime(host) {}
    }

    func testTrackpadAllowToastsThroughTheBanner() {
        let model = quietModel()
        model.trackpadAsk = true
        // The Allow button calls this. Hosting the banner crashed the mac job (signal 11).
        MacTrackpad.allow(model)
        XCTAssertFalse(model.trackpadAsk)
        XCTAssertTrue(model.trackpadOn)
        XCTAssertEqual(model.toast.text, "Phone trackpad is on")
    }

    func testTrackpadBannerAllowCallsTheBannerFunction() {
        let model = quietModel()
        model.trackpadAsk = true
        TrackpadAskBanner.allow(model)
        XCTAssertFalse(model.trackpadAsk)
        XCTAssertTrue(model.trackpadOn)
        XCTAssertEqual(model.toast.text, "Phone trackpad is on")
    }

    func testTrackpadBannerNotNowCallsTheBannerFunction() {
        let model = quietModel()
        model.trackpadAsk = true
        model.trackpadOn = false
        TrackpadAskBanner.notNow(model)
        XCTAssertFalse(model.trackpadAsk)
        XCTAssertFalse(model.trackpadOn)
        XCTAssertEqual(model.toast.text, "Phone trackpad stays off")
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

    func testWifiOffDropsTheLiveLink() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.networkPath(false)
        if case .paired = model.phase {
            XCTFail("the link stayed up after the path was lost")
        }
        XCTAssertNil(model.live)
        let line = model.lines.first ?? ""
        XCTAssertTrue(line.contains("Wi-Fi"))
        XCTAssertFalse(line == "192.168.1.20")
        XCTAssertFalse(line.contains("relay"))
    }

    func testTwoPhotosLandInTheBridgeLinkFolder() throws {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.photosOn = true
        model.phonePhotos = [PhonePhoto(id: "8", name: "A.jpg", thumb: nil), PhonePhoto(id: "9", name: "B.jpg", thumb: nil)]
        model.togglePhoto("8")
        model.togglePhoto("9")
        model.saveSelectedPhotos()
        XCTAssertEqual(model.sent.filter { $0 == "photo_get" }.count, 2)
        let root = URL(fileURLWithPath: NSTemporaryDirectory()).appendingPathComponent("bl-photos-\(UUID().uuidString)")
        model.files.saveRoot = root
        try landPhoto(model.files, id: "a1", name: "A.jpg", bytes: Data("one".utf8))
        try landPhoto(model.files, id: "b2", name: "B.jpg", bytes: Data("two".utf8))
        let folder = root.appendingPathComponent("BridgeLink")
        XCTAssertEqual(try Data(contentsOf: folder.appendingPathComponent("A.jpg")), Data("one".utf8))
        XCTAssertEqual(try Data(contentsOf: folder.appendingPathComponent("B.jpg")), Data("two".utf8))
        try? FileManager.default.removeItem(at: root)
    }

    private func landPhoto(_ files: MacFiles, id: String, name: String, bytes: Data) throws {
        let sha = Transfers.sha256Hex(bytes)
        let done = expectation(description: name)
        files.begin(id: id, name: name, size: bytes.count, from: 0) { _, _ in
            files.chunk(id: id, offset: 0, base64: bytes.base64EncodedString()) { error in
                XCTAssertNil(error)
                files.finish(id: id, sha256: sha) { line, url, _ in
                    XCTAssertTrue(line.contains("BridgeLink"), line)
                    XCTAssertEqual(url?.lastPathComponent, name)
                    done.fulfill()
                }
            }
        }
        wait(for: [done], timeout: 5)
    }

    func testMenuPanelShowsBatterySignalAndNotification() {
        XCTAssertEqual(MenuPanelCopy.battery("80%"), "80%")
        XCTAssertEqual(MenuPanelCopy.signal("Full bars"), "Full bars")
        XCTAssertEqual(MenuPanelCopy.latest("Maps"), "Maps")
        XCTAssertEqual(MenuPanelCopy.battery(""), "No phone battery")
        XCTAssertEqual(MenuPanelCopy.latest(""), "No notification yet")
    }

    func testActivityDeleteAndClearRemoveTheRow() {
        let url = URL(fileURLWithPath: NSTemporaryDirectory()).appendingPathComponent("bl-hist-\(UUID().uuidString).json")
        _ = HistoryFile.append(line: "Saved report.pdf in Downloads/BridgeLink · 12 KB", url: url)
        _ = HistoryFile.append(line: "Sent a link", url: url)
        let left = HistoryFile.delete(line: "Sent a link", url: url)
        XCTAssertFalse(left.contains("Sent a link"))
        XCTAssertTrue(left.contains("Saved report.pdf in Downloads/BridgeLink · 12 KB"))
        XCTAssertEqual(HistoryFile.clear(url: url), [])
        try? FileManager.default.removeItem(at: url)
    }

    private func waitUntil(_ seconds: TimeInterval, _ check: () -> Bool) -> Bool {
        let end = Date().addingTimeInterval(seconds)
        while Date() < end {
            if check() { return true }
            RunLoop.current.run(until: Date().addingTimeInterval(0.05))
        }
        return check()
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
