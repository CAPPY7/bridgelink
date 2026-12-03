import Foundation
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

final class Round23Tests: XCTestCase {
    func testCommandCommaOpensSettingsAndCommandWCloses() {
        XCTAssertEqual(ShortcutMap.command(","), "settings")
        XCTAssertEqual(ShortcutMap.command("w"), "close")
        XCTAssertEqual(ShortcutMap.command("1"), "home")
        XCTAssertEqual(ShortcutMap.command("9"), "photos")
        XCTAssertNil(ShortcutMap.command("0"))
    }

    func testMacLinkFaceIsOneMapper() {
        XCTAssertEqual(MacLinkFace.label(MacLinkFace.look(.paired("Pixel"))), "Connected")
        XCTAssertEqual(MacLinkFace.label(MacLinkFace.look(.listening)), "Connecting")
        XCTAssertEqual(MacLinkFace.label(MacLinkFace.look(.idle)), "Disconnected")
        XCTAssertEqual(MacLinkFace.label(MacLinkFace.look(.failed("Off"))), "Failed")
        let listening = MacLinkFace.explain(.listening, host: "192.168.1.20", port: 8787)
        XCTAssertTrue(listening.contains("192.168.1.20:8787"))
        let idle = MacLinkFace.explain(.idle, host: "h", port: 1)
        XCTAssertEqual(idle, "Open BridgeLink on your Android phone on the same Wi-Fi.")
        XCTAssertFalse(idle.contains("on the Mac"))
        let again = MacLinkFace.line(.failed("Could not reach the phone"), host: "mac", port: 1)
        XCTAssertEqual(again, MacLinkFace.label(.failed) + ". " + MacLinkFace.explain(.failed("Could not reach the phone"), host: "mac", port: 1))
        XCTAssertTrue(again.contains("Could not reach the phone"))
    }

    func testFileNameFitsInTheMiddle() {
        let name = "quarterly-report-final-version.pdf"
        let cut = FileNameFit.middle(name, max: 16)
        XCTAssertLessThanOrEqual(cut.count, 16)
        XCTAssertTrue(cut.contains("…"))
        XCTAssertTrue(cut.hasPrefix("quarter"))
        XCTAssertTrue(cut.hasSuffix(".pdf"))
        XCTAssertEqual(FileNameFit.middle("short.pdf", max: 16), "short.pdf")
        XCTAssertEqual(FileNameFit.symbol("pic.jpg"), "photo")
    }

    func testActivityDeleteAndClearUseATempFile() throws {
        let folder = FileManager.default.temporaryDirectory.appendingPathComponent("round23-\(UUID().uuidString)")
        try FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        let url = folder.appendingPathComponent("history.json")
        _ = HistoryFile.append(line: "Keep me", url: url)
        _ = HistoryFile.append(line: "Drop me", url: url)
        let left = ActivityActions.remove(line: "Drop me", url: url)
        XCTAssertEqual(left, ["Keep me"])
        XCTAssertEqual(ActivityActions.clearFile(url: url), [])
        XCTAssertEqual(HistoryFile.load(from: url), [])
    }

    func testReducedMotionBlocksTheToastSlide() {
        XCTAssertFalse(MotionGate.allows(true))
        XCTAssertTrue(MotionGate.allows(false))
    }

    func testContrastFloorIsComputed() {
        let lowest = Contrast.lowestText()
        let icon = Contrast.lowestIcon()
        print("CONTRAST mac lowestText \(lowest)")
        print("CONTRAST mac lowestIcon \(icon)")
        XCTAssertGreaterThanOrEqual(lowest, 4.5)
        XCTAssertGreaterThanOrEqual(icon, 3.0)
        XCTAssertTrue(Theme.textContrastOK)
    }

    func testPhotosEmptyUsesMacPageState() {
        XCTAssertEqual(MacPageState.empty("photos"), "No photos yet")
        XCTAssertEqual(MacPageState.empty("messages"), EmptyCopy.messages)
    }
}
