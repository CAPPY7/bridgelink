import Foundation
import Network
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// 1.3.3 security round: pairing mode, the waiting list, the match code, banners and the folder sink.
/// Hellos go through the real LinkModel.handle switch, like frames from a phone.
@MainActor
final class SecurityRoundTests: XCTestCase {
    private var savedDevices: Any?
    private var alerts: [MacAlert] = []

    override func setUp() {
        super.setUp()
        savedDevices = UserDefaults.standard.object(forKey: "devices")
        alerts = []
        DiagRing.reset()
        // Shared Folder is hidden in the app for now (round feedback2). These tests still check its rules.
        SharedFolderGate.on = true
    }

    override func tearDown() {
        SharedFolderGate.on = false
        UserDefaults.standard.removeObject(forKey: "forgottenPhones")
        if let savedDevices {
            UserDefaults.standard.set(savedDevices, forKey: "devices")
        } else {
            UserDefaults.standard.removeObject(forKey: "devices")
        }
        super.tearDown()
    }

    private func quietModel() -> LinkModel {
        setenv("BRIDGELINK_SHOTS", "1", 1)
        let model = LinkModel()
        model.pointerExplained = true
        model.book = DeviceBook()
        model.alertSink = { [weak self] alert in self?.alerts.append(alert) }
        return model
    }

    private func conn(_ host: String) -> NWConnection {
        NWConnection(host: NWEndpoint.Host(host), port: 9, using: .tcp)
    }

    private func now() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

    /// A new waiting connection, exactly as accept() files it.
    private func arrive(_ model: LinkModel, _ host: String) -> (NWConnection, UUID) {
        let connection = conn(host)
        guard let id = model.admitPending(connection, ip: host, now: now()) else {
            XCTFail("connection from \(host) was refused")
            return (connection, UUID())
        }
        return (connection, id)
    }

    private func hello(_ model: LinkModel, _ link: (NWConnection, UUID), _ payload: [String: String]) {
        var body = payload
        body["name"] = body["name"] ?? "Pixel"
        model.handle(EnvelopeCodec.json(type: "hello", from: "android", payload: body), connection: link.0, id: link.1, pending: true)
    }

    private func frame(_ model: LinkModel, _ link: (NWConnection, UUID), _ type: String, _ payload: [String: String]) {
        model.handle(EnvelopeCodec.json(type: type, from: "android", payload: payload), connection: link.0, id: link.1, pending: true)
    }

    // MARK: pure rules

    func testPairWindowOpensForTwoMinutesOnly() {
        var window = PairWindow()
        XCTAssertFalse(window.isOpen(now: 1_000), "pairing starts closed")
        window.open(now: 1_000)
        XCTAssertTrue(window.isOpen(now: 1_000 + 119_000))
        XCTAssertEqual(window.secondsLeft(now: 1_000 + 60_500), 60)
        XCTAssertFalse(window.isOpen(now: 1_000 + 120_000))
        window.open(now: 5_000)
        window.close()
        XCTAssertFalse(window.isOpen(now: 5_001))
        XCTAssertEqual(window.secondsLeft(now: 5_001), 0)
    }

    func testHelloRouteOrder() {
        XCTAssertEqual(HelloRoute.decide(tokenMatched: true, hasToken: true, hasProof: false, hasCommit: false, pairingOpen: false, sasBusy: false), .token)
        XCTAssertEqual(HelloRoute.decide(tokenMatched: false, hasToken: true, hasProof: false, hasCommit: false, pairingOpen: false, sasBusy: false), .closed)
        XCTAssertEqual(HelloRoute.decide(tokenMatched: false, hasToken: false, hasProof: true, hasCommit: false, pairingOpen: false, sasBusy: false), .closed)
        XCTAssertEqual(HelloRoute.decide(tokenMatched: false, hasToken: false, hasProof: false, hasCommit: true, pairingOpen: false, sasBusy: false), .closed)
        XCTAssertEqual(HelloRoute.decide(tokenMatched: false, hasToken: true, hasProof: false, hasCommit: false, pairingOpen: true, sasBusy: false), .badToken)
        XCTAssertEqual(HelloRoute.decide(tokenMatched: false, hasToken: false, hasProof: false, hasCommit: true, pairingOpen: true, sasBusy: true), .sasBusy)
        XCTAssertEqual(HelloRoute.decide(tokenMatched: false, hasToken: false, hasProof: false, hasCommit: true, pairingOpen: true, sasBusy: false), .sasStart)
        XCTAssertEqual(HelloRoute.decide(tokenMatched: false, hasToken: false, hasProof: true, hasCommit: false, pairingOpen: true, sasBusy: false), .pinProof)
    }

