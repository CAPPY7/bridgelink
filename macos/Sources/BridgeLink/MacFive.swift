import AppKit
import ApplicationServices
import BridgeLinkCore
import CoreGraphics
import CryptoKit
import Darwin
import Foundation
import Network

enum MacInput {
    static func trusted() -> Bool { AXIsProcessTrusted() }

    static func prompt() {
        let key = kAXTrustedCheckOptionPrompt.takeUnretainedValue() as String
        let options = [key: true] as CFDictionary
        _ = AXIsProcessTrustedWithOptions(options)
    }

    @MainActor
    static func perform(kind: String, x: Int, y: Int, text: String) -> String {
        guard let point = StageFive.pointer(kind, x, y) else { return "That pointer move was ignored" }
        if kind == "laser" {
            Laser.shared.set(point.x == 1)
            return point.x == 1 ? "Laser pointer is on" : "Laser pointer is off"
        }
        if !trusted() {
            return "Turn on Accessibility for BridgeLink. System Settings, Privacy and Security, Accessibility."
        }
        switch kind {
        case "move":
            return move(point.x, point.y, drag: false)
        case "drag":
            _ = hold(kind)
            armIdle()
            return move(point.x, point.y, drag: true)
        case "drag_end":
            _ = hold(kind)
            return "Drag ended"
        case "tap":
            _ = hold(kind)
            guard let spot = cursor() else { return "Could not read the pointer" }
            click(spot, right: false)
            return "Clicked"
        case "right":
            _ = hold(kind)
            guard let spot = cursor() else { return "Could not read the pointer" }
            click(spot, right: true)
            return "Right-clicked"
        case "scroll":
            guard let event = CGEvent(scrollWheelEvent2Source: nil, units: .pixel, wheelCount: 1, wheel1: Int32(clamping: point.y), wheel2: 0, wheel3: 0) else {
                return "Could not scroll"
            }
            event.post(tap: .cghidEventTap)
            return "Scrolled"
        case "key":
            return typeText(text)
        case "slide":
            guard let key = StageFive.slideKey(text) else { return "That slide button was ignored" }
            return typeText(key)
        default:
            return "That pointer move was ignored"
        }
    }

    private static func cursor() -> CGPoint? {
        CGEvent(source: nil)?.location
    }

    private static var dragging = false
    private static var holding = false
    private static var dragWatch: DispatchWorkItem?

    static func releaseHeld() {
        _ = hold("drop")
    }

    private static func hold(_ kind: String, quiet: Int = 0) -> Bool {
        if kind != "idle" {
            dragWatch?.cancel()
            dragWatch = nil
        }
        let next = DragHold.step(holding: holding, kind: kind, quietSeconds: quiet)
        holding = next.holding
        if next.release { mouseUp() }
        return next.release
    }

    private static func armIdle() {
        dragWatch?.cancel()
        let work = DispatchWorkItem { _ = hold("idle", quiet: 3) }
        dragWatch = work
        DispatchQueue.main.asyncAfter(deadline: .now() + 3, execute: work)
    }

    private static func mouseUp() {
        guard dragging, let spot = cursor() else {
            dragging = false
            return
        }
        post(.leftMouseUp, spot, .left)
        dragging = false
    }

    private static func move(_ dx: Int, _ dy: Int, drag: Bool) -> String {
        guard let current = cursor() else { return "Could not read the pointer" }
        let next = CGPoint(x: current.x + CGFloat(dx), y: current.y + CGFloat(dy))
        if drag {
            if !dragging {
                post(.leftMouseDown, next, .left)
                dragging = true
            }
            post(.leftMouseDragged, next, .left)
        } else {
            post(.mouseMoved, next, .left)
        }
        return "Moved the pointer"
    }

    private static func click(_ spot: CGPoint, right: Bool) {
        let down: CGEventType = right ? .rightMouseDown : .leftMouseDown
        let up: CGEventType = right ? .rightMouseUp : .leftMouseUp
        let button: CGMouseButton = right ? .right : .left
        post(down, spot, button)
        post(up, spot, button)
    }

    private static func post(_ type: CGEventType, _ spot: CGPoint, _ button: CGMouseButton) {
        CGEvent(mouseEventSource: nil, mouseType: type, mouseCursorPosition: spot, mouseButton: button)?.post(tap: .cghidEventTap)
    }

