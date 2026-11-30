import Combine
import XCTest
@testable import BridgeLinkCore

final class Round15Tests: XCTestCase {
    func testLockKeepsTrackpadChoice() {
        let saved = WakeTrack(savedOn: true, live: true)
        let locked = saved.paused()
        XCTAssertTrue(locked.savedOn)
        XCTAssertFalse(locked.live)
        let awake = locked.resumed()
        XCTAssertTrue(awake.savedOn)
        XCTAssertTrue(awake.live)
    }

    func testRetryBackoffGrowsForNonBusyErrors() {
        var failures = 0
        var port = 0
        let errno: Int32 = 61
        var delays: [Double] = []
        for _ in 0..<6 {
            let step = ListenRetry.failed(portAttempt: port, failures: failures, errno: errno)
            port = step.portAttempt
            failures = step.failures
            delays.append(step.delay)
            XCTAssertNotEqual(step.lastError, ListenPlan.addressInUse)
        }
        XCTAssertEqual(delays, [1, 2, 4, 8, 15, 15])
        XCTAssertEqual(port, 0)
        let busy = ListenPlan.port(saved: 8787, attempt: 3, lastError: 1)
        XCTAssertEqual(busy, 8787)
    }

    func testMirrorLiveOnlyAfterFirstFrame() {
        let live = MirrorLive()
        live.mirrorOn(nowMs: 0)
        XCTAssertEqual(live.line, MirrorLive.starting)
        XCTAssertNotEqual(live.line, MirrorLive.live)
        live.frame(nowMs: 50)
        XCTAssertEqual(live.line, MirrorLive.live)
    }

    func testMirrorShowsErrorWhenNoFrame() {
        let live = MirrorLive()
        live.mirrorOn(nowMs: 0)
        live.tick(nowMs: 5_000)
        XCTAssertEqual(live.line, MirrorLive.waiting)
        live.failedDecode()
        XCTAssertEqual(live.line, MirrorLive.failed)
        live.stoppedSharing()
        XCTAssertEqual(live.line, MirrorLive.stopped)
    }

    func testMirrorAsksForKeyframeThenWaits() {
        let live = MirrorLive()
        live.mirrorOn(nowMs: 0)
        live.tick(nowMs: 2_000)
        XCTAssertTrue(live.askKey)
        live.tick(nowMs: 3_000)
        XCTAssertFalse(live.askKey)
        live.tick(nowMs: 7_000)
        XCTAssertTrue(live.askKey)
    }

    func testPhotosPaneUsesPhotoPick() {
        let grid = PhotoGridModel()
        grid.toggle("1")
        XCTAssertEqual(grid.selected, ["1"])
        XCTAssertEqual(grid.selectLabel(), PhotoPick.selectLabel(1))
        grid.selectOrClear(["1", "2"])
        XCTAssertTrue(grid.selected.isEmpty)
        XCTAssertEqual(grid.saveTitle(), PhotoPick.saveTitle(0))
        XCTAssertEqual(grid.visibleCount(40), 30)
        grid.loadMore(total: 40)
        XCTAssertEqual(grid.visibleCount(40), 40)
    }

    func testAutoStopStopsMirrorThroughRealTimer() {
        let clock = AutoScheduler(idleMin: 10)
        clock.mirror = AutoFeature(name: "Mirror", running: true, startedMs: 1, lastUsedMs: 1)
        clock.tick(nowMs: 1 + 10 * 60_000)
        XCTAssertTrue(clock.stopped.contains("Mirror"))
        XCTAssertFalse(clock.mirror.running)
    }

    func testAutoStopStopsCameraThroughRealTimer() {
        let clock = AutoScheduler(idleMin: 10)
        clock.camera = AutoFeature(name: "Camera", running: true, startedMs: 1, lastUsedMs: 1)
        clock.tick(nowMs: 1 + 10 * 60_000)
        XCTAssertTrue(clock.stopped.contains("Camera"))
    }

    func testTrackpadPausesAfterIdleThroughTimer() {
        let clock = AutoScheduler(idleMin: 10)
        clock.trackpad = AutoFeature(name: "Trackpad", running: true, startedMs: 1, lastUsedMs: 1)
        clock.tick(nowMs: 1 + 10 * 60_000)
        XCTAssertTrue(clock.stopped.contains("Trackpad"))
        XCTAssertFalse(clock.trackpad.running)
        let held = WakeTrack(savedOn: true, live: true).paused()
        XCTAssertTrue(held.savedOn)
        XCTAssertFalse(held.live)
    }