    func testPendingGateCapsPerAddressAndBlocksOnce() {
        var gate = PendingGate()
        XCTAssertTrue(gate.admit(ip: "10.0.0.9", openCount: 1, openFromIP: 1, now: 0))
        XCTAssertFalse(gate.admit(ip: "10.0.0.9", openCount: 2, openFromIP: 2, now: 0), "two waiting from one address is the cap")
        XCTAssertFalse(gate.fail(ip: "10.0.0.9", now: 0))
        XCTAssertFalse(gate.fail(ip: "10.0.0.9", now: 1))
        XCTAssertTrue(gate.fail(ip: "10.0.0.9", now: 2), "the third failure starts the block")
        XCTAssertFalse(gate.fail(ip: "10.0.0.9", now: 3), "failures during the block do not start another")
        XCTAssertFalse(gate.admit(ip: "10.0.0.9", openCount: 0, openFromIP: 0, now: 3))
        XCTAssertTrue(gate.admit(ip: "10.0.0.9", openCount: 0, openFromIP: 0, now: 2 + PendingGate.blockMs))
    }

    // MARK: B3 waiting list

    func testValidTokenHelloWorksWithNewerConnectionsOpenAndPairingClosed() {
        let model = quietModel()
        let phone = model.book.remember(name: "Pixel", token: "pixel-token-000001", now: 10)
        let first = arrive(model, "10.0.0.5")
        _ = arrive(model, "10.0.0.6")
        _ = arrive(model, "10.0.0.7")
        XCTAssertFalse(model.pairingIsOpen(), "pairing is off by default")
        hello(model, first, ["token": "pixel-token-000001"])
        XCTAssertEqual(model.liveID, first.1, "the older phone must not be blocked by newer connections")
        XCTAssertEqual(model.liveDeviceId, phone.id)
        XCTAssertFalse(model.pendingSet.contains(first.1.uuidString), "a promoted id leaves the waiting list")
        XCTAssertEqual(model.pendingCount, 2)
        XCTAssertTrue(model.sent.contains("paired"))
    }

    func testPerAddressCapIsTwo() {
        let model = quietModel()
        _ = arrive(model, "10.0.0.8")
        _ = arrive(model, "10.0.0.8")
        XCTAssertNil(model.admitPending(conn("10.0.0.8"), ip: "10.0.0.8", now: now()))
        XCTAssertNotNil(model.admitPending(conn("10.0.0.20"), ip: "10.0.0.20", now: now()))
    }

    func testReconnectsNeverFillTheWaitingList() {
        let model = quietModel()
        _ = model.book.remember(name: "Pixel", token: "pixel-token-000002", now: 10)
        for round in 0 ..< 6 {
            let link = arrive(model, "10.0.1.\(round)")
            hello(model, link, ["token": "pixel-token-000002"])
            XCTAssertEqual(model.liveID, link.1)
            model.finishPending(link.1)
            XCTAssertEqual(model.pendingCount, 0, "round \(round) left an old link on the list")
        }
        XCTAssertNotNil(model.admitPending(conn("10.0.2.1"), ip: "10.0.2.1", now: now()))
    }

    // MARK: B1 + B4 pairing mode

    func testPairingClosedDropsPinMatchCodeAndBadTokenSilently() {
        let model = quietModel()
        let pinTry = arrive(model, "10.0.3.1")
        hello(model, pinTry, ["proof": pairingProof(pin: "123456", fingerprint: model.fingerprint)])
        let sasTry = arrive(model, "10.0.3.2")
        hello(model, sasTry, ["commit": sasCommit("nonce-one")])
        let tokenTry = arrive(model, "10.0.3.3")
        hello(model, tokenTry, ["token": "stolen-token-secret-1"])
        XCTAssertFalse(model.sent.contains("error"), "no reply while pairing is closed")
        XCTAssertFalse(model.sent.contains("sas"), "no match code while pairing is closed")
        XCTAssertFalse(model.sent.contains("paired"))
        XCTAssertNil(model.sasConnectionID)
        XCTAssertEqual(model.pendingCount, 0)
        XCTAssertTrue(model.book.devices.isEmpty)
        XCTAssertTrue(model.lines.contains(PairWords.dropped))
        let log = DiagRing.text()
        XCTAssertTrue(log.contains("hello result=bad_token ip=10.0.3.3"), log)
        XCTAssertFalse(log.contains("stolen-token-secret-1"), "the token is never logged")
    }

