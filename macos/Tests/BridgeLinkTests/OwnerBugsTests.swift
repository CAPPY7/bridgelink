import Foundation
import Network
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// 1.3.2 owner bugs. Messages go through the real LinkModel.handle switch, like a phone frame.
@MainActor
final class OwnerBugsTests: XCTestCase {
    private let conn = NWConnection(host: "127.0.0.1", port: 9, using: .tcp)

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

    private func tempRoot() -> URL {
        URL(fileURLWithPath: NSTemporaryDirectory()).appendingPathComponent("bl-owner-\(UUID().uuidString)")
    }

    private func incomingURL(_ id: String) -> URL {
        FileManager.default.temporaryDirectory
            .appendingPathComponent("bridgelink-incoming", isDirectory: true)
            .appendingPathComponent(id)
    }

    // MARK: Bug 2: big files from the phone

    func testSeedAddsUpSoAResumeOver32KBContinues() {
        guard let file = IncomingFile(id: "5eed01", name: "a.bin", size: 100_000) else { return XCTFail("file") }
        file.seed(Data(repeating: 1, count: Transfers.chunk))
        file.seed(Data(repeating: 2, count: Transfers.chunk))
        XCTAssertEqual(file.written, Transfers.chunk * 2)
        XCTAssertNotNil(file.accept(offset: Transfers.chunk * 2, base64: Data(repeating: 3, count: 1000).base64EncodedString()))
        file.restart()
        XCTAssertEqual(file.written, 0)
        XCTAssertNotNil(file.accept(offset: 0, base64: Data(repeating: 4, count: 10).base64EncodedString()))
    }

    private func run(_ files: MacFiles, id: String, name: String, size: Int, chunks: [(Int, Data)], sha: String) -> (lines: [String?], have: Int, finish: String) {
        var lines: [String?] = []
        var have = -1
        var finish = ""
        let done = expectation(description: id)
        files.begin(id: id, name: name, size: size, from: 0) { _, offset in
            have = offset
            var left = chunks
            func next() {
                if left.isEmpty {
                    files.finish(id: id, sha256: sha) { line, _, _ in
                        finish = line
                        done.fulfill()
                    }
                    return
                }
                let (offset, data) = left.removeFirst()
                files.chunk(id: id, offset: offset, base64: data.base64EncodedString()) { line in
                    lines.append(line)
                    next()
                }
            }
            next()
        }
        wait(for: [done], timeout: 10)
        return (lines, have, finish)
    }

    func testResumedPartialOver32KBFinishes() throws {
        let files = MacFiles()
        let root = tempRoot()
        files.saveRoot = root
        defer { try? FileManager.default.removeItem(at: root) }
        let id = "a1" + String(UUID().uuidString.lowercased().replacingOccurrences(of: "-", with: "").prefix(12))
        let bytes = Data((0..<50_000).map { UInt8($0 % 251) })
        let part = incomingURL(id)
        try FileManager.default.createDirectory(at: part.deletingLastPathComponent(), withIntermediateDirectories: true)
        try bytes.prefix(40_000).write(to: part)
        let result = run(files, id: id, name: "resume.bin", size: bytes.count, chunks: [(40_000, bytes.subdata(in: 40_000..<50_000))], sha: Transfers.sha256Hex(bytes))
        XCTAssertEqual(result.have, 40_000)
        XCTAssertEqual(result.lines.compactMap { $0 }, [])
        XCTAssertTrue(result.finish.contains("BridgeLink"), result.finish)
        XCTAssertEqual(try Data(contentsOf: root.appendingPathComponent("BridgeLink/resume.bin")), bytes)
    }

    func testPhoneStartingAgainFromZeroIsAccepted() throws {
        let files = MacFiles()
        let root = tempRoot()
        files.saveRoot = root
        defer { try? FileManager.default.removeItem(at: root) }
        let id = "a2" + String(UUID().uuidString.lowercased().replacingOccurrences(of: "-", with: "").prefix(12))
        let bytes = Data((0..<50_000).map { UInt8($0 % 241) })
        let part = incomingURL(id)
        try FileManager.default.createDirectory(at: part.deletingLastPathComponent(), withIntermediateDirectories: true)
        try bytes.prefix(40_000).write(to: part)
        let size = Transfers.chunk
        let result = run(files, id: id, name: "again.bin", size: bytes.count, chunks: [
            (0, bytes.subdata(in: 0..<size)),
            (size, bytes.subdata(in: size..<bytes.count)),
        ], sha: Transfers.sha256Hex(bytes))
        XCTAssertEqual(result.lines.compactMap { $0 }, [])
        XCTAssertTrue(result.finish.contains("BridgeLink"), result.finish)
        XCTAssertEqual(try Data(contentsOf: root.appendingPathComponent("BridgeLink/again.bin")), bytes)
    }

