import Foundation
import Network
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// 1.3.2 audit 2. The phone's "forget" goes through the real LinkModel.handle switch.
@MainActor
final class AuditTwoTests: XCTestCase {
    private let conn = NWConnection(host: "127.0.0.1", port: 9, using: .tcp)
    private var savedDevices: Any?

    override func setUp() {
        super.setUp()
        savedDevices = UserDefaults.standard.object(forKey: "devices")
    }

    override func tearDown() {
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
        return model
    }

    private func phone(_ model: LinkModel, _ type: String, _ payload: [String: String]) {
        let id = UUID()
        model.liveID = id
        model.handle(EnvelopeCodec.json(type: type, from: "android", payload: payload), connection: conn, id: id, pending: false)
    }

    // M-A1: a paired phone could name another saved phone in "forget" and unpair it.
    func testPhoneCanForgetOnlyItself() {
        let model = quietModel()
        model.book = DeviceBook()
        let mine = model.book.remember(name: "Friend phone", token: "friend-token-0001", now: 10)
        let other = model.book.remember(name: "Family phone", token: "family-token-0001", now: 11)
        model.liveDeviceId = mine.id
        model.phase = .paired("Friend phone")
        phone(model, "forget", ["body": "forget", "deviceId": other.id])
        XCTAssertNotNil(model.book.match(token: "family-token-0001"), "another phone must stay paired")
        XCTAssertNil(model.book.match(token: "friend-token-0001"), "the phone on the link forgets itself")
        XCTAssertEqual(model.liveDeviceId, "")
    }

    func testForgetWithNoIdStillForgetsThePhoneOnTheLink() {
        let model = quietModel()
        model.book = DeviceBook()
        let mine = model.book.remember(name: "Pixel", token: "pixel-token-00001", now: 10)
        let other = model.book.remember(name: "OnePlus", token: "oneplus-token-001", now: 11)
        model.liveDeviceId = mine.id
        model.phase = .paired("Pixel")
        phone(model, "forget", ["body": "forget"])
        XCTAssertNil(model.book.match(token: "pixel-token-00001"))
        XCTAssertNotNil(model.book.match(token: "oneplus-token-001"))
        XCTAssertEqual(model.book.devices.map(\.id), [other.id])
    }
}
