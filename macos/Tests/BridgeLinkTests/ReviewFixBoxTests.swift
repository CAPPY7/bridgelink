import Foundation
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// 1.3.2 review fixes for the shared folder. Real SharedBox on a temporary folder, real files.
final class ReviewFixBoxTests: XCTestCase {
    private var made: [URL] = []

    override func tearDown() {
        for url in made { try? FileManager.default.removeItem(at: url) }
        made = []
        super.tearDown()
    }

    private func tempBox() -> (SharedBox, URL) {
        let base = FileManager.default.temporaryDirectory.appendingPathComponent("bl-review-\(UUID().uuidString)", isDirectory: true)
        made.append(base)
        let box = SharedBox(root: base.appendingPathComponent("Shared", isDirectory: true),
                            support: base.appendingPathComponent("Support", isDirectory: true))
        return (box, base)
    }

    private func sha(_ text: String) -> String {
        Transfers.sha256Hex(Data(text.utf8))
    }

    private func write(_ box: SharedBox, _ name: String, _ text: String) {
        let file = box.root().appendingPathComponent(name)
        try? FileManager.default.createDirectory(at: file.deletingLastPathComponent(), withIntermediateDirectories: true)
        try? Data(text.utf8).write(to: file)
    }

    private func text(_ box: SharedBox, _ name: String) -> String? {
        guard let data = try? Data(contentsOf: box.root().appendingPathComponent(name)) else { return nil }
        return String(data: data, encoding: .utf8)
    }

    private func names(_ box: SharedBox) -> [String] {
        ((try? FileManager.default.contentsOfDirectory(atPath: box.root().path)) ?? []).filter { !$0.hasPrefix(".") }.sorted()
    }

    private func contents(_ box: SharedBox) -> [String] {
        names(box).compactMap { text(box, $0) }.sorted()
    }

    @discardableResult
    private func arrive(_ box: SharedBox, _ name: String, _ body: String, base: String?) -> (String?, FolderSync.Stored?) {
        let raw = Data(body.utf8)
        var stored: FolderSync.Stored?
        let problem = box.part(path: name, offset: 0, size: Int64(raw.count), mtime: 1_700_000_000_000, sha: sha(body),
                               data: raw.base64EncodedString(), base: base, landed: { stored = $0 })
        return (problem, stored)
    }

    // MARK: Rules

    func testThreeWayDecide() {
        // Changed only on the other side: take it. Changed only here: keep it. Both: conflict.
        XCTAssertEqual(FolderSync.decide(paused: false, localExists: true, localSha: "aa", baseSha: "aa", remoteDeleted: false, remoteSha: "bb"), .take)
        XCTAssertEqual(FolderSync.decide(paused: false, localExists: true, localSha: "cc", baseSha: "aa", remoteDeleted: false, remoteSha: "aa"), .keep)
        XCTAssertEqual(FolderSync.decide(paused: false, localExists: true, localSha: "cc", baseSha: "aa", remoteDeleted: false, remoteSha: "bb"), .conflict)
        XCTAssertEqual(FolderSync.decide(paused: false, localExists: true, localSha: "cc", baseSha: nil, remoteDeleted: false, remoteSha: "bb"), .conflict)
        // Deleted here after both agreed: do not download it back.
        XCTAssertEqual(FolderSync.decide(paused: false, localExists: false, localSha: "", baseSha: "aa", remoteDeleted: false, remoteSha: "aa"), .keep)
        XCTAssertTrue(FolderSync.deletedHere(localExists: false, baseSha: "aa", remoteSha: "AA"))
        XCTAssertEqual(FolderSync.decide(paused: true, localExists: false, localSha: "", baseSha: nil, remoteDeleted: false, remoteSha: "aa"), .skip)
    }

    func testPlaceGivesBothDevicesTheSameName() {
        XCTAssertEqual(FolderSync.place(exists: false, localSha: "", baseSha: nil, incomingSha: "bb"), .write)
        XCTAssertEqual(FolderSync.place(exists: true, localSha: "aa", baseSha: "aa", incomingSha: "bb"), .overwrite)
        XCTAssertEqual(FolderSync.place(exists: true, localSha: "bb", baseSha: "aa", incomingSha: "bb"), .same)
        // Lower sha keeps the name, on the phone and on the Mac.
        XCTAssertEqual(FolderSync.place(exists: true, localSha: "cc", baseSha: "aa", incomingSha: "bb"), .moveLocal)
        XCTAssertEqual(FolderSync.place(exists: true, localSha: "bb", baseSha: "aa", incomingSha: "cc"), .copyIncoming)
    }

    func testConflictNamesAreNumbered() {
        let list = FolderSync.conflictNames("notes/a.txt")
        XCTAssertEqual(list.first, "notes/a (BridgeLink conflict).txt")
        XCTAssertEqual(list[1], "notes/a (conflict 1).txt")
        XCTAssertEqual(list.count, 100)
        XCTAssertEqual(FolderSync.conflictPath("README", 3), "README (conflict 3)")
        XCTAssertEqual(FolderSync.conflictPath(".hidden", 2), ".hidden (conflict 2)")
    }