    func testPairNewPhoneOpensThenClosesAfterOnePhone() {
        let model = quietModel()
        model.openPairing()
        XCTAssertTrue(model.pairingOpen)
        XCTAssertEqual(model.pin.count, 6)
        let link = arrive(model, "10.0.4.1")
        hello(model, link, ["name": "Friend phone", "proof": pairingProof(pin: model.pin, fingerprint: model.fingerprint)])
        XCTAssertEqual(model.liveID, link.1)
        XCTAssertEqual(model.book.devices.count, 1)
        XCTAssertFalse(model.pairingOpen, "pairing closes after one new phone")
        XCTAssertFalse(model.pairingIsOpen())
        XCTAssertEqual(model.pin, "")
        let device = model.book.devices[0]
        XCTAssertEqual(alerts.first?.category, MacAlert.newPhone)
        XCTAssertEqual(alerts.first?.info[MacAlert.deviceKey], device.id, "Remove this phone names the new phone")
        let second = arrive(model, "10.0.4.2")
        hello(model, second, ["proof": pairingProof(pin: "000000", fingerprint: model.fingerprint)])
        XCTAssertEqual(model.book.devices.count, 1)
    }

    func testPairingClosesAfterTwoMinutesAndOnCancel() {
        let model = quietModel()
        model.openPairing()
        let start = now()
        model.pinTick(now: start + 30_000)
        XCTAssertTrue(model.pairingOpen)
        model.pinTick(now: start + PairWindow.lengthMs + 1_000)
        XCTAssertFalse(model.pairingOpen)
        XCTAssertTrue(model.lines.contains(PairWords.timedOut))

        model.openPairing()
        let oldPin = model.pin
        model.closePairing(PairWords.cancelled)
        XCTAssertFalse(model.pairingOpen)
        let link = arrive(model, "10.0.5.1")
        hello(model, link, ["proof": pairingProof(pin: oldPin, fingerprint: model.fingerprint)])
        XCTAssertTrue(model.book.devices.isEmpty, "the PIN from before Cancel no longer works")
        XCTAssertFalse(model.sent.contains("error"))
    }

    func testRemoveThisPhoneAndForgetAll() {
        let model = quietModel()
        let one = model.book.remember(name: "One", token: "one-token-0000001", now: 1)
        _ = model.book.remember(name: "Two", token: "two-token-0000001", now: 2)
        model.forgetSaved(one.id)
        XCTAssertEqual(model.book.devices.map(\.name), ["Two"])
        model.forgetAllPhones()
        XCTAssertTrue(model.book.devices.isEmpty)
        XCTAssertTrue(model.phoneList.isEmpty)
    }

    // MARK: B2 match code

    func testOneMatchCodeAtATimeAndCodesMatchConfirmsThatConnection() {
        let model = quietModel()
        model.openPairing()
        let phone = arrive(model, "10.0.6.1")
        hello(model, phone, ["name": "Real phone", "commit": sasCommit("phone-nonce-1")])
        XCTAssertEqual(model.sasConnectionID, phone.1)
        let intruder = arrive(model, "10.0.6.2")
        hello(model, intruder, ["name": "Intruder", "commit": sasCommit("other-nonce")])
        XCTAssertEqual(model.sasConnectionID, phone.1, "a second match code must not replace the first")
        XCTAssertFalse(model.pendingSet.contains(intruder.1.uuidString))
        XCTAssertEqual(model.sent.last, "error")

        frame(model, phone, "sas_reveal", ["nonce": "phone-nonce-1"])
        let shown = model.matchCode
        XCTAssertEqual(shown.count, 6)
        _ = arrive(model, "10.0.6.3") // a newer connection: Codes match must not pick it
        model.confirmMatch(shown: shown == "000000" ? "111111" : "000000")
        XCTAssertFalse(model.sasMacConfirmed, "a code that was not on screen does not confirm")
        frame(model, phone, "sas_confirm", ["code": shown])
        XCTAssertTrue(model.book.devices.isEmpty, "the Mac has not confirmed yet")
        model.confirmMatch(shown: shown)
        XCTAssertEqual(model.liveID, phone.1)
        XCTAssertEqual(model.book.devices.map(\.name), ["Real phone"])
        XCTAssertFalse(model.pairingOpen)
    }

