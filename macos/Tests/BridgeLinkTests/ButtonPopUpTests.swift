import Foundation
import Network
import SwiftUI
import XCTest
@testable import BridgeLink
@testable import BridgeLinkCore

/// Round feedback2, item 2: every important button answers with a short pop-up.
/// Each entry presses the real model function that the button calls, then checks the pop-up changed.
@MainActor
final class ButtonPopUpTests: XCTestCase {
    private func quietModel() -> LinkModel {
        setenv("BRIDGELINK_SHOTS", "1", 1)
        let model = LinkModel()
        model.pointerExplained = true
        return model
    }

    /// Button name, and the press. The list is the checklist for both Mac windows.
    private func buttons() -> [(String, (LinkModel) -> Void)] {
        [
            ("Ring phone, no phone", { $0.ring() }),
            ("Stop ring, no phone", { $0.stopRing() }),
            ("Send clipboard, no phone", { $0.sendClipboard() }),
            ("Send, empty box", { $0.draft = ""; $0.sendNoteOrLink() }),
            ("Cancel send, nothing sending", { $0.cancelSend() }),
            ("Media button, no phone", { $0.sendMedia("play") }),
            ("Pause phone notifications", { $0.pausePhone(true) }),
            ("Show battery on the icon", { $0.setMenuBattery(true) }),
            ("Mirror notifications switch", { $0.setMirror(false) }),
            ("Show notification text switch", { $0.setShowNotificationText(false) }),
            ("Quiet while Do Not Disturb", { $0.setDndSync(true) }),
            ("Open links right away", { $0.setLinksAlways(true) }),
            ("Clipboard from phone: Auto", { $0.setClipboardMode("auto") }),
            ("Phone trackpad switch", { $0.setTrackpad(true) }),
            ("Phone photos switch", { $0.setPhotos(true) }),
            ("Call alerts switch", { $0.setCalls(true) }),
            ("Lock when the phone leaves", { $0.setLock(on: true) }),
            ("I am at my desk", { $0.setDesk(true) }),
            ("Refresh texts, no phone", { $0.askSms() }),
            ("Send text, wrong number", { $0.smsTo = "x"; $0.sendSms() }),
            ("Refresh photos, photos off", { $0.photosOn = false; $0.askPhotos(0) }),
            ("Save photos, none picked", { $0.saveSelectedPhotos() }),
            ("New PIN", { $0.newPin() }),
            ("Cancel pairing", { $0.closePairing(PairWords.cancelled) }),
            ("Keep on (auto banner)", { $0.keepAutoOn() }),
            ("Show the Accessibility steps", { $0.explainPointer() }),
            ("Show setup again", { $0.replaySetup() }),
            ("Clear clipboard history", { $0.clearClipHistory() }),
            ("Start mirror, no phone", { $0.startMirror() }),
            ("Start camera, no phone", { $0.startCamera() }),
            ("Stop camera", { $0.stopCamera() }),
            ("Dismiss, no notification", { $0.dismissNotification() }),
            ("Reply, nothing to reply to", { $0.replyToNotification() }),
            ("Send diagnostics", { $0.saveDiagnostics() }),
        ]
    }

    func testEveryImportantMacButtonAnswersWithAPopUp() {
        var silent: [String] = []
        for (name, press) in buttons() {
            let model = quietModel()
            model.phase = .listening
            let marker = "marker-\(UUID().uuidString)"
            model.toast.show(marker)
            let before = model.toast.text
            press(model)
            if model.toast.text.isEmpty || model.toast.text == before { silent.append(name) }
        }
        XCTAssertEqual(silent, [], "these buttons gave no pop-up")
        XCTAssertGreaterThanOrEqual(buttons().count, 34)
    }

    func testCompactPanelKeepsVolumeAndLatestLineForTheChecks() throws {
        let file = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("Sources/BridgeLink/PopoverView.swift")
        let text = try String(contentsOf: file, encoding: .utf8)
        XCTAssertTrue(text.contains("PhoneVolume(model:"))
        XCTAssertTrue(text.contains("MenuPanelCopy.latest("))
        XCTAssertTrue(text.contains("Open BridgeLink"))
    }

    func testPanelSwitchLabelsAreShortAndKeepTheirFullWidth() throws {
        let file = URL(fileURLWithPath: #filePath)
            .deletingLastPathComponent().deletingLastPathComponent().deletingLastPathComponent()
            .appendingPathComponent("Sources/BridgeLink/PopoverView.swift")
        let text = try String(contentsOf: file, encoding: .utf8)
        XCTAssertFalse(text.contains("\"Battery on icon\""), "the long label was cut to 'Battery on ic…'")
        XCTAssertTrue(text.contains("compactSwitch(\"Battery icon\""))
        XCTAssertTrue(text.contains("compactSwitch(\"Pause alerts\""))
        // Each half of the switch row is about 160 points: a label plus a 40 point switch must fit.
        for label in ["Pause alerts", "Battery icon"] {
            XCTAssertLessThanOrEqual(label.count, 13, "\(label) is too long for half the switch row")
        }
        XCTAssertTrue(text.contains(".lineLimit(1).fixedSize(horizontal: true, vertical: false)"), "the switch label must keep its full width")
        let model = quietModel()
        let host = NSHostingView(rootView: PopoverView(model: model))
        host.layoutSubtreeIfNeeded()
        XCTAssertLessThanOrEqual(host.fittingSize.height, CGFloat(PopoverFit.tallest) + 1, "the panel is taller than its cap")
        XCTAssertLessThanOrEqual(host.fittingSize.width, 360.5, "the panel is wider than 360")
        withExtendedLifetime(host) {}
    }
}
