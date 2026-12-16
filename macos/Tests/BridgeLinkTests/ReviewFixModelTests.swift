import AppKit
import Foundation
import Network
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// 1.3.2 review fixes through the real LinkModel message switch, like a phone frame.
@MainActor
final class ReviewFixModelTests: XCTestCase {
    private let conn = NWConnection(host: "127.0.0.1", port: 9, using: .tcp)
    private var made: [URL] = []

    override func setUp() {
        super.setUp()
        // Shared Folder is hidden in the app for now (round feedback2). These tests still check its rules.
        SharedFolderGate.on = true
    }

    override func tearDown() {
        SharedFolderGate.on = false
        for url in made { try? FileManager.default.removeItem(at: url) }
        made = []
        super.tearDown()
    }

    private func quietModel() -> LinkModel {
        setenv("BRIDGELINK_SHOTS", "1", 1)
        let model = LinkModel()
        model.pointerExplained = true
        return model
    }

    private func folderModel() -> (LinkModel, SharedBox) {
        let base = FileManager.default.temporaryDirectory.appendingPathComponent("bl-review-model-\(UUID().uuidString)", isDirectory: true)
        made.append(base)
        let box = SharedBox(root: base.appendingPathComponent("Shared", isDirectory: true),
                            support: base.appendingPathComponent("Support", isDirectory: true))
        let model = quietModel()
        model.sharedBox = box
        model.phase = .paired("Pixel")
        model.folderOn = true
        model.folderPaused = false
        return (model, box)
    }

    private func envelope(_ type: String, _ payload: [String: String]) -> ParsedEnvelope {
        ParsedEnvelope(id: UUID().uuidString, type: type, from: "android", ts: 1, payload: payload)
    }

    private func sha(_ text: String) -> String {
        Transfers.sha256Hex(Data(text.utf8))
    }

    private func write(_ box: SharedBox, _ name: String, _ text: String) {
        try? Data(text.utf8).write(to: box.root().appendingPathComponent(name))
    }

    private func waitUntil(_ seconds: TimeInterval, _ check: () -> Bool) -> Bool {
        let end = Date().addingTimeInterval(seconds)
        while Date() < end {
            if check() { return true }
            RunLoop.current.run(until: Date().addingTimeInterval(0.05))
        }
        return check()
    }

    func testAgreedFileIsUpdatedAndTheNewVersionIsRemembered() {
        let (model, box) = folderModel()
        write(box, "n.txt", "v1")
        box.agree("n.txt", sha("v1"))
        let index = StageFive.encodeIndex([StageFive.Entry(path: "n.txt", size: 2, mtime: 1, sha: sha("v2"), deleted: false)])
        XCTAssertTrue(model.handleFive(envelope("folder_index", ["body": index]), conn))
        XCTAssertTrue(waitUntil(3) { model.sent.contains("folder_want") }, "\(model.sent)")
        let raw = Data("v2".utf8)
        XCTAssertTrue(model.handleFive(envelope("folder_part", [
            "path": "n.txt", "offset": "0", "size": String(raw.count), "mtime": "1", "sha": sha("v2"), "data": raw.base64EncodedString(),
        ]), conn))
        let file = box.root().appendingPathComponent("n.txt")
        XCTAssertTrue(waitUntil(3) { (try? Data(contentsOf: file)) == raw })
        XCTAssertTrue(waitUntil(3) { box.baseOf("n.txt") == self.sha("v2") })
        let names = (try? FileManager.default.contentsOfDirectory(atPath: box.root().path))?.filter { !$0.hasPrefix(".") } ?? []
        XCTAssertEqual(names, ["n.txt"], "no conflict copy for a file only the phone changed")
    }

    func testMacEditIsKeptWhenThePhoneSendsAnOlderChange() {
        let (model, box) = folderModel()
        write(box, "n.txt", "edited on the Mac")
        box.agree("n.txt", sha("v1"))
        let raw = Data("edited on the phone".utf8)
        XCTAssertTrue(model.handleFive(envelope("folder_part", [
            "path": "n.txt", "offset": "0", "size": String(raw.count), "mtime": "1", "sha": sha("edited on the phone"),
            "data": raw.base64EncodedString(),
        ]), conn))
        XCTAssertTrue(waitUntil(3) {
            ((try? FileManager.default.contentsOfDirectory(atPath: box.root().path))?.filter { !$0.hasPrefix(".") }.count ?? 0) == 2
        }, "both versions are kept")
    }