    func testRefusedFileSaysSoOnceAndAsksThePhoneToStop() {
        let files = MacFiles()
        var outcomes: [MacFiles.ChunkOutcome] = []
        let done = expectation(description: "refused")
        files.chunkTracked(id: "0bad0bad", offset: 0, base64: "AAAA") { first in
            outcomes.append(first)
            files.chunkTracked(id: "0bad0bad", offset: 3, base64: "AAAA") { second in
                outcomes.append(second)
                done.fulfill()
            }
        }
        wait(for: [done], timeout: 5)
        XCTAssertTrue(outcomes[0].dropped)
        XCTAssertNotNil(outcomes[0].line)
        XCTAssertTrue(outcomes[1].ignored)
    }

    func testIncomingBigFileShowsCardAndCancelTellsThePhone() {
        let model = quietModel()
        let root = tempRoot()
        model.files.saveRoot = root
        defer { try? FileManager.default.removeItem(at: root) }
        let id = "b1" + String(UUID().uuidString.lowercased().replacingOccurrences(of: "-", with: "").prefix(12))
        phone(model, "file_begin", ["id": id, "name": "holiday.mov", "size": String(1_200_000_000)])
        XCTAssertTrue(waitUntil(3) { model.fileArea.receiveId == id }, "no receive card")
        XCTAssertTrue(model.fileArea.receive.label.hasPrefix("Receiving holiday.mov"), model.fileArea.receive.label)
        XCTAssertEqual(model.six.lastNote, AskWords.receivingTitle("holiday.mov"))
        phone(model, "file_chunk", ["id": id, "offset": "0", "data": Data(repeating: 7, count: Transfers.chunk).base64EncodedString()])
        _ = waitUntil(0.5) { false }
        XCTAssertEqual(model.fileArea.receiveId, id, "a good chunk must not drop the card")
        model.cancelReceive()
        XCTAssertTrue(model.sent.contains("file_cancel"))
        XCTAssertEqual(model.fileArea.receiveId, "")
        try? FileManager.default.removeItem(at: incomingURL(id))
    }

    func testPhoneCancelAndFinishClearTheCard() {
        let model = quietModel()
        let root = tempRoot()
        model.files.saveRoot = root
        defer { try? FileManager.default.removeItem(at: root) }
        let stop = "c1" + String(UUID().uuidString.lowercased().replacingOccurrences(of: "-", with: "").prefix(12))
        phone(model, "file_begin", ["id": stop, "name": "a.bin", "size": "100"])
        XCTAssertTrue(waitUntil(3) { model.fileArea.receiveId == stop })
        phone(model, "file_cancel", ["id": stop])
        XCTAssertEqual(model.fileArea.receiveId, "")
        // The saved-file notification ("note.txt saved") needs a real app bundle, which
        // swift test does not have. So check the finish path on the file store itself.
        let done = "d1" + String(UUID().uuidString.lowercased().replacingOccurrences(of: "-", with: "").prefix(12))
        let bytes = Data("hello mac".utf8)
        phone(model, "file_begin", ["id": done, "name": "note.txt", "size": String(bytes.count)])
        XCTAssertTrue(waitUntil(3) { model.fileArea.receiveId == done })
        phone(model, "file_chunk", ["id": done, "offset": "0", "data": bytes.base64EncodedString()])
        let finished = expectation(description: "finished")
        model.files.finish(id: done, sha256: Transfers.sha256Hex(bytes)) { line, url, _ in
            XCTAssertNotNil(url, line)
            finished.fulfill()
        }
        wait(for: [finished], timeout: 5)
        model.finishReceive(id: done)
        XCTAssertEqual(model.fileArea.receiveId, "", "card stayed after the file finished")
        XCTAssertEqual(try? Data(contentsOf: root.appendingPathComponent("BridgeLink/note.txt")), bytes)
    }

