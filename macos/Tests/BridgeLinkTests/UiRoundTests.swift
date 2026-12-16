import Foundation
import Network
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// 1.3.4 UI round: the owner's photos (Forget left a stale "Paired phone · Connecting" card, History
/// repeated "Forgot ..." lines, the pairing link showed with an empty pin=) and the same kind of bugs
/// elsewhere. Everything goes through the real LinkModel, like the buttons do.
@MainActor
final class UiRoundTests: XCTestCase {
    private var savedDevices: Any?
    private var savedForgotten: Any?

    override func setUp() {
        super.setUp()
        savedDevices = UserDefaults.standard.object(forKey: "devices")
        savedForgotten = UserDefaults.standard.object(forKey: "forgottenPhones")
        UserDefaults.standard.removeObject(forKey: "forgottenPhones")
        DiagRing.reset()
    }

    override func tearDown() {
        if let savedDevices {
            UserDefaults.standard.set(savedDevices, forKey: "devices")
        } else {
            UserDefaults.standard.removeObject(forKey: "devices")
        }
        if let savedForgotten {
            UserDefaults.standard.set(savedForgotten, forKey: "forgottenPhones")
        } else {
            UserDefaults.standard.removeObject(forKey: "forgottenPhones")
        }
        super.tearDown()
    }

    private func quietModel() -> LinkModel {
        setenv("BRIDGELINK_SHOTS", "1", 1)
        let model = LinkModel()
        model.pointerExplained = true
        model.book = DeviceBook()
        model.forgottenHashes = []
        model.alertSink = { _ in }
        model.publishPairs()
        return model
    }

    private func conn(_ host: String) -> NWConnection {
        NWConnection(host: NWEndpoint.Host(host), port: 9, using: .tcp)
    }