    func testSavedListsBelongToOneFolder() {
        let wrapped = FolderSync.wrapSeen("root1", "a.txt\t1\t1\tsha\t0")
        XCTAssertEqual(FolderSync.seenBody(wrapped, "root1"), "a.txt\t1\t1\tsha\t0")
        XCTAssertEqual(FolderSync.seenBody(wrapped, "root2"), "")
        XCTAssertEqual(FolderSync.seenBody("a.txt\t1\t1\tsha\t0", "root1"), "", "a 1.3.1 list without an id counts as empty")
        let base = FolderSync.encodeBase("mac", "phone", ["notes/b.txt": "11", "c.txt": "22"])
        XCTAssertEqual(FolderSync.decodeBase(base, "mac", "phone"), ["notes/b.txt": "11", "c.txt": "22"])
        XCTAssertEqual(FolderSync.decodeBase(base, "mac", "other"), [:])
        XCTAssertNotEqual(FolderSync.rootId("/a"), FolderSync.rootId("/b"))
        XCTAssertEqual(FolderSync.rootId("/a").count, 16)
    }

    func testEscapeKeepsTabs() {
        XCTAssertEqual(StageFive.unescapeField(StageFive.escapeField("a\tb\nc\\d")), "a\tb\nc\\d")
        XCTAssertFalse(StageFive.escapeField("a\tb").contains("\t"))
    }

    func testBusyFolderStillPushesWithinMaxWait() {
        XCTAssertEqual(FolderSync.debounceDelay(quiet: 5, firstAt: 100, now: 100), 5)
        XCTAssertEqual(FolderSync.debounceDelay(quiet: 60, firstAt: 100, now: 130), 30)
        XCTAssertEqual(FolderSync.debounceDelay(quiet: 60, firstAt: 100, now: 500), 0)
    }

    // MARK: SharedBox on disk

    func testIncomingOverwritesOnlyTheAgreedVersion() {
        let (box, _) = tempBox()
        write(box, "a.txt", "v1")
        let (problem, stored) = arrive(box, "a.txt", "v2", base: sha("v1"))
        XCTAssertNil(problem)
        XCTAssertEqual(text(box, "a.txt"), "v2")
        XCTAssertEqual(names(box), ["a.txt"])
        XCTAssertEqual(stored, FolderSync.Stored(path: "a.txt", sha: sha("v2")))
    }

    func testLocalEditIsNeverOverwritten() {
        let (box, _) = tempBox()
        write(box, "a.txt", "edited on the Mac")
        let (problem, _) = arrive(box, "a.txt", "edited on the phone", base: sha("v1"))
        XCTAssertNil(problem)
        XCTAssertEqual(contents(box), ["edited on the Mac", "edited on the phone"])
        XCTAssertEqual(names(box).count, 2)
    }

    func testConflictCopiesAreNumberedAndNeverRepeated() {
        let (box, _) = tempBox()
        write(box, "a.txt", "mine")
        for body in ["x", "y", "z", "x"] {
            XCTAssertNil(arrive(box, "a.txt", body, base: nil).0)
        }
        XCTAssertEqual(contents(box), ["mine", "x", "y", "z"], "every version is kept once")
        XCTAssertTrue(names(box).contains("a (BridgeLink conflict).txt"))
        XCTAssertTrue(names(box).contains("a (conflict 1).txt"))
        XCTAssertTrue(names(box).contains("a (conflict 2).txt"))
    }

    func testBigFileConflictKeepsBoth() throws {
        let (box, base) = tempBox()
        write(box, "big.bin", "changed on the Mac")
        let tmp = base.appendingPathComponent("incoming.tmp")
        try Data("changed on the phone".utf8).write(to: tmp)
        XCTAssertNil(box.storeFile(path: "big.bin", from: tmp, base: sha("original")))
        XCTAssertEqual(contents(box), ["changed on the Mac", "changed on the phone"])
        XCTAssertFalse(FileManager.default.fileExists(atPath: tmp.path))
    }

    func testScanIsSortedCappedAndSkipsNamesThatCannotSync() {
        let (box, _) = tempBox()
        for n in (0..<(StageFive.folderCap + 5)).reversed() {
            write(box, String(format: "f%03d.txt", n), "n\(n)")
        }
        write(box, "bad\tname.txt", "tab")
        let scan = box.scanFull()
        XCTAssertTrue(scan.complete)
        XCTAssertTrue(scan.capped)
        XCTAssertEqual(scan.items.count, StageFive.folderCap)
        XCTAssertEqual(scan.items.map(\.path), (0..<StageFive.folderCap).map { String(format: "f%03d.txt", $0) })
        XCTAssertFalse(scan.items.contains { $0.path.contains("\t") })
    }