    func testPushNeverDeletesWhenTheFolderSuddenlyLooksEmpty() throws {
        let (model, box) = folderModel()
        write(box, "a.txt", "a")
        write(box, "b.txt", "b")
        box.saveSeen(StageFive.encodeIndex(box.scan()))
        try FileManager.default.removeItem(at: box.root().appendingPathComponent("a.txt"))
        try FileManager.default.removeItem(at: box.root().appendingPathComponent("b.txt"))
        model.sent = []
        model.pushFolder()
        XCTAssertTrue(waitUntil(3) { model.sent.contains("folder_index") }, "\(model.sent)")
        XCTAssertFalse(model.sent.contains("folder_delete"))
        XCTAssertEqual(StageFive.decodeIndex(box.seenBody()).count, 2, "the old list is kept until the folder is readable again")
    }

    func testPushSendsARealDelete() throws {
        let (model, box) = folderModel()
        write(box, "a.txt", "a")
        write(box, "b.txt", "b")
        box.saveSeen(StageFive.encodeIndex(box.scan()))
        try FileManager.default.removeItem(at: box.root().appendingPathComponent("b.txt"))
        model.sent = []
        model.pushFolder()
        XCTAssertTrue(waitUntil(3) { model.sent.contains("folder_index") }, "\(model.sent)")
        XCTAssertTrue(model.sent.contains("folder_delete"))
    }

    func testBusyFolderDebounceKeepsTheFirstChangeTime() {
        let (model, _) = folderModel()
        model.armFolderDebounce()
        let first = model.folderDebounceSince
        XCTAssertNotNil(first)
        RunLoop.current.run(until: Date().addingTimeInterval(0.05))
        model.armFolderDebounce()
        XCTAssertEqual(model.folderDebounceSince, first, "later changes do not push the deadline back")
        model.stopFolderWatch()
        XCTAssertNil(model.folderDebounceSince)
    }

    func testPhotoGridKeepsTheNewestAndStopsLoading() {
        let model = quietModel()
        model.photosOn = true
        model.applyPhotoPage("0", (1...300).map(String.init).joined(separator: ","), true)
        model.applyPhotoPage("300", (301...450).map(String.init).joined(separator: ","), true)
        XCTAssertEqual(model.phonePhotos.count, PhotoLimits.shown)
        XCTAssertEqual(model.phonePhotos.first?.id, "1", "the newest photo stays at the top")
        XCTAssertFalse(model.photoMore)
    }

    func testEmptyThumbKeepsThePictureAndShowsTheName() {
        let model = quietModel()
        model.photosOn = true
        model.applyPhotoPage("0", "5", false)
        let bytes = Data([1, 2, 3])
        model.applyPhotoThumb("5", "Tile", bytes.base64EncodedString())
        model.applyPhotoThumb("5", "IMG_5.jpg", "")
        XCTAssertEqual(model.phonePhotos.first?.name, "IMG_5.jpg")
        XCTAssertEqual(model.phonePhotos.first?.thumb, bytes)
    }

    func testThumbCacheShowsANewPictureForTheSameId() {
        XCTAssertNotEqual(PhotoThumbCache.key("5", Data([1, 2, 3])), PhotoThumbCache.key("5", Data([1, 2, 4])))
        XCTAssertEqual(PhotoThumbCache.key("5", Data([1, 2, 3])), PhotoThumbCache.key("5", Data([1, 2, 3])))
        let cache = PhotoThumbCache()
        _ = cache.image(id: "5", data: Data([1, 2, 3]))
        _ = cache.image(id: "5", data: Data([9, 9, 9, 9]))
        XCTAssertEqual(cache.decodeCount, 2)
    }

    func testPhoneCameraStopShowsWhy() {
        let model = quietModel()
        model.six.camOn = true
        XCTAssertTrue(model.handleSix(envelope("cam_stop", ["body": "The camera was lost on the phone."]), conn))
        XCTAssertFalse(model.six.camOn)
        XCTAssertEqual(model.six.camStatus, "The camera was lost on the phone.")
        XCTAssertTrue(model.handleSix(envelope("cam_stop", [:]), conn))
        XCTAssertEqual(model.six.camStatus, "The phone stopped the camera.")
    }

    func testMirrorStopEndsTheMirrorClock() {
        let model = quietModel()
        model.six.mirrorOn = true
        model.armMirrorWatch()
        XCTAssertNotNil(model.mirrorClock)
        XCTAssertTrue(model.handleSix(envelope("mirror_stop", ["body": "Screen sharing stopped on the phone."]), conn))
        XCTAssertNil(model.mirrorClock)
        XCTAssertFalse(model.six.mirrorOn)
        XCTAssertEqual(model.six.mirrorStatus, "Screen sharing stopped on the phone.")
        model.armMirrorWatch()
        model.stopMirror()
        XCTAssertNil(model.mirrorClock)
    }
}