    func testReceiveRedrawsAtMostOncePerPercentOrSecond() {
        let pace = TransferPace.receiving(name: "x.mov", got: 500, total: 1000, startedMs: 0, nowMs: 1000)
        XCTAssertEqual(pace.percent, 50)
        XCTAssertTrue(pace.label.hasPrefix("Receiving x.mov"))
        XCTAssertTrue(TransferPace.showReceive(lastPercent: -1, percent: 0, lastShownMs: 0, nowMs: 0))
        XCTAssertFalse(TransferPace.showReceive(lastPercent: 5, percent: 5, lastShownMs: 0, nowMs: 200))
        XCTAssertTrue(TransferPace.showReceive(lastPercent: 5, percent: 6, lastShownMs: 0, nowMs: 200))
        XCTAssertTrue(TransferPace.showReceive(lastPercent: 5, percent: 5, lastShownMs: 0, nowMs: 1000))
    }

    // MARK: Bug 3: the Mac hears the phone's answer

    func testSwitchOffCameraStopsWaitingAndTellsYou() {
        let model = quietModel()
        model.six.camOn = true
        phone(model, "error", ["code": "feature_off", "feature": "camera", "body": "The camera is off on the phone."])
        XCTAssertFalse(model.six.camOn)
        XCTAssertEqual(model.six.camStatus, "The camera is off on the phone.")
        XCTAssertEqual(model.six.lastNote, AskWords.offTitle(AskWords.camera))
    }

    func testMirrorWaitsForAllowThenHearsNo() {
        let model = quietModel()
        model.six.mirrorOn = true
        model.mirrorLive.mirrorOn(nowMs: 0)
        phone(model, "error", ["code": "ask_wait", "feature": "mirror", "body": ""])
        XCTAssertEqual(model.six.mirrorStatus, MirrorLive.asking)
        model.mirrorLive.tick(nowMs: 9_000)
        XCTAssertEqual(model.mirrorLive.line, MirrorLive.asking)
        phone(model, "error", ["code": "denied", "feature": "mirror", "body": "You said no to screen share."])
        XCTAssertFalse(model.six.mirrorOn)
        XCTAssertEqual(model.six.mirrorStatus, "You said no to screen share.")
        XCTAssertEqual(model.six.lastNote, "Your phone said no")
    }

    func testPhotosOffShowsOnThePhotosPage() {
        let model = quietModel()
        phone(model, "error", ["code": "feature_off", "feature": "photos", "body": ""])
        XCTAssertTrue(model.photos.phoneSaysOff)
        model.phase = .paired("Pixel")
        model.photosOn = true
        model.askPhotos(0)
        XCTAssertTrue(model.sent.contains("photo_list"))
        XCTAssertFalse(model.photos.phoneSaysOff)
    }

    func testPhoneStartedCameraAndMirrorAreShown() {
        let model = quietModel()
        let cam = ParsedEnvelope(id: "c", type: "cam_state", from: "android", ts: 1, payload: ["on": "1", "body": "The phone turned on its camera."])
        XCTAssertTrue(model.handleSix(cam, conn))
        XCTAssertTrue(model.six.camOn)
        XCTAssertEqual(model.six.lastNote, AskWords.phoneCamTitle)
        model.six.lastNote = ""
        let mirror = ParsedEnvelope(id: "m", type: "mirror_on", from: "android", ts: 2, payload: ["w": "1080", "h": "2400"])
        XCTAssertTrue(model.handleSix(mirror, conn))
        XCTAssertEqual(model.six.lastNote, AskWords.phoneMirrorTitle)
        model.six.lastNote = ""
        XCTAssertTrue(model.handleSix(mirror, conn))
        XCTAssertEqual(model.six.lastNote, "", "a second mirror_on is not news")
    }

    func testAskRepliesLeaveOtherErrorsAlone() {
        XCTAssertNil(AskWords.reply(code: "control_off", feature: "", body: "Control is off"))
        XCTAssertNil(AskWords.reply(code: "remote_switch", feature: "mirror", body: "x"))
        XCTAssertEqual(AskWords.reply(code: "feature_off", feature: "", body: "Turn on: show this phone's screen")?.feature, AskWords.mirror)
        XCTAssertEqual(AskWords.reply(code: "denied", feature: "cam", body: "")?.stops, true)
        XCTAssertEqual(AskWords.reply(code: "ask_wait", feature: "camera", body: "")?.notifies, false)
    }
}