    func testTrackpadAskShowsAllowBanner() {
        let banner = TrackpadBanner(ask: true, saved: false)
        XCTAssertEqual(banner.text, TrackpadAsk.banner)
        XCTAssertTrue(TrackpadAsk.shows(true))
    }

    func testAllowTurnsTrackpadOnAndSaves() {
        let banner = TrackpadBanner(ask: true, saved: false).allow()
        XCTAssertFalse(banner.ask)
        XCTAssertTrue(banner.saved)
    }

    func testDevicesShowsConnectedNow() {
        XCTAssertEqual(
            DeviceLine.status(phasePaired: true, liveId: "a", deviceId: "a", lastSeenMs: 1, nowMs: 2),
            DeviceLine.connected
        )
        XCTAssertTrue(DeviceLine.status(phasePaired: false, liveId: "a", deviceId: "a", lastSeenMs: 9, nowMs: 10).hasPrefix("Last seen"))
    }

    func testShortcutsMapToPages() {
        XCTAssertEqual(ShortcutMap.page("1"), "home")
        XCTAssertEqual(ShortcutMap.page("9"), "photos")
        XCTAssertNil(ShortcutMap.page("0"))
    }

    func testTransferProgressUpdates() {
        let pace = TransferPace.from(line: "Sending notes.pdf — 40%")
        XCTAssertEqual(pace?.percent, 40)
        XCTAssertEqual(pace?.done, false)
        XCTAssertEqual(TransferPace.from(line: "Sending notes.pdf — 100%")?.done, true)
    }

    func testEmptyStatesHaveText() {
        for page in ["photos", "messages", "files", "notifications", "clipboard"] {
            XCTAssertFalse(EmptyCopy.line(page, empty: true, failedPage: false).isEmpty)
        }
        XCTAssertEqual(EmptyCopy.line("photos", empty: true, failedPage: true), EmptyCopy.failed)
    }

    func testInboxPublishesAtMostTenPerSecond() {
        let board = InboxBoard()
        var ticks = 0
        let bag = board.objectWillChange.sink { ticks += 1 }
        for i in 0..<5_000 {
            let item = StageFive.Sms(id: "\(i)", address: "1", body: "m", incoming: true, sim: 0, at: Int64(i))
            board.accept(item, nowMs: Int64(i) * 2)
        }
        XCTAssertLessThanOrEqual(board.publishes, 100)
        XCTAssertLessThanOrEqual(board.pace.published, 100)
        XCTAssertLessThanOrEqual(ticks, 100)
        XCTAssertEqual(board.pace.hangsOver250ms, 0)
        XCTAssertEqual(board.snapshot().count, StageFive.smsCap)
        XCTAssertGreaterThan(board.publishes, 1)
        withExtendedLifetime(bag) {}
    }

    func testMirrorEndToEndFakeChannel() throws {
        let url = Bundle.module.url(forResource: "tiny", withExtension: "h264", subdirectory: "Fixtures")
            ?? Bundle.module.url(forResource: "tiny", withExtension: "h264")
        let bytes = try Data(contentsOf: try XCTUnwrap(url))
        XCTAssertLessThan(bytes.count, 200_000)
        let nals = StageSix.splitNals(bytes)
        XCTAssertFalse(nals.isEmpty)
        var packs: [Data] = []
        for nal in nals {
            let type = Int(nal[nal.startIndex] & 0x1f)
            if type == 6 || type == 9 { continue }
            var annex = Data([0, 0, 0, 1])
            annex.append(nal)
            let flags = (type == 7 || type == 8) ? 2 : (type == 5 ? 1 : 0)
            let packed = try XCTUnwrap(StageSix.pack(stream: 1, flags: flags, part: 0, parts: 1, data: annex))
            packs.append(packed)
        }
        XCTAssertFalse(packs.isEmpty)
        let live = MirrorLive()
        live.mirrorOn(nowMs: 0)
        XCTAssertNotEqual(live.line, MirrorLive.live)
        let pump = PicturePump()
        let exp = expectation(description: "decoded")
        exp.assertForOverFulfill = false
        pump.video.onImage = { image in
            live.frame(nowMs: 1_000)
            if image.width > 0 { exp.fulfill() }
        }
        pump.submit(packs)
        wait(for: [exp], timeout: 5)
        XCTAssertEqual(live.line, MirrorLive.live)
        XCTAssertGreaterThan(pump.video.stats().decoded, 0)
    }
}
