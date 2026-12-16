import Foundation
import Network
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// 1.3.4 low items on the Mac: L1 "Paired with" only for a new phone, L3 Shared folder redraw stamp,
/// L5 plain words on the menu-bar pills, L6 Reset clears the forgotten-phone list.
@MainActor
final class LowRoundTests: XCTestCase {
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

    private func count(_ model: LinkModel, _ line: String) -> Int {
        model.lines.filter { $0 == line }.count
    }

    // MARK: L1

    func testFirstPairingSaysPairedWithAndAReconnectSaysConnectedAgain() {
        let model = quietModel()
        model.openPairing()
        let first = arrive(model, "10.0.7.1")
        hello(model, first, ["name": "Pixel", "proof": pairingProof(pin: model.pin, fingerprint: model.fingerprint)])
        XCTAssertEqual(model.book.devices.count, 1, "the PIN paired the phone")
        XCTAssertEqual(model.liveID, first.1)
        XCTAssertEqual(count(model, "Paired with Pixel"), 1, "a real first pairing is logged as Paired with")
        XCTAssertEqual(count(model, "Pixel connected again"), 0)

        // A saved phone that drops and comes back with its token: a reconnect, not a new pairing.
        // The issued token cannot be read back, so this phone is saved with a known token.
        let back = quietModel()
        let tablet = back.book.remember(name: "Tablet", token: "tablet-token-000009", now: 1)
        back.saveBook()
        for round in 1...2 {
            let link = arrive(back, "10.0.7.2")
            hello(back, link, ["token": "tablet-token-000009", "name": "Tablet"])
            XCTAssertEqual(back.liveDeviceId, tablet.id, "round \(round): the saved token reconnects")
            back.live?.cancel()
            back.live = nil
            back.liveID = UUID()
            back.phase = .listening
        }
        XCTAssertEqual(count(back, "Paired with Tablet"), 0, "a reconnect does not say Paired with")
        XCTAssertTrue(back.lines.contains("Tablet connected again"))
    }

    // MARK: L3

    func testSharedFolderPageRedrawsWhenTheLinkPhaseChanges() {
        let model = quietModel()
        model.phase = .listening
        let before = sharedStamp(model.fileArea, model.session)
        model.phase = .paired("Pixel")
        let after = sharedStamp(model.fileArea, model.session)
        XCTAssertNotEqual(before, after, "the Shared folder page must redraw when the phone connects or drops")
        model.fileArea.folderPaused = !model.fileArea.folderPaused
        XCTAssertNotEqual(after, sharedStamp(model.fileArea, model.session), "folder changes still redraw")
    }

    // MARK: L5

    func testMenuPillsSayPlainWordsWhenNoPhoneIsConnected() {
        XCTAssertEqual(MenuPanelCopy.battery(""), "No phone battery")
        XCTAssertEqual(MenuPanelCopy.signal(""), "No signal")
        XCTAssertEqual(MenuPanelCopy.signal("Signal —"), "No signal")
        XCTAssertFalse(MenuPanelCopy.battery("").contains("—"))
        XCTAssertFalse(MenuPanelCopy.signal("Signal —").contains("—"))
        XCTAssertEqual(MenuPanelCopy.battery("Phone battery 80%"), "Phone battery 80%")
        XCTAssertEqual(MenuPanelCopy.signal("Signal 3 of 4"), "Signal 3 of 4")
    }

    // MARK: L6

    func testResetBridgeLinkAlsoClearsTheForgottenPhonesList() {
        let model = quietModel()
        let pixel = model.book.remember(name: "Pixel", token: "pixel-token-000008", now: 1)
        model.saveBook()
        model.forgetSaved(pixel.id)
        XCTAssertEqual(model.forgottenHashes.count, 1)
        XCTAssertEqual(UserDefaults.standard.stringArray(forKey: "forgottenPhones")?.count, 1)
        model.resetBridgeLink()
        XCTAssertTrue(model.forgottenHashes.isEmpty, "a reset forgets which phones were removed")
        XCTAssertNil(UserDefaults.standard.stringArray(forKey: "forgottenPhones"))
        XCTAssertTrue(model.book.devices.isEmpty)
    }
}