    private static func typeText(_ text: String) -> String {
        guard let clean = StageFive.keyName(text) else { return "That key was ignored" }
        if let code = namedCode(clean) {
            postKey(code)
            return "Typed a key"
        }
        let source = CGEventSource(stateID: .hidSystemState)
        var units = Array(clean.utf16)
        guard let down = CGEvent(keyboardEventSource: source, virtualKey: 0, keyDown: true),
              let up = CGEvent(keyboardEventSource: source, virtualKey: 0, keyDown: false) else { return "Could not type" }
        units.withUnsafeMutableBufferPointer { buffer in
            if let base = buffer.baseAddress {
                down.keyboardSetUnicodeString(stringLength: buffer.count, unicodeString: base)
                up.keyboardSetUnicodeString(stringLength: buffer.count, unicodeString: base)
            }
        }
        down.post(tap: .cghidEventTap)
        up.post(tap: .cghidEventTap)
        return "Typed"
    }

    private static func namedCode(_ name: String) -> CGKeyCode? {
        switch name {
        case "return": return 36
        case "delete": return 51
        case "escape": return 53
        case "tab": return 48
        case "space": return 49
        case "left": return 123
        case "right": return 124
        case "down": return 125
        case "up": return 126
        default: return nil
        }
    }

    private static func postKey(_ code: CGKeyCode) {
        let source = CGEventSource(stateID: .hidSystemState)
        CGEvent(keyboardEventSource: source, virtualKey: code, keyDown: true)?.post(tap: .cghidEventTap)
        CGEvent(keyboardEventSource: source, virtualKey: code, keyDown: false)?.post(tap: .cghidEventTap)
    }
}

@MainActor
final class Laser {
    static let shared = Laser()
    private var window: NSWindow?
    private var timer: Timer?

    func set(_ on: Bool) {
        if !on {
            timer?.invalidate()
            timer = nil
            window?.orderOut(nil)
            window = nil
            return
        }
        if window == nil {
            let win = NSWindow(
                contentRect: NSRect(x: 0, y: 0, width: 18, height: 18),
                styleMask: .borderless,
                backing: .buffered,
                defer: false
            )
            win.isOpaque = false
            win.backgroundColor = .clear
            win.level = .statusBar
            win.ignoresMouseEvents = true
            let dot = NSView(frame: NSRect(x: 0, y: 0, width: 18, height: 18))
            dot.wantsLayer = true
            dot.layer?.backgroundColor = NSColor.systemRed.cgColor
            dot.layer?.cornerRadius = 9
            win.contentView = dot
            window = win
        }
        window?.orderFrontRegardless()
        follow()
        timer?.invalidate()
        timer = Timer.scheduledTimer(withTimeInterval: 0.05, repeats: true) { _ in
            Task { @MainActor in Laser.shared.follow() }
        }
    }

    func follow() {
        let mouse = NSEvent.mouseLocation
        window?.setFrameOrigin(NSPoint(x: mouse.x - 9, y: mouse.y - 9))
    }
}

/// A big shared file arrives as file_begin / file_chunk / file_end and is checked with the normal sha256.
final class FolderSink {
    /// At most this many shared-folder files arrive at once.
    static let maxOpen = 4
    private let flags: FolderFlags
    private let lock = NSLock()
    private var incoming: [String: IncomingFile] = [:]
    private var handles: [String: FileHandle] = [:]
    private var paths: [String: String] = [:]
    private var temps: [String: URL] = [:]

    init(flags: FolderFlags) {
        self.flags = flags
    }

    func begin(_ id: String, _ path: String, _ size: Int, done: @escaping (Bool) -> Void) {
        folderPartQueue.async { [weak self] in
            let ok = self?.beginNow(id, path, size) ?? false
            DispatchQueue.main.async { done(ok) }
        }
    }

    func has(_ id: String) -> Bool {
        lock.lock()
        defer { lock.unlock() }
        return incoming[id] != nil
    }

    func chunk(_ id: String, _ offset: Int, _ base64: String, done: @escaping (String?) -> Void) {
        folderPartQueue.async { [weak self] in
            let line = self?.chunkNow(id, offset, base64)
            DispatchQueue.main.async { done(line) }
        }
    }

