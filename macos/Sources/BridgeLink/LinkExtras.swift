import AppKit
import BridgeLinkCore
import CoreImage
import Darwin
import Foundation
import Network
import Security
import ServiceManagement
import SwiftUI
import UniformTypeIdentifiers
import UserNotifications


extension LinkModel {
    func send(type: String, payload: [String: String], on connection: NWConnection?, done: (() -> Void)? = nil) {
        sent.append(type)
        if sent.count > 40 { sent.removeFirst(sent.count - 40) }
        let json = EnvelopeCodec.json(type: type, from: "mac", payload: payload)
        if let connection {
            connection.send(content: encodeFrame(json: json), completion: .contentProcessed { _ in done?() })
            return
        }
        if let live {
            live.send(content: encodeFrame(json: json), completion: .contentProcessed { _ in done?() })
            return
        }
        done?()
    }

    func note(_ line: String) {
        // The same line again within 10 seconds is one event, not two History rows.
        let trimmed = line.trimmingCharacters(in: .whitespacesAndNewlines)
        // Round feedback2: progress ("Sending x — 40%") and button lines live on the card and the pop-up only.
        guard ActivityTidy.keep(trimmed) else { return }
        if let newest = activity.first, newest.line == trimmed,
           Date().timeIntervalSince1970 - newest.at < 10 {
            return
        }
        lines = HistoryFile.append(line: line, url: historyURL())
        publishHistory()
    }

    func deleteActivity(_ line: String) {
        lines = HistoryFile.delete(line: line, url: historyURL())
        publishHistory()
    }

    func clearActivity() {
        lines = HistoryFile.clear(url: historyURL())
        publishHistory()
    }