    func testMissingOrEmptiedFolderNeverDeletes() throws {
        let (box, _) = tempBox()
        write(box, "a.txt", "a")
        write(box, "b.txt", "b")
        box.saveSeen(StageFive.encodeIndex(box.scan()))
        let seen = StageFive.decodeIndex(box.seenBody())
        XCTAssertEqual(seen.count, 2)
        // Really deleting one file still syncs.
        try FileManager.default.removeItem(at: box.root().appendingPathComponent("b.txt"))
        var scan = box.scanFull()
        XCTAssertEqual(FolderSync.deletes(seen: seen, scan: scan) { box.exists($0) }.map(\.path), ["b.txt"])
        // Every file gone at once (a lost drive, a failed read): nothing is deleted on the phone.
        try FileManager.default.removeItem(at: box.root().appendingPathComponent("a.txt"))
        scan = box.scanFull()
        XCTAssertTrue(FolderSync.deletes(seen: seen, scan: scan) { box.exists($0) }.isEmpty)
        XCTAssertTrue(FolderSync.heldBack(seen: seen, scan: scan))
        // The folder itself missing: the scan is incomplete.
        let rootURL = box.root()
        try FileManager.default.removeItem(at: rootURL)
        scan = box.scanFull()
        XCTAssertFalse(scan.complete)
        XCTAssertTrue(FolderSync.deletes(seen: seen, scan: scan) { box.exists($0) }.isEmpty)
    }

    func testPhoneFolderChangeStartsWithNoAgreedVersions() {
        let (box, base) = tempBox()
        write(box, "a.txt", "v1")
        box.peerRoot = "phoneFolderOne"
        box.agree("a.txt", sha("v1"))
        box.saveBase()
        // Same phone folder after a restart: the agreed version is remembered.
        let again = SharedBox(root: base.appendingPathComponent("Shared", isDirectory: true),
                              support: base.appendingPathComponent("Support", isDirectory: true))
        again.peerRoot = "phoneFolderOne"
        XCTAssertEqual(again.baseOf("a.txt"), sha("v1"))
        // The phone picked another folder that also has a.txt: nothing is overwritten.
        let body = StageFive.encodeIndex([StageFive.Entry(path: "a.txt", size: 5, mtime: 1, sha: sha("other"), deleted: false)])
        let plan = again.applyIndex(body, peer: "phoneFolderTwo")
        XCTAssertNil(again.baseOf("a.txt"))
        XCTAssertEqual(plan.wants, ["a.txt"])
        XCTAssertNil(arrive(again, "a.txt", "other", base: again.baseOf("a.txt")).0)
        XCTAssertEqual(contents(again), ["other", "v1"])
    }

    func testDeletedHereIsSentAgainNotDownloaded() {
        let (box, _) = tempBox()
        write(box, "keep.txt", "k")
        box.peerRoot = ""
        box.agree("gone.txt", sha("g"))
        let body = StageFive.encodeIndex([
            StageFive.Entry(path: "gone.txt", size: 1, mtime: 1, sha: sha("g"), deleted: false),
            StageFive.Entry(path: "keep.txt", size: 1, mtime: 1, sha: sha("k"), deleted: false),
        ])
        let plan = box.applyIndex(body, peer: "")
        XCTAssertTrue(plan.wants.isEmpty)
        XCTAssertEqual(plan.deletes.map(\.path), ["gone.txt"])
        XCTAssertEqual(box.baseOf("keep.txt"), sha("k"))
    }

    func testDeleteFromPhoneKeepsAChangedFile() {
        let (box, _) = tempBox()
        write(box, "a.txt", "changed")
        XCTAssertFalse(box.remove(path: "a.txt", sha: sha("old")))
        XCTAssertEqual(text(box, "a.txt"), "changed")
        XCTAssertTrue(box.remove(path: "a.txt", sha: sha("changed")))
    }

    func testTooBigFileIsSkipped() {
        let (box, _) = tempBox()
        let body = StageFive.encodeIndex([StageFive.Entry(path: "huge.iso", size: Int64(Transfers.maxBytes) + 1, mtime: 1, sha: "ab", deleted: false)])
        let plan = box.applyIndex(body, peer: "")
        XCTAssertTrue(plan.tooBig)
        XCTAssertTrue(plan.wants.isEmpty)
    }

    func testUnfinishedFilesAreCleanedUp() throws {
        let (box, base) = tempBox()
        let raw = Data("half".utf8)
        XCTAssertNil(box.part(path: "a.txt", offset: 0, size: 8, mtime: 1, sha: sha("halfhalf"), data: raw.base64EncodedString()))
        let incoming = box.root().appendingPathComponent(".incoming")
        XCTAssertEqual(try FileManager.default.contentsOfDirectory(atPath: incoming.path).count, 1)
        box.dropPartials()
        XCTAssertEqual(try FileManager.default.contentsOfDirectory(atPath: incoming.path).count, 0)
        // A leftover from a crash is removed when the app starts.
        try Data("x".utf8).write(to: incoming.appendingPathComponent("left"))
        _ = SharedBox(root: base.appendingPathComponent("Shared", isDirectory: true),
                      support: base.appendingPathComponent("Support", isDirectory: true))
        XCTAssertEqual(try FileManager.default.contentsOfDirectory(atPath: incoming.path).count, 0)
        XCTAssertTrue(names(box).isEmpty)
    }
}