    func finish(_ id: String, _ sha: String, _ box: SharedBox, done: @escaping (String) -> Void) {
        folderPartQueue.async { [weak self] in
            let line = self?.finishNow(id, sha, box) ?? "A shared file did not match."
            DispatchQueue.main.async { done(line) }
        }
    }

    func drop(_ id: String) {
        folderPartQueue.async { [weak self] in
            self?.dropNow(id)
        }
    }

    /// Files still arriving. Tests read it.
    func openCount() -> Int {
        lock.lock()
        defer { lock.unlock() }
        return incoming.count
    }

    private func beginNow(_ id: String, _ path: String, _ size: Int) -> Bool {
        guard flags.allows() else { return false }
        guard StageFive.folderUsesChunks(Int64(size)), let file = IncomingFile(id: id, name: path, size: size) else { return false }
        // The same id again (the phone started this file over): close and drop the old handle first.
        if has(id) { dropNow(id) }
        if openCount() >= FolderSink.maxOpen { return false }
        let tmp = FileManager.default.temporaryDirectory.appendingPathComponent("bridgelink-folder-\(id)")
        FileManager.default.createFile(atPath: tmp.path, contents: nil)
        guard let handle = try? FileHandle(forWritingTo: tmp) else { return false }
        lock.lock()
        incoming[id] = file
        handles[id] = handle
        paths[id] = path
        temps[id] = tmp
        lock.unlock()
        return true
    }

    private func chunkNow(_ id: String, _ offset: Int, _ base64: String) -> String? {
        lock.lock()
        let file = incoming[id]
        let handle = handles[id]
        lock.unlock()
        guard let file, let raw = file.accept(offset: offset, base64: base64), let handle else {
            dropNow(id)
            return "A file chunk was rejected."
        }
        do {
            try handle.write(contentsOf: raw)
            return nil
        } catch {
            dropNow(id)
            return "Could not store the shared file."
        }
    }

    private func finishNow(_ id: String, _ sha: String, _ box: SharedBox) -> String {
        lock.lock()
        let file = incoming[id]
        let path = paths[id]
        let tmp = temps[id]
        let handle = handles[id]
        incoming[id] = nil
        handles[id] = nil
        paths[id] = nil
        temps[id] = nil
        lock.unlock()
        try? handle?.close()
        guard let file, let path, let tmp else { return "A shared file did not match." }
        if !file.matches(sha) {
            try? FileManager.default.removeItem(at: tmp)
            return "A shared file did not match."
        }
        let base = Features.safeRelative(path).flatMap { box.baseOf($0) }
        if let problem = box.storeFile(path: path, from: tmp, base: base, landed: { box.agree($0.path, $0.sha) }) { return problem }
        box.saveBase()
        return "Shared folder updated"
    }

    private func dropNow(_ id: String) {
        lock.lock()
        let handle = handles[id]
        let tmp = temps[id]
        incoming[id] = nil
        handles[id] = nil
        paths[id] = nil
        temps[id] = nil
        lock.unlock()
        try? handle?.close()
        if let tmp { try? FileManager.default.removeItem(at: tmp) }
    }
}

/// Holds the folder-watch callback so the event stream can call it.
final class FolderWatchBox {
    let fire: () -> Void
    init(_ fire: @escaping () -> Void) { self.fire = fire }
}

let folderPartKey = DispatchSpecificKey<UInt8>()
let folderPartQueue: DispatchQueue = {
    let queue = DispatchQueue(label: "app.bridgelink.mac.folder-part", qos: .utility)
    queue.setSpecific(key: folderPartKey, value: 1)
    return queue
}()

/// A copy of the folder switches that the folder queue can read without touching the window.
final class FolderFlags: @unchecked Sendable {
    private let lock = NSLock()
    private var on = false
    private var paused = false
    private var linked = false

    func update(on: Bool, paused: Bool) {
        lock.lock()
        self.on = on
        self.paused = paused
        lock.unlock()
    }

    func setLinked(_ value: Bool) {
        lock.lock()
        linked = value
        lock.unlock()
    }

    func allows() -> Bool {
        lock.lock()
        defer { lock.unlock() }
        return SharedFolderGate.on && on && !paused && linked
    }

    /// Watch and push only while the link is up and the folder is on and not paused.
    func live() -> Bool {
        lock.lock()
        defer { lock.unlock() }
        return SharedFolderGate.on && on && !paused && linked
    }
}

