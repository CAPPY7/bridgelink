import AppKit
import BridgeLinkCore
import Foundation
import Intents

/// Shared by the file sender. The file queue can read it without touching the screen.
final class CancelFlag: @unchecked Sendable {
    var on = false
}

extension LinkModel {
    /// Round feedback2: Cancel answers with a pop-up. The History line comes once, when the send stops.
    func cancelSend() {
        guard fileSending else {
            toast.show(ButtonWords.nothingSending)
            return
        }
        fileCancel.on = true
        toast.show(ButtonWords.cancelling)
    }

    func showDropZone() {
        if dropPanel == nil {
            dropPanel = DropPanel { [weak self] urls in
                Task { @MainActor in
                    self?.fileCancel.on = false
                    for url in urls { self?.sendFile(url) }
                }
            }
        }
        dropPanel?.orderFrontRegardless()
    }

    func renamePhone() {
        renamePhone(id: liveDeviceId)
    }

    /// Renames the phone shown on the Devices card (the live one, or the only saved one).
    func renamePhone(id: String) {
        let name = renameDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !id.isEmpty, book.devices.contains(where: { $0.id == id }) else {
            tell("Pair a phone before renaming it")
            return
        }
        guard !name.isEmpty else {
            tell("Type a new name first")
            return
        }
        book.rename(id: id, name: name)
        saveBook()
        if case .paired = phase, id == liveDeviceId, let renamed = book.devices.first(where: { $0.id == id }) {
            phase = .paired(renamed.name)
        }
        renameDraft = ""
        tell("Renamed the phone")
    }

    func forgetSaved(_ id: String) {
        if id == liveDeviceId {
            forget()
            return
        }
        guard let device = book.devices.first(where: { $0.id == id }) else { return }
        rememberForgotten([device.tokenHash])
        book.forget(id: id)
        saveBook()
        tell(ForgetWords.one(name: device.name, left: book.devices.count))
    }

    /// Forget all phones (after the confirm). The phone on the link is told, like Forget phone.
    func forgetAllPhones() {
        // Nothing saved and nothing on the link: nothing to do, and no extra History line.
        guard !book.devices.isEmpty || live != nil else { return }
        rememberForgotten(book.devices.map(\.tokenHash))
        let id = liveDeviceId
        book = DeviceBook()
        saveBook()
        dropLiveAfterForget(tell: id)
        tell(ForgetWords.all)
    }

    func setLinksAlways(_ on: Bool) {
        linksAlways = on
        UserDefaults.standard.set(on, forKey: "linksAlways")
        toast.show(on ? "Links from the phone open right away" : "Links from the phone ask first")
    }

    func setDndSync(_ on: Bool) {
        dndSync = on
        UserDefaults.standard.set(on, forKey: "dndSync")
        toast.show(on ? "Quiet while Do Not Disturb is on" : "Quiet while Do Not Disturb is off")
        guard on else { return }
        INFocusStatusCenter.default.requestAuthorization { status in
            Task { @MainActor in
                if status != .authorized {
                    self.note("Mac Focus cannot be sent to the phone without a paid Apple account. Phone Do Not Disturb still quiets Mac banners.")
                }
            }
        }
    }

    func replyFromBanner(_ key: String, _ text: String) {
        let body = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !key.isEmpty, !body.isEmpty else { return }
        send(type: "notify_reply", payload: ["key": key, "body": body], on: live)
        note("Sent a reply")
        toast.show("Sent a reply")
    }

    func replyToNotification() {
        let text = replyDraft.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !lastNotifyKey.isEmpty, !text.isEmpty else {
            note("There is no notification to reply to")
            toast.show(text.isEmpty ? "Write a reply first" : "There is no notification to reply to")
            return
        }
        send(type: "notify_reply", payload: ["key": lastNotifyKey, "body": text], on: live)
        replyDraft = ""
        note("Sent a reply")
        toast.show("Sent a reply")
    }

    func dismissNotification() {
        guard !lastNotifyKey.isEmpty else {
            toast.show(ToastWords.dismiss(sent: false))
            return
        }
        send(type: "notify_dismiss", payload: ["key": lastNotifyKey], on: live)
        note("Asked the phone to dismiss that notification")
        toast.show(ToastWords.dismiss(sent: true))
    }