    func testAChangedCodeClearsTheMacConfirmation() {
        let model = quietModel()
        model.openPairing()
        let phone = arrive(model, "10.0.7.1")
        hello(model, phone, ["commit": sasCommit("phone-nonce-2")])
        frame(model, phone, "sas_reveal", ["nonce": "phone-nonce-2"])
        model.confirmMatch(shown: model.matchCode)
        XCTAssertTrue(model.sasMacConfirmed)
        // The code changes after the tap. The old tap must not accept the new code.
        model.sasExpected = model.matchCode == "222222" ? "333333" : "222222"
        frame(model, phone, "sas_confirm", ["code": model.sasExpected])
        XCTAssertTrue(model.book.devices.isEmpty)
        XCTAssertNotEqual(model.liveID, phone.1)
    }

    func testNewPhoneIsSavedOnlyWhenItReallyConnects() {
        let model = quietModel()
        _ = model.book.remember(name: "Mine", token: "mine-token-000001", now: 1)
        let mine = arrive(model, "10.0.8.1")
        hello(model, mine, ["token": "mine-token-000001"])
        XCTAssertEqual(model.liveID, mine.1)
        model.openPairing()
        let other = arrive(model, "10.0.8.2")
        hello(model, other, ["name": "Other", "proof": pairingProof(pin: model.pin, fingerprint: model.fingerprint)])
        XCTAssertEqual(model.liveID, mine.1, "the connected phone stays")
        XCTAssertEqual(model.book.devices.map(\.name), ["Mine"], "a phone that never got its token is not saved")
        XCTAssertTrue(alerts.isEmpty)
    }

    // MARK: A6 blocked-address banner

    func testBlockedAddressBannerOncePerBlock() {
        let model = quietModel()
        for _ in 0 ..< 3 {
            let link = arrive(model, "10.0.9.1")
            hello(model, link, ["token": "wrong-token-000001"])
        }
        XCTAssertEqual(alerts.count, 1)
        XCTAssertEqual(alerts.first?.body, PairWords.blocked("10.0.9.1"))
        XCTAssertNil(model.admitPending(conn("10.0.9.1"), ip: "10.0.9.1", now: now()), "the address is blocked")
        let later = now() + PendingGate.blockMs + 1
        model.failFrom(ip: "10.0.9.1", now: later)
        model.failFrom(ip: "10.0.9.1", now: later + 1)
        model.failFrom(ip: "10.0.9.1", now: later + 2)
        XCTAssertEqual(alerts.count, 1, "a phone that keeps retrying does not flood banners")
    }

    // MARK: B7 folder sink

    func testFolderSinkCapsOpenFilesAndRestartsARepeatedId() {
        let flags = FolderFlags()
        flags.update(on: true, paused: false)
        flags.setLinked(true)
        let sink = FolderSink(flags: flags)
        let size = Int(StageFive.folderFileCap) + 10
        func begin(_ id: String) -> Bool {
            let done = expectation(description: id)
            var result = false
            sink.begin(id, "big/\(id).bin", size) { ok in
                result = ok
                done.fulfill()
            }
            wait(for: [done], timeout: 5)
            return result
        }
        XCTAssertTrue(begin("a1"))
        XCTAssertTrue(begin("a2"))
        XCTAssertTrue(begin("a3"))
        XCTAssertTrue(begin("a4"))
        XCTAssertFalse(begin("a5"), "a fifth file at once is refused")
        XCTAssertEqual(sink.openCount(), 4)
        let piece = Data(repeating: 7, count: 100)
        let first = expectation(description: "chunk")
        sink.chunk("a1", 0, piece.base64EncodedString()) { line in
            XCTAssertNil(line)
            first.fulfill()
        }
        wait(for: [first], timeout: 5)
        XCTAssertTrue(begin("a1"), "the same id starts over")
        XCTAssertEqual(sink.openCount(), 4)
        let again = expectation(description: "again")
        sink.chunk("a1", 0, piece.base64EncodedString()) { line in
            XCTAssertNil(line, "offset 0 works again, so the old handle was dropped")
            again.fulfill()
        }
        wait(for: [again], timeout: 5)
        for id in ["a1", "a2", "a3", "a4"] { sink.drop(id) }
    }
}
