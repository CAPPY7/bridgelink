import AppKit
import SwiftUI
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

@MainActor
final class Round16Tests: XCTestCase {
    private func quietModel() -> LinkModel {
        setenv("BRIDGELINK_SHOTS", "1", 1)
        let model = LinkModel()
        model.pointerExplained = true
        return model
    }

    func testLockKeepsTrackpadChoiceThroughWake() {
        let flags = UserDefaults.standard.object(forKey: "flags")
        defer {
            if let flags {
                UserDefaults.standard.set(flags, forKey: "flags")
            } else {
                UserDefaults.standard.removeObject(forKey: "flags")
            }
        }
        let model = quietModel()
        model.setTrackpad(true)
        let saved = UserDefaults.standard.string(forKey: "flags") ?? ""
        MacWake.apply(model, "lock")
        XCTAssertTrue(model.trackpadOn)
        XCTAssertTrue(model.trackpadPaused)
        XCTAssertEqual(UserDefaults.standard.string(forKey: "flags") ?? "", saved)
        MacWake.apply(model, "unlock")
        XCTAssertTrue(model.trackpadOn)
        XCTAssertFalse(model.trackpadPaused)
        XCTAssertEqual(UserDefaults.standard.string(forKey: "flags") ?? "", saved)
    }

    func testAutoStopTrackpadWhenMirrorIsOff() {
        let flags = UserDefaults.standard.object(forKey: "flags")
        let choice = UserDefaults.standard.object(forKey: "autoStopMin")
        defer {
            if let flags { UserDefaults.standard.set(flags, forKey: "flags") } else { UserDefaults.standard.removeObject(forKey: "flags") }
            if let choice { UserDefaults.standard.set(choice, forKey: "autoStopMin") } else { UserDefaults.standard.removeObject(forKey: "autoStopMin") }
        }
        let model = quietModel()
        model.setAutoChoice("10")
        model.six.mirrorOn = true
        model.six.controlOn = false
        model.runAutoStop(nowMs: 1_000)
        model.runAutoStop(nowMs: 1_000 + 10 * 60_000)
        XCTAssertFalse(model.auto.stopped.contains("Phone control"))
        model.six.mirrorOn = false
        model.six.controlOn = false
        model.setTrackpad(true)
        model.auto.trackpad.startedMs = 0
        model.auto.trackpad.lastUsedMs = 0
        model.trackpadPaused = false
        model.runAutoStop(nowMs: 2_000)
        model.runAutoStop(nowMs: 2_000 + 10 * 60_000)
        XCTAssertFalse(model.six.mirrorOn)
        XCTAssertTrue(model.trackpadPaused)
        XCTAssertTrue(model.trackpadOn)
        XCTAssertTrue(model.auto.stopped.contains("Trackpad"))
        XCTAssertFalse(model.auto.stopped.contains("Phone control"))
    }

    func testTrackpadAskBannerDraws() {
        let model = quietModel()
        model.trackpadAsk = true
        model.accessTrusted = false
        let view = TrackpadAskBanner().environmentObject(model).frame(width: 640, height: 160)
        let renderer = ImageRenderer(content: view)
        let image = renderer.nsImage
        XCTAssertNotNil(image)
        XCTAssertGreaterThan(image?.size.width ?? 0, 10)
        XCTAssertEqual(model.trackpadBanner().text, TrackpadAsk.banner)
        XCTAssertTrue(TrackpadAsk.shows(model.trackpadAsk))
    }

    func testPhotoThumbIsNotDecodedTwice() throws {
        let cache = PhotoThumbCache()
        let url = Bundle.module.url(forResource: "tile", withExtension: "png", subdirectory: "Fixtures")
            ?? Bundle.module.url(forResource: "tile", withExtension: "png")
        let data = try Data(contentsOf: try XCTUnwrap(url))
        XCTAssertGreaterThan(data.count, 8)
        let first = cache.image(id: "a", data: data)
        let second = cache.image(id: "a", data: data)
        let image = try XCTUnwrap(first)
        XCTAssertTrue(image === second)
        XCTAssertGreaterThan(image.size.width, 0)
        XCTAssertEqual(cache.decodeCount, 1)
        XCTAssertEqual(cache.stats.decodes, 1)
    }

    func testHelloOkIsTheAcceptMessage() {
        XCTAssertEqual(ConnectHello.ok, "hello_ok")
    }
}