    func startClipboardWatch() {
        pasteCount = NSPasteboard.general.changeCount
        Timer.scheduledTimer(withTimeInterval: 2, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.clipboardTick() }
        }
    }

    func clipboardTick() {
        let board = NSPasteboard.general
        if board.changeCount != pasteCount {
            pasteCount = board.changeCount
            if pasteMarked(board) { return }
            let text = board.string(forType: .string) ?? ""
            let image = board.data(forType: .png) ?? board.data(forType: .tiff)
            if clipboardMode == "auto", case .paired = phase, !text.isEmpty || image != nil {
                sendClipboard()
            }
            if !text.isEmpty { rememberClip(text) }
        }
        focusTicks += 1
        if focusTicks % 8 == 0 {
            sendMacFocus()
            pollMacMedia()
        }
    }

    func sendMacFocus() {
        guard dndSync, case .paired = phase else { return }
        guard INFocusStatusCenter.default.authorizationStatus == .authorized else { return }
        let on = INFocusStatusCenter.default.focusStatus.isFocused == true
        if sawFocus && on == lastFocus { return }
        sawFocus = true
        lastFocus = on
        send(type: "dnd", payload: ["on": on ? "1" : "0", "label": "mac"], on: live)
    }

    func drainShareQueue() {
        let base = FileManager.default.homeDirectoryForCurrentUser
            .appendingPathComponent("Library/Application Support/BridgeLink")
        let queue = base.appendingPathComponent("share-queue.txt")
        let oldInbox = base.appendingPathComponent("share-inbox.txt")
        if FileManager.default.fileExists(atPath: oldInbox.path) {
            let old = (try? String(contentsOf: oldInbox, encoding: .utf8)) ?? ""
            let current = (try? String(contentsOf: queue, encoding: .utf8)) ?? ""
            let merged = current.isEmpty ? old : current + (current.hasSuffix("\n") || old.isEmpty ? "" : "\n") + old
            try? merged.write(to: queue, atomically: true, encoding: .utf8)
            try? FileManager.default.removeItem(at: oldInbox)
        }
        guard let text = try? String(contentsOf: queue, encoding: .utf8), !text.isEmpty else { return }
        try? FileManager.default.removeItem(at: queue)
        fileCancel.on = false
        for line in text.split(separator: "\n") {
            let path = String(line).trimmingCharacters(in: .whitespacesAndNewlines)
            if path.isEmpty { continue }
            sendFile(URL(fileURLWithPath: path))
        }
    }
}

final class DropPanel: NSPanel {
    init(onFiles: @escaping ([URL]) -> Void) {
        super.init(
            contentRect: NSRect(x: 80, y: 80, width: 240, height: 120),
            styleMask: [.titled, .closable, .nonactivatingPanel],
            backing: .buffered,
            defer: false
        )
        title = "Drop files"
        isFloatingPanel = true
        level = .floating
        collectionBehavior = [.canJoinAllSpaces, .fullScreenAuxiliary]
        let view = DropTarget(frame: NSRect(x: 0, y: 0, width: 240, height: 120))
        view.onFiles = onFiles
        contentView = view
    }

    required init?(coder: NSCoder) {
        return nil
    }
}

final class DropTarget: NSView {
    var onFiles: (([URL]) -> Void)?

    override init(frame frameRect: NSRect) {
        super.init(frame: frameRect)
        registerForDraggedTypes([.fileURL])
    }

    required init?(coder: NSCoder) {
        return nil
    }

    override func draggingEntered(_ sender: NSDraggingInfo) -> NSDragOperation { .copy }

    override func performDragOperation(_ sender: NSDraggingInfo) -> Bool {
        let urls = sender.draggingPasteboard.readObjects(forClasses: [NSURL.self], options: nil) as? [URL] ?? []
        if urls.isEmpty { return false }
        onFiles?(urls)
        return true
    }

    override func draw(_ dirtyRect: NSRect) {
        NSColor.windowBackgroundColor.setFill()
        bounds.fill()
        let text = "Drop files to send" as NSString
        text.draw(at: NSPoint(x: 28, y: 48), withAttributes: [
            .font: NSFont.systemFont(ofSize: Theme.bodyPoint, weight: .medium),
        ])
    }
}