    /// History older than 24 hours deletes itself, also while the app just sits in the menu bar.
    func startHistoryPrune() {
        Timer.scheduledTimer(withTimeInterval: 600, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.pruneHistory() }
        }
        pruneHistory()
    }

    func pruneHistory() {
        let kept = HistoryFile.prune(url: historyURL())
        if kept != lines, FileManager.default.fileExists(atPath: historyURL().path) { lines = kept }
        publishHistory()
    }

    func publishHistory() {
        // Old 1.3.4 files still hold progress rows and repeats. They are folded away when shown.
        let saved = ActivityTidy.tidy(HistoryFile.entries(from: historyURL()))
        activity = saved
        shown = saved.map { HistoryWords.row(line: $0.line, at: $0.at) }
    }

    func historyURL() -> URL {
        let base = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? URL(fileURLWithPath: NSTemporaryDirectory())
        return base.appendingPathComponent("BridgeLink/history.json")
    }

    /// Re-read the activity file. The notifications page calls this from Try again.
    func reloadNotes() {
        loads.begin("notifications")
        let url = historyURL()
        guard FileManager.default.fileExists(atPath: url.path) else {
            loads.fail("notifications")
            return
        }
        let saved = HistoryFile.load(from: url)
        if saved.isEmpty {
            loads.fail("notifications")
            return
        }
        lines = saved
        publishHistory()
        loads.ready("notifications")
    }

    func sendMacBattery() {
        refreshMacBatteryLabel()
        guard case .paired = phase, let sample = MacPower.sample() else { return }
        if !Features.batteryChanged(
            previousLevel: macLevel,
            previousCharging: macCharging,
            hadSample: sawMacBattery,
            level: sample.level,
            charging: sample.charging
        ) { return }
        sawMacBattery = true
        macLevel = sample.level
        macCharging = sample.charging
        send(type: "battery", payload: [
            "level": String(sample.level),
            "charging": sample.charging ? "1" : "0",
            "label": "mac",
        ], on: live)
    }

    func saveDiagnostics() {
        let paired: Bool
        if case .paired = phase { paired = true } else { paired = false }
        let status: String
        switch phase {
        case .idle: status = "Starting"
        case .listening: status = "Listening"
        case .paired: status = "Paired"
        case .failed(let reason): status = reason
        }
        let version = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? ""
        let text = Features.diagnostics(
            version: version,
            os: ProcessInfo.processInfo.operatingSystemVersionString,
            paired: paired,
            hostSaved: !chosenAddress.isEmpty,
            port: Int(listenPort),
            status: status
        ) + DiagRing.text()
        let folder = FileManager.default.urls(for: .downloadsDirectory, in: .userDomainMask).first
            ?? URL(fileURLWithPath: NSTemporaryDirectory())
        let dir = folder.appendingPathComponent("BridgeLink")
        let url = dir.appendingPathComponent("bridgelink-diagnostics.txt")
        do {
            try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            try text.write(to: url, atomically: true, encoding: .utf8)
            NSWorkspace.shared.activateFileViewerSelecting([url])
            note("Saved a diagnostics file in Downloads. It has no messages and no keys.")
            toast.show("Saved a diagnostics file in Downloads")
        } catch {
            note("Could not save the diagnostics file.")
            toast.show("Could not save the diagnostics file.")
        }
    }

    func startFindMac() {
        stopFindMac()
        note("The phone is ringing this Mac")
        let clock = DispatchSource.makeTimerSource(queue: .main)
        clock.schedule(deadline: .now(), repeating: .seconds(1))
        clock.setEventHandler {
            if let sound = NSSound(named: "Sosumi") {
                sound.volume = 1
                sound.play()
            } else {
                NSSound.beep()
            }
        }
        clock.resume()
        macFinder = clock
        DispatchQueue.main.asyncAfter(deadline: .now() + 30) { [weak self] in self?.stopFindMac() }
    }

    func stopFindMac() {
        macFinder?.cancel()
        macFinder = nil
    }

    func macUnlocked() -> Bool {
        guard let handle = dlopen("/System/Library/Frameworks/CoreGraphics.framework/CoreGraphics", RTLD_LAZY) else {
            return false
        }
        defer { dlclose(handle) }
        guard let symbol = dlsym(handle, "CGSSessionCopyCurrentDictionary") else { return false }
        typealias SessionFn = @convention(c) () -> Unmanaged<CFDictionary>?
        let copy = unsafeBitCast(symbol, to: SessionFn.self)
        guard let session = copy()?.takeRetainedValue() as? [String: Any] else { return false }
        if let locked = session["CGSSessionScreenIsLocked"] as? Bool, locked { return false }
        return true
    }

    /// Security banners (new phone paired, blocked address). Tests catch them with alertSink.
    func postAlert(_ alert: MacAlert) {
        if let alertSink {
            alertSink(alert)
            return
        }
        ensureNoteCategories()
        let content = UNMutableNotificationContent()
        content.title = alert.title
        content.body = alert.body
        if !alert.category.isEmpty { content.categoryIdentifier = alert.category }
        content.userInfo = alert.info
        UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: alert.id, content: content, trigger: nil))
    }

    func notify(_ title: String, _ body: String) {
        postNote(key: "", title: title, body: body, reply: false)
    }

    func postNote(key: String, title: String, body: String, reply: Bool) {
        ensureNoteCategories()
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        let stable = Features.notifyId(key)
        if reply && !stable.isEmpty {
            content.categoryIdentifier = "bridgelink.reply"
            content.userInfo = ["key": key]
        }
        let request = UNNotificationRequest(
            identifier: stable.isEmpty ? UUID().uuidString : stable,
            content: content,
            trigger: nil
        )
        UNUserNotificationCenter.current().add(request)
    }

    func removeNote(key: String) {
        let stable = Features.notifyId(key)
        guard !stable.isEmpty else { return }
        UNUserNotificationCenter.current().removeDeliveredNotifications(withIdentifiers: [stable])
        UNUserNotificationCenter.current().removePendingNotificationRequests(withIdentifiers: [stable])
    }

    func ensureNoteCategories() {
        let open = UNNotificationAction(identifier: "open", title: "Open", options: [])
        let finder = UNNotificationAction(identifier: "finder", title: "Show in Finder", options: [])
        let file = UNNotificationCategory(identifier: "bridgelink.file", actions: [open, finder], intentIdentifiers: [], options: [])
        let reply = UNTextInputNotificationAction(
            identifier: "reply",
            title: "Reply",
            options: [],
            textInputButtonTitle: "Send",
            textInputPlaceholder: "Reply"
        )
        let note = UNNotificationCategory(identifier: "bridgelink.reply", actions: [reply], intentIdentifiers: [], options: [])
        let decline = UNNotificationAction(identifier: "decline", title: "Decline", options: [])
        let call = UNNotificationCategory(identifier: "bridgelink.call", actions: [decline], intentIdentifiers: [], options: [])
        let remove = UNNotificationAction(identifier: MacAlert.removeAction, title: "Remove this phone", options: [.destructive])
        let newPhone = UNNotificationCategory(identifier: MacAlert.newPhone, actions: [remove], intentIdentifiers: [], options: [])
        UNUserNotificationCenter.current().setNotificationCategories([file, note, call, newPhone])
    }

    func notifySaved(_ name: String, _ url: URL, opened: Bool) {
        // swift test has no app bundle, and the notification center needs one.
        if !runningAsApp() { return }
        ensureNoteCategories()
        let content = UNMutableNotificationContent()
        content.title = "\(name) saved"
        content.body = opened ? "Opened because Open scans automatically is on." : "Open or show it in Finder."
        content.categoryIdentifier = "bridgelink.file"
        content.userInfo = ["path": url.path]
        let request = UNNotificationRequest(identifier: "file-" + UUID().uuidString, content: content, trigger: nil)
        UNUserNotificationCenter.current().add(request)
    }

    static func lanAddresses() -> [String] {
        var result: [String] = []
        var ifaddr: UnsafeMutablePointer<ifaddrs>?
        guard getifaddrs(&ifaddr) == 0, let first = ifaddr else { return result }
        defer { freeifaddrs(ifaddr) }
        var cursor: UnsafeMutablePointer<ifaddrs>? = first
        while let item = cursor {
            let flags = Int32(item.pointee.ifa_flags)
            if (flags & IFF_UP) != 0, (flags & IFF_LOOPBACK) == 0,
               let address = item.pointee.ifa_addr, address.pointee.sa_family == UInt8(AF_INET) {
                var host = [CChar](repeating: 0, count: Int(NI_MAXHOST))
                let interfaceName = String(cString: item.pointee.ifa_name)
                if getnameinfo(address, socklen_t(address.pointee.sa_len), &host, socklen_t(host.count), nil, 0, NI_NUMERICHOST) == 0 {
                    let value = String(cString: host)
                    if preferredLanAddress(interface: interfaceName, address: value) { result.append(value) }
                }
            }
            cursor = item.pointee.ifa_next
        }
        return result
    }

    static func endpointHost(_ connection: NWConnection) -> String {
        switch connection.endpoint {
        case .hostPort(let host, _):
            return "\(host)"
        default:
            return "unknown"
        }
    }
}

/// A Mac banner about pairing safety.
struct MacAlert: Equatable {
    static let newPhone = "bridgelink.newphone"
    static let removeAction = "removephone"
    static let deviceKey = "removeDevice"
    var id: String
    var title: String
    var body: String
    var category: String
    var info: [String: String]
}