    private func now() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }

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

    /// A phone on the link, as promote() leaves it.
    private func linkPhone(_ model: LinkModel, name: String, token: String) -> PairedDevice {
        let device = model.book.remember(name: name, token: token, now: 1)
        model.saveBook()
        let link = arrive(model, "10.0.9.\(model.book.devices.count)")
        hello(model, link, ["token": token, "name": name])
        XCTAssertEqual(model.liveDeviceId, device.id)
        return device
    }

    private func count(_ model: LinkModel, _ line: String) -> Int {
        model.lines.filter { $0 == line }.count
    }

    // MARK: photo bug 1: the card after Forget

    func testForgetAllPhonesShowsNotPairedAndHidesForget() {
        let model = quietModel()
        _ = linkPhone(model, name: "Pixel", token: "pixel-token-000001")
        _ = model.book.remember(name: "Tablet", token: "tablet-token-00001", now: 2)
        model.saveBook()
        var face = model.devicesFace(battery: "80%")
        XCTAssertEqual(face.state, .connected)
        XCTAssertTrue(face.showForget)
        model.forgetAllPhones()
        face = model.devicesFace(battery: "")
        XCTAssertEqual(face.state, .noPhone)
        XCTAssertEqual(face.title, "No phone paired")
        XCTAssertEqual(face.tag, "Not paired")
        XCTAssertFalse(face.showForget, "nothing to forget, so no Forget phone button")
        XCTAssertFalse(face.showRename, "nothing to rename")
        XCTAssertFalse(face.showRing)
        XCTAssertNotEqual(face.tag, "Connecting")
        XCTAssertTrue(model.phoneList.isEmpty)
        XCTAssertEqual(model.liveDeviceId, "")
        XCTAssertEqual(model.phoneBattery, "", "the old battery does not stay after the phone is gone")
    }

    func testForgetPhoneShowsNotPairedWhenItWasTheLastOne() {
        let model = quietModel()
        let pixel = linkPhone(model, name: "Pixel", token: "pixel-token-000002")
        model.forgetSaved(pixel.id)
        let face = model.devicesFace(battery: "")
        XCTAssertEqual(face.state, .noPhone)
        XCTAssertFalse(face.showForget)
        XCTAssertEqual(model.lines.first, "Forgot Pixel. No phones are paired now. Press Pair new phone to add one.")
        XCTAssertFalse(model.lines.first?.contains("Other paired phones stay linked") ?? true)
    }

    func testAPairedPhoneThatIsAwaySaysWaitingNotConnecting() {
        let model = quietModel()
        let pixel = model.book.remember(name: "Pixel", token: "pixel-token-000003", now: 1)
        model.saveBook()
        model.phase = .listening
        let face = model.devicesFace(battery: "")
        XCTAssertEqual(face.state, .waiting)
        XCTAssertEqual(face.title, "Pixel")
        XCTAssertEqual(face.tag, "Waiting for phone")
        XCTAssertEqual(face.targetId, pixel.id, "Forget phone acts on the only saved phone, even after a Mac restart")
        XCTAssertEqual(face.battery, "Not connected")
        XCTAssertEqual(MacLinkFace.label(MacLinkFace.look(.listening, paired: 0)), "Not paired")
        XCTAssertEqual(MacLinkFace.label(MacLinkFace.look(.listening, paired: 1)), "Connecting")
        XCTAssertEqual(MacLinkFace.label(MacLinkFace.look(.paired("Pixel"), paired: 0)), "Connected")
        XCTAssertEqual(MacLinkFace.explain(.listening, host: "h", port: 1, paired: 0), MacLinkFace.notPairedLine)
    }

    func testDevicesPageRedrawsWhenThePhoneDropsOrTheBatteryChanges() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        let up = deviceStamp(model.session, model.settings)
        model.phase = .listening
        let down = deviceStamp(model.session, model.settings)
        XCTAssertNotEqual(up, down, "a dropped link must redraw the Devices page")
        model.phase = .paired("Pixel")
        let before = deviceStamp(model.session, model.settings)
        model.phoneBattery = "Phone battery 41%"
        XCTAssertNotEqual(before, deviceStamp(model.session, model.settings))
    }

    // MARK: photo bug 2: repeated History lines

    func testForgetTwiceLogsOnce() {
        let model = quietModel()
        _ = linkPhone(model, name: "Pixel", token: "pixel-token-000004")
        model.forget()
        let line = "Forgot Pixel. No phones are paired now. Press Pair new phone to add one."
        XCTAssertEqual(model.lines.first, line)
        let rows = model.lines.count
        for _ in 0..<9 { model.forget() }
        XCTAssertEqual(model.lines.count, rows, "pressing Forget with nothing to forget adds nothing")
        XCTAssertEqual(model.sent.filter { $0 == "forget" }.count, 1, "the phone is told once")
    }

    func testForgetAllTwiceLogsOnce() {
        let model = quietModel()
        _ = model.book.remember(name: "Pixel", token: "pixel-token-000005", now: 1)
        model.saveBook()
        model.forgetAllPhones()
        let rows = model.lines.count
        model.forgetAllPhones()
        model.forgetAllPhones()
        XCTAssertEqual(model.lines.count, rows)
        XCTAssertEqual(model.lines.first, ForgetWords.all)
    }

    func testTheSameLineTwiceInARowIsOneHistoryRow() {
        let model = quietModel()
        let line = "UI round line " + UUID().uuidString
        model.note(line)
        model.note(line)
        XCTAssertEqual(count(model, line), 1)
        model.note("Something else " + UUID().uuidString)
        model.note(line)
        XCTAssertEqual(count(model, line), 2, "a repeat after another line is a new event")
    }

    func testForgetWordsCountWhatIsLeft() {
        XCTAssertEqual(ForgetWords.one(name: "Pixel", left: 0), "Forgot Pixel. No phones are paired now. Press Pair new phone to add one.")
        XCTAssertEqual(ForgetWords.one(name: "Pixel", left: 1), "Forgot Pixel. 1 other paired phone stays linked.")
        XCTAssertEqual(ForgetWords.one(name: "", left: 3), "Forgot the phone. 3 other paired phones stay linked.")
    }

    // MARK: photo bug 3: the pairing link while pairing is closed

    func testPairingLinkShowsOnlyWhilePairingIsOpen() {
        let model = quietModel()
        model.closePairing(PairWords.cancelled)
        XCTAssertNil(DeviceHelp.pairingLink(open: model.pairingOpen, pin: model.pin, text: pairingText(model)))
        XCTAssertNil(DeviceHelp.pairingLink(open: true, pin: "", text: "bridgelink://pair?v=1&pin="), "never with an empty pin")
        model.openPairing()
        let shown = DeviceHelp.pairingLink(open: model.pairingOpen, pin: model.pin, text: pairingText(model))
        XCTAssertNotNil(shown)
        XCTAssertTrue(shown?.contains("pin=\(model.pin)") ?? false)
        XCTAssertFalse(model.pin.isEmpty)
        model.closePairing(PairWords.cancelled)
        XCTAssertNil(DeviceHelp.pairingLink(open: model.pairingOpen, pin: model.pin, text: pairingText(model)))
        XCTAssertTrue(DeviceHelp.keyChanged.contains("Pair new phone"))
        XCTAssertFalse(DeviceHelp.keyChanged.contains("scan the QR again"))
    }

    // MARK: photo bug 4: the window fits the screen

    func testSavedWindowSizeFitsALaptopScreen() {
        let fitted = WindowMemory.fit(CGSize(width: 1900, height: 1200), into: CGSize(width: 1470, height: 920))
        XCTAssertEqual(fitted.width, 1430)
        XCTAssertEqual(fitted.height, 880)
        let small = WindowMemory.fit(CGSize(width: 980, height: 680), into: CGSize(width: 1470, height: 920))
        XCTAssertEqual(small, CGSize(width: 980, height: 680))
        XCTAssertGreaterThanOrEqual(WindowMemory.fit(CGSize(width: 2000, height: 2000), into: CGSize(width: 600, height: 400)).width, Theme.windowMinW)
    }

    // MARK: same kind of bugs elsewhere

    func testButtonsThatNeedAPhoneDoNotPretendToWork() {
        let model = quietModel()
        model.phase = .listening
        model.draft = "hello"
        model.sendDraft()
        XCTAssertFalse(model.sent.contains("text"))
        XCTAssertEqual(model.draft, "hello", "the note is kept so it can be sent later")
        XCTAssertNotEqual(model.lines.first, "Sent")
        model.startCamera()
        XCTAssertFalse(model.six.camOn, "the camera is not stuck on Asking the phone")
        XCTAssertFalse(model.sent.contains("cam_start"))
        model.startMirror()
        XCTAssertFalse(model.six.mirrorOn)
        XCTAssertFalse(model.sent.contains("mirror_start"))
        model.ring()
        XCTAssertFalse(model.sent.contains("ring"))
        XCTAssertNotEqual(model.lines.first, "Ringing the phone")
    }

    func testPhoneFactsClearWhenTheLinkDrops() {
        let model = quietModel()
        model.phase = .paired("Pixel")
        model.phoneBattery = "Phone battery 80%"
        model.phoneSignal = "Signal 3/4"
        model.six.camOn = true
        model.six.mirrorOn = true
        model.loads.begin("photos")
        model.loads.begin("messages")
        model.phase = .listening
        XCTAssertFalse(model.loads.loading("photos"), "photos do not spin forever after the phone drops")
        XCTAssertFalse(model.loads.loading("messages"))
        XCTAssertEqual(model.phoneBattery, "")
        XCTAssertEqual(model.phoneSignal, "Signal —")
        XCTAssertFalse(model.six.camOn)
        XCTAssertFalse(model.six.mirrorOn)
    }

    func testAForgottenPhoneIsToldOnceInsteadOfRetryingForever() {
        let model = quietModel()
        let pixel = model.book.remember(name: "Pixel", token: "pixel-token-000006", now: 1)
        model.saveBook()
        model.forgetSaved(pixel.id)
        XCTAssertFalse(model.pairingOpen)
        for round in 1...4 {
            let link = arrive(model, "10.0.8.1")
            hello(model, link, ["token": "pixel-token-000006"])
            XCTAssertEqual(model.sent.last, "error", "round \(round): the forgotten phone hears bad_token")
        }
        XCTAssertFalse(model.pendingGate.blocked(ip: "10.0.8.1", now: now()), "a forgotten phone is not treated as an attack")
        XCTAssertEqual(model.pendingCount, 0)
        let before = model.sent.count
        let stranger = arrive(model, "10.0.8.2")
        hello(model, stranger, ["token": "never-paired-token-01"])
        XCTAssertEqual(model.sent.count, before, "a stranger still gets no reply while pairing is closed")
        XCTAssertFalse(DiagRing.text().contains("pixel-token-000006"), "the token is never logged")
    }

    func testRenameNeedsANameAndRenamesTheShownPhone() {
        let model = quietModel()
        let pixel = model.book.remember(name: "Pixel", token: "pixel-token-000007", now: 1)
        model.saveBook()
        model.renameDraft = "   "
        model.renamePhone(id: pixel.id)
        XCTAssertEqual(model.book.devices.first?.name, "Pixel", "an empty name does not rename to Phone")
        model.renameDraft = "Work phone"
        model.renamePhone(id: pixel.id)
        XCTAssertEqual(model.book.devices.first?.name, "Work phone")
        XCTAssertEqual(model.renameDraft, "")
        XCTAssertEqual(model.devicesFace(battery: "").title, "Work phone")
    }
}
