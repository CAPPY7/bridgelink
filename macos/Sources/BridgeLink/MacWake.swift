import AppKit
import BridgeLinkCore
import Foundation
import os

/// Sleep, wake, lock and unlock. The phone is told before sleep. The listener comes back on the same port.
enum MacWake {
    private static let log = Logger(subsystem: "app.bridgelink", category: "link")
    private static var installed = false
    private static var tokens: [NSObjectProtocol] = []

    static func install(_ model: LinkModel) {
        if installed { return }
        installed = true
        let center = NSWorkspace.shared.notificationCenter
        let distributed = DistributedNotificationCenter.default()
        tokens.append(center.addObserver(forName: NSWorkspace.willSleepNotification, object: nil, queue: .main) { _ in
            Task { @MainActor in apply(model, "sleep") }
        })
        tokens.append(center.addObserver(forName: NSWorkspace.didWakeNotification, object: nil, queue: .main) { _ in
            Task { @MainActor in apply(model, "wake") }
        })
        tokens.append(center.addObserver(forName: NSWorkspace.screensDidSleepNotification, object: nil, queue: .main) { _ in
            Task { @MainActor in apply(model, "sleep") }
        })
        tokens.append(center.addObserver(forName: NSWorkspace.screensDidWakeNotification, object: nil, queue: .main) { _ in
            Task { @MainActor in apply(model, "screens") }
        })
        tokens.append(distributed.addObserver(forName: Notification.Name("com.apple.screenIsLocked"), object: nil, queue: .main) { _ in
            Task { @MainActor in apply(model, "lock") }
        })
        tokens.append(distributed.addObserver(forName: Notification.Name("com.apple.screenIsUnlocked"), object: nil, queue: .main) { _ in
            Task { @MainActor in apply(model, "unlock") }
        })
    }

    /// Sleep, lock, wake, and unlock. The notification observers call this. Tests call it too.
    @MainActor
    static func apply(_ model: LinkModel, _ event: String) {
        if event == "sleep" || event == "lock" {
            sleep(model)
        } else {
            wake(model, event)
        }
    }

    @MainActor
    private static func sleep(_ model: LinkModel) {
        let line = "mac event=sleep listenerReady=\(model.listenerReady) port=\(model.listenPort)"
        log.info("\(line, privacy: .public)")
        DiagRing.add(line)
        if case .paired = model.phase {
            model.send(type: "mac_sleep", payload: [:], on: model.live)
        }
        model.stopMirror()
        model.stopCamera()
        model.pauseTrackpad()
    }

    @MainActor
    private static func wake(_ model: LinkModel, _ name: String) {
        let line = "mac event=\(name) listenerReady=\(model.listenerReady) port=\(model.listenPort)"
        log.info("\(line, privacy: .public)")
        DiagRing.add(line)
        model.lastRx = Date()
        model.retryFailures = 0
        model.resumeTrackpad()
        model.tellAwake()
        model.refreshAddresses()
        if !model.listenerReady { model.openListener() }
    }
}
