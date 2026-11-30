import XCTest
@testable import BridgeLinkCore

final class DeviceFixTests: XCTestCase {
    func testListenPortStaysAfterNonBusyError() {
        XCTAssertEqual(ListenPlan.port(saved: 8787, attempt: 4, lastError: 61), 8787)
        XCTAssertEqual(ListenPlan.port(saved: 8790, attempt: 3, lastError: nil), 8790)
    }

    func testListenPortMovesOnlyOnAddressInUse() {
        XCTAssertEqual(ListenPlan.port(saved: 8787, attempt: 1, lastError: ListenPlan.addressInUse), 8788)
        XCTAssertEqual(ListenPlan.port(saved: 8787, attempt: 2, lastError: ListenPlan.addressInUse), 8789)
        XCTAssertEqual(ListenPlan.port(saved: 8787, attempt: 2, lastError: 1), 8787)
    }

    func testListenRetryHasNoLimit() {
        XCTAssertEqual(ListenPlan.retryDelay(attempt: 1), 1)
        XCTAssertEqual(ListenPlan.retryDelay(attempt: 2), 2)
        XCTAssertEqual(ListenPlan.retryDelay(attempt: 3), 4)
        XCTAssertEqual(ListenPlan.retryDelay(attempt: 4), 8)
        XCTAssertEqual(ListenPlan.retryDelay(attempt: 5), 15)
        XCTAssertEqual(ListenPlan.retryDelay(attempt: 100), 15)
        XCTAssertFalse(ListenPlan.givesUp(attempt: 100))
    }

    func testSavedPortIsReused() {
        XCTAssertEqual(ListenPlan.port(saved: 8791, attempt: 0, lastError: nil), 8791)
        XCTAssertEqual(ListenPlan.port(saved: nil, attempt: 0, lastError: nil), 8787)
    }

    func testApplyOnWhenAlreadyOnIsNotRefused() {
        let decision = RemoteSwitch.apply(current: true, requested: true)
        XCTAssertFalse(decision.refused)
        XCTAssertTrue(decision.newValue)
    }

    func testPhoneStillCannotTurnMacInputOn() {
        let decision = RemoteSwitch.apply(current: false, requested: true)
        XCTAssertTrue(decision.refused)
        XCTAssertFalse(decision.newValue)
    }

    func testTrackpadGateMissingPieces() {
        let off = TrackpadGate.state(macOn: false, trusted: false)
        XCTAssertFalse(off.ready)
        XCTAssertEqual(off.missing, ["mac", "access"])
        let trusted = TrackpadGate.state(macOn: true, trusted: true)
        XCTAssertTrue(trusted.ready)
        XCTAssertTrue(trusted.missing.isEmpty)
    }

    func testPointerRoutesToPerformOnlyWhenMacOnAndTrusted() {
        XCTAssertEqual(TrackpadGate.route(kind: "move", macOn: true, trusted: true), .perform)
        XCTAssertEqual(TrackpadGate.route(kind: "move", macOn: true, trusted: false), .replyState)
        XCTAssertEqual(TrackpadGate.route(kind: "move", macOn: false, trusted: true), .replyState)
    }

    func testCamSetPayloadClamps() {
        XCTAssertEqual(StageSix.zoom(0), 1)
        XCTAssertEqual(StageSix.zoom(12), 8)
        XCTAssertFalse(StageSix.flashOn("front", true))
        XCTAssertTrue(StageSix.flashOn("back", true))
    }

    func testAutoStopIdleMaxNeverAndWarn() {
        XCTAssertEqual(AutoStop.decide(nowMs: 11 * 60_000, startedMs: 0, lastUsedMs: 0, idleMin: 10, maxMin: 60), .keep)
        XCTAssertEqual(AutoStop.decide(nowMs: 1 + 10 * 60_000, startedMs: 1, lastUsedMs: 1, idleMin: 10, maxMin: 0), .stopIdle)
        XCTAssertEqual(AutoStop.decide(nowMs: 1 + 60 * 60_000, startedMs: 1, lastUsedMs: 60 * 60_000, idleMin: 0, maxMin: 60), .stopMax)
        XCTAssertEqual(AutoStop.decide(nowMs: 50 * 60_000, startedMs: 1, lastUsedMs: 50 * 60_000, idleMin: 0, maxMin: 0), .keep)
        let warnAt: Int64 = 1 + 9 * 60_000
        XCTAssertEqual(AutoStop.decide(nowMs: warnAt, startedMs: 1, lastUsedMs: 1, idleMin: 10, maxMin: 0), .warn)
    }

    func testPhotoSelectAllAndClear() {
        let ids = ["1", "2", "3"]
        let all = PhotoPick.selectAll(ids, [])
        XCTAssertEqual(all, Set(ids))
        XCTAssertTrue(PhotoPick.selectAll(ids, all).isEmpty)
        XCTAssertEqual(PhotoPick.saveTitle(3), "Save 3 to Downloads")
    }

    func testSaveButtonTitleCounts() {
        XCTAssertEqual(PhotoPick.saveTitle(0), "Save 0 to Downloads")
        XCTAssertEqual(PhotoPick.selectLabel(0), "Select all")
        XCTAssertEqual(PhotoPick.selectLabel(2), "Clear selection")
    }

    func testPortTextHasNoComma() {
        XCTAssertEqual(DeviceLabels.thisMac(host: "10.0.0.2", port: 8787), "This Mac: 10.0.0.2 · port 8787")
        XCTAssertFalse(DeviceLabels.thisMac(host: "h", port: 18787).contains(","))
    }

    func testTrackpadPausesAfterIdleThroughTimer() {
        let clock = AutoScheduler(idleMin: 10)
        clock.trackpad = AutoFeature(name: "Trackpad", running: true, startedMs: 1, lastUsedMs: 1)
        clock.tick(nowMs: 1 + 10 * 60_000)
        XCTAssertEqual(clock.stopped, ["Trackpad"])
        XCTAssertFalse(clock.trackpad.running)
    }

    func testMirrorStripsSetsFromSample() {
        var annex = Data([0, 0, 0, 1, 0x67, 0x42])
        annex.append(contentsOf: [0, 0, 0, 1, 0x68, 0xce])
        annex.append(contentsOf: [0, 0, 0, 1, 0x65, 0x11, 0x22])
        let decoder = H264Decoder()
        let sample = decoder.absorbSets(annexB: annex)
        XCTAssertFalse(sample.isEmpty)
        XCTAssertFalse(sample.contains(UInt8(0x67)))
        XCTAssertTrue(sample.contains(UInt8(0x65)))
    }
}
