import AppKit
import BridgeLinkCore
import CryptoKit
import Foundation
import Network

extension LinkModel {
    func loadFive() {
        UserDefaults.standard.removeObject(forKey: "autoRules")
        folderPaused = UserDefaults.standard.bool(forKey: "folderPaused")
        folderPath = sharedBox.root().path
        if let saved = try? String(contentsOf: messagesURL(), encoding: .utf8) {
            texts.replace(StageFive.decodeSms(saved))
        }
    }

    func explainPointer() {
        pointerExplained = true
        note("Allow BridgeLink under Accessibility so the phone can move the pointer.")
        MacInput.prompt()
        toast.show("Allow BridgeLink under Accessibility")
        if let url = URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_Accessibility") {
            NSWorkspace.shared.open(url)
        }
    }

    func notePointerOnce() {
        guard PointerGate.shouldAlert(pointerExplained, MacInput.trusted()) else { return }
        pointerExplained = true
        note("Allow BridgeLink under Accessibility. The pointer waits until you allow it. Open the steps from the window when you want them.")
    }

    func setTrackpad(_ on: Bool) {
        let next = WakeTrack(savedOn: on, live: on)
        trackpadPaused = !next.live
        let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
        UserDefaults.standard.set(StageRules.setFlag(flags, "input", on), forKey: "flags")
        trackpadOn = on
        if on {
            MacTrackpad.sendState(self)
        } else {
            send(type: "input", payload: ["on": "0"], on: live)
        }
        note(on ? "Phone trackpad is on" : "Phone trackpad is off")
        toast.show(on ? "Phone trackpad is on" : "Phone trackpad is off")
        if on && !MacInput.trusted() { notePointerOnce() }
    }

    func sendSms() {
        let address = smsTo.trimmingCharacters(in: .whitespacesAndNewlines)
        if !StageFive.addressOk(address) {
            note("That number looks wrong")
            toast.show("That number looks wrong")
            return
        }
        if smsBody.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            note("Write a message first")
            toast.show("Write a message first")
            return
        }
        guard case .paired = phase else {
            note("Connect and pair before sending")
            toast.show(ButtonWords.notConnected)
            return
        }
        send(type: "sms_send", payload: ["address": address, "body": smsBody, "sim": String(smsSim)], on: live)
        smsBody = ""
        note("Asked the phone to send a text")
        toast.show("Asked the phone to send a text")
    }

    func askSms() {
        guard case .paired = phase else {
            loads.fail("messages")
            tell("Connect and pair before reading texts")
            return
        }
        loads.begin("messages")
        send(type: "sms_ask", payload: [:], on: live)
        toast.show("Asking the phone for texts")
    }

    func setShared(_ on: Bool) {
        let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
        UserDefaults.standard.set(StageRules.setFlag(flags, "folder", on), forKey: "flags")
        folderOn = on
        send(type: "folder", payload: ["on": on ? "1" : "0"], on: live)
        note(on ? "Shared folder is on" : "Shared folder is off")
        toast.show(on ? "Shared folder is on. Turn it on on the phone too." : "Shared folder is off")
        if on { pushFolder() }
    }

    func setFolderPaused(_ on: Bool) {
        folderPaused = on
        UserDefaults.standard.set(on, forKey: "folderPaused")
        send(type: "folder_pause", payload: ["on": on ? "1" : "0"], on: live)
        note(on ? "Shared folder is paused" : "Shared folder sync is on")
        toast.show(on ? "Shared folder is paused" : "Shared folder sync is on")
        if !on { pushFolder() }
    }

    func revealFolder() {
        NSWorkspace.shared.open(sharedBox.root())
    }

    func pushFolder() {
        guard folderOn, !folderPaused else {
            if folderPaused { note("Shared folder is paused") }
            return
        }
        guard case .paired = phase else { return }
        folderPartQueue.async { [weak self] in
            guard let self else { return }
            guard self.folderFlags.allows() else { return }
            let box = self.sharedBox
            let scan = box.scanFull()
            let seen = StageFive.decodeIndex(box.seenBody())
            // A failed or capped scan, or a folder that suddenly looks empty, never deletes on the phone.
            let gone = FolderSync.deletes(seen: seen, scan: scan) { box.exists($0) }
            let held = FolderSync.heldBack(seen: seen, scan: scan)
            let body = StageFive.encodeIndex(scan.items)
            if scan.complete && !held { box.saveSeen(body) }
            let root = box.rootId()
            DispatchQueue.main.async { [weak self] in
                guard let self else { return }
                guard self.folderOn, !self.folderPaused else { return }
                guard case .paired = self.phase else { return }
                for item in gone {
                    self.send(type: "folder_delete", payload: ["path": item.path, "sha": item.sha], on: self.live)
                }
                self.send(type: "folder_index", payload: ["body": body, "paused": "0", "root": root], on: self.live)
                if scan.capped { self.note(FolderSync.capLine) }
                if held {
                    self.note(FolderSync.unreadableLine)
                } else if !scan.capped {
                    self.note("Shared folder checked")
                }
            }
        }
    }

    func startFive() {
        folderOn = Features.enabled(UserDefaults.standard.string(forKey: "flags") ?? "", "folder", fallback: false)
        trackpadOn = Features.enabled(UserDefaults.standard.string(forKey: "flags") ?? "", "input", fallback: false)
        askSms()
        pushFolder()
    }

    func handleFive(_ envelope: ParsedEnvelope, _: NWConnection) -> Bool {
        switch envelope.type {
        case "sms_list":
            texts.replace(StageFive.decodeSms(envelope.text("body")))
            simCount = max(1, Int(envelope.text("sims")) ?? 1)
            loads.ready("messages")
            try? envelope.text("body").write(to: messagesURL(), atomically: true, encoding: .utf8)
            note("Texts updated")
            return true
        case "sms_new":
            let item = StageFive.Sms(
                id: envelope.text("id").isEmpty ? "new" : envelope.text("id"),
                address: envelope.text("address"),
                body: envelope.text("body"),
                incoming: envelope.text("incoming") != "0",
                sim: Int(envelope.text("sim")) ?? 0,
                at: Int64(envelope.text("at")) ?? Int64(Date().timeIntervalSince1970 * 1000)
            )
            texts.accept(item, nowMs: clockMs())
            try? StageFive.encodeSms(texts.snapshot()).write(to: messagesURL(), atomically: true, encoding: .utf8)
            let preview = item.body.count > 80 ? String(item.body.prefix(80)) : item.body
            notify("Text from \(item.address)", preview)
            note("New text message")
            return true
        case "folder_index":
            if !folderOn {
                send(type: "error", payload: ["code": "feature_off", "body": ToastWords.macFolderOff], on: live)
                note(ToastWords.macFolderOff)
                return true
            }
            let indexBody = envelope.text("body")
            let peer = envelope.text("root")
            folderPartQueue.async { [weak self] in
                guard let self else { return }
                guard self.folderFlags.allows() else { return }
                let plan = self.sharedBox.applyIndex(indexBody, peer: peer)
                DispatchQueue.main.async {
                    guard self.folderOn, !self.folderPaused else { return }
                    if plan.removed { self.note("Removed a shared file") }
                    if plan.tooBig { self.note(FolderSync.tooBig) }
                    for path in plan.wants {
                        self.send(type: "folder_want", payload: ["path": path], on: self.live)
                    }
                    for item in plan.deletes {
                        self.send(type: "folder_delete", payload: ["path": item.path, "sha": item.sha], on: self.live)
                    }
                }
            }
            return true
        case "folder_want":
            let wantPath = envelope.text("path")
            folderPartQueue.async { [weak self] in
                guard let self else { return }
                guard self.folderFlags.allows() else { return }
                let count = self.sharedBox.byteCount(wantPath)
                if count > Int64(Transfers.maxBytes) {
                    DispatchQueue.main.async { self.note(FolderSync.tooBig) }
                    return
                }
                if StageFive.folderUsesChunks(count), let file = self.sharedBox.fileURL(wantPath) {
                    self.shipLarge(file, path: wantPath, size: count)
                    return
                }
                let problem = self.sharedBox.send(path: wantPath) { offset, size, mtime, sha, data in
                    let payload = [
                        "path": wantPath,
                        "offset": String(offset),
                        "size": String(size),
                        "mtime": String(mtime),
                        "sha": sha,
                        "data": data,
                    ]
                    DispatchQueue.main.async {
                        guard self.folderOn, !self.folderPaused else { return }
                        self.send(type: "folder_part", payload: payload, on: self.live)
                    }
                }
                if let problem {
                    DispatchQueue.main.async { self.note(problem) }
                }
            }
            return true
        case "folder_part":
            let path = envelope.text("path")
            let offset = Int64(envelope.text("offset")) ?? -1
            let size = Int64(envelope.text("size")) ?? -1
            let mtime = Int64(envelope.text("mtime")) ?? 0
            let sha = envelope.text("sha")
            let data = envelope.text("data")
            folderPartQueue.async { [weak self] in
                guard let self else { return }
                guard self.folderFlags.allows() else { return }
                let box = self.sharedBox
                let base = Features.safeRelative(path).flatMap { box.baseOf($0) }
                var stored: FolderSync.Stored?
                let problem = box.part(
                    path: path,
                    offset: offset,
                    size: size,
                    mtime: mtime,
                    sha: sha,
                    data: data,
                    base: base,
                    landed: { stored = $0 }
                )
                if let stored {
                    box.agree(stored.path, stored.sha)
                    box.saveBase()
                }
                let length = Int64(Data(base64Encoded: data)?.count ?? 0)
                DispatchQueue.main.async {
                    if let problem {
                        self.note(problem)
                    } else if offset + length >= size {
                        self.note("Shared folder updated")
                    }
                }
            }
            return true
        case "folder_delete":
            let deletePath = envelope.text("path")
            let deleteSha = envelope.text("sha")
            folderPartQueue.async { [weak self] in
                guard let self else { return }
                guard self.folderFlags.allows() else { return }
                let removed = self.sharedBox.remove(path: deletePath, sha: deleteSha)
                if removed, let safe = Features.safeRelative(deletePath) {
                    self.sharedBox.forget(safe)
                    self.sharedBox.saveBase()
                }
                if removed {
                    DispatchQueue.main.async {
                        guard self.folderOn, !self.folderPaused else { return }
                        self.note("Removed a shared file")
                    }
                }
            }
            return true
        case "folder_pause":
            folderPaused = envelope.text("on") == "1"
            UserDefaults.standard.set(folderPaused, forKey: "folderPaused")
            note(folderPaused ? "Shared folder is paused" : "Shared folder sync is on")
            if !folderPaused { pushFolder() }
            return true
        case "folder":
            let wantOn = envelope.text("on") == "1"
            let decision = RemoteSwitch.apply(current: folderOn, requested: wantOn)
            if decision.refused {
                note(RemoteSwitch.onlyHere)
                send(type: "error", payload: ["code": "remote_switch", "switch": "folder", "body": RemoteSwitch.onlyHere], on: live)
                return true
            }
            folderOn = decision.newValue
            let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
            UserDefaults.standard.set(StageRules.setFlag(flags, "folder", folderOn), forKey: "flags")
            note(folderOn ? "Shared folder is on" : "Shared folder is off")
            if folderOn && !folderPaused { pushFolder() }
            return true
        case "input", "pointer", "input_ask":
            return MacTrackpad.handle(self, envelope)
        case "wifi":
            return true
        default:
            return false
        }
    }

    private func messagesURL() -> URL {
        let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
            ?? URL(fileURLWithPath: NSTemporaryDirectory())
        let folder = dir.appendingPathComponent("BridgeLink", isDirectory: true)
        try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
        return folder.appendingPathComponent("sms.txt")
    }

    func refreshFolderWatch() {
        if folderFlags.live() {
            startFolderWatch()
        } else {
            stopFolderWatch()
        }
    }

    func startFolderWatch() {
        stopFolderWatch()
        guard folderFlags.live() else { return }
        let root = sharedBox.root().path
        let box = FolderWatchBox { [weak self] in
            DispatchQueue.main.async { self?.armFolderDebounce() }
        }
        var context = FSEventStreamContext(
            version: 0,
            info: Unmanaged.passUnretained(box).toOpaque(),
            // The stream owns a +1 on the box for as long as it lives. A queued event
            // can still run on folderPartQueue after the model drops its own reference
            // (a model that goes away without stopFolderWatch, or an event already in
            // flight when stopFolderWatch runs), and it must never read a freed box.
            retain: { info in
                guard let info else { return nil }
                _ = Unmanaged<FolderWatchBox>.fromOpaque(info).retain()
                return info
            },
            release: { info in
                guard let info else { return }
                Unmanaged<FolderWatchBox>.fromOpaque(info).release()
            },
            copyDescription: nil
        )
        let flags = FSEventStreamCreateFlags(kFSEventStreamCreateFlagNoDefer)
        guard let stream = FSEventStreamCreate(
            nil,
            { _, info, _, _, _, _ in
                guard let info else { return }
                Unmanaged<FolderWatchBox>.fromOpaque(info).takeUnretainedValue().fire()
            },
            &context,
            [root] as CFArray,
            FSEventStreamEventId(kFSEventStreamEventIdSinceNow),
            1.0,
            flags
        ) else { return }
        folderWatchBox = box
        folderStream = stream
        FSEventStreamSetDispatchQueue(stream, folderPartQueue)
        FSEventStreamStart(stream)
    }

    func stopFolderWatch() {
        folderDebounce?.cancel()
        folderDebounce = nil
        folderDebounceSince = nil
        if let stream = folderStream {
            FSEventStreamStop(stream)
            FSEventStreamInvalidate(stream)
            FSEventStreamRelease(stream)
            folderStream = nil
        }
        folderWatchBox = nil
    }

    func shipLarge(_ file: URL, path: String, size: Int64) {
        let queue = folderSendQueue
        queue.async { [weak self] in
            self?.shipLargeNow(file, path: path, size: size)
        }
    }

    private func shipLargeNow(_ file: URL, path: String, size: Int64) {
        guard let safe = Features.safeRelative(path) else { return }
        let name = (safe as NSString).lastPathComponent
        let id = String(Transfers.sha256Hex(Data("\(safe)\n\(size)".utf8)).prefix(32))
        guard linkOpen() else { return }
        guard let handle = try? FileHandle(forReadingFrom: file) else { return }
        defer { try? handle.close() }
        let began = sendAndWait(type: "file_begin", payload: [
            "id": id, "name": name, "path": safe, "dest": "folder", "size": String(size), "from": "0",
        ])
        if !began || !linkOpen() {
            _ = sendAndWait(type: "file_cancel", payload: ["id": id])
            return
        }
        let remote = awaitHave(id)
        let start = remote >= 0 && remote <= Int(size) ? remote : 0
        var hasher = SHA256()
        var offset = 0
        while offset < start {
            if !linkOpen() {
                _ = sendAndWait(type: "file_cancel", payload: ["id": id])
                return
            }
            let want = min(Transfers.chunk, start - offset)
            let chunk = (try? handle.read(upToCount: want)) ?? Data()
            if chunk.isEmpty {
                _ = sendAndWait(type: "file_cancel", payload: ["id": id])
                return
            }
            hasher.update(data: chunk)
            offset += chunk.count
        }
        while true {
            if !linkOpen() {
                _ = sendAndWait(type: "file_cancel", payload: ["id": id])
                return
            }
            let data = (try? handle.read(upToCount: Transfers.chunk)) ?? Data()
            if data.isEmpty { break }
            hasher.update(data: data)
            largeWindow.acquire()
            let payload = ["id": id, "offset": String(offset), "data": data.base64EncodedString()]
            offset += data.count
            let sent = sendTracked(type: "file_chunk", payload: payload)
            if !sent {
                largeWindow.release()
                _ = sendAndWait(type: "file_cancel", payload: ["id": id])
                return
            }
        }
        if offset != Int(size) || !linkOpen() {
            _ = sendAndWait(type: "file_cancel", payload: ["id": id])
            return
        }
        let sha = hasher.finalize().map { String(format: "%02x", $0) }.joined()
        _ = sendAndWait(type: "file_end", payload: ["id": id, "sha256": sha])
        DispatchQueue.main.async { [weak self] in
            self?.note("Sent \(name)")
        }
    }

    private func linkOpen() -> Bool {
        if Thread.isMainThread { return live != nil }
        return DispatchQueue.main.sync { self.live != nil }
    }

    private func awaitHave(_ id: String) -> Int {
        let gate = DispatchSemaphore(value: 0)
        var value = 0
        DispatchQueue.main.async { [weak self] in
            guard let self else {
                gate.signal()
                return
            }
            self.waitHave(id: id, fallback: 0) { got in
                value = got
                gate.signal()
            }
        }
        if gate.wait(timeout: .now() + 30) == .timedOut { return 0 }
        return value
    }

    private func sendAndWait(type: String, payload: [String: String]) -> Bool {
        let gate = DispatchSemaphore(value: 0)
        var open = false
        DispatchQueue.main.async { [weak self] in
            guard let self, self.live != nil else {
                gate.signal()
                return
            }
            open = true
            self.send(type: type, payload: payload, on: self.live) { gate.signal() }
        }
        if gate.wait(timeout: .now() + 30) == .timedOut { return false }
        return open
    }

    private func sendTracked(type: String, payload: [String: String]) -> Bool {
        let gate = DispatchSemaphore(value: 0)
        var open = false
        DispatchQueue.main.async { [weak self] in
            guard let self, self.live != nil else {
                gate.signal()
                return
            }
            open = true
            self.send(type: type, payload: payload, on: self.live) { [weak self] in
                self?.largeWindow.release()
            }
            gate.signal()
        }
        gate.wait()
        return open
    }

    /// Waits for the folder to go quiet, but pushes at most FolderSync.maxWaitSeconds after the first change,
    /// so a folder that keeps changing still syncs.
    func armFolderDebounce() {
        folderDebounce?.cancel()
        let now = Date().timeIntervalSince1970
        let first = folderDebounceSince ?? now
        folderDebounceSince = first
        let delay = FolderSync.debounceDelay(quiet: Double(StageFive.folderQuietMs) / 1000, firstAt: first, now: now)
        let work = DispatchWorkItem { [weak self] in
            guard let self else { return }
            guard self.folderFlags.live() else { return }
            DispatchQueue.main.async { [weak self] in
                self?.folderDebounceSince = nil
                self?.pushFolder()
            }
        }
        folderDebounce = work
        folderPartQueue.asyncAfter(deadline: .now() + delay, execute: work)
    }
}
