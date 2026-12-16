import AppKit
import BridgeLinkCore
import Foundation
import Network

enum ClipFile {
    static func url() -> URL { store("clip-history.txt") }

    static func load() -> [StageFour.Clip] {
        guard let raw = try? Data(contentsOf: url()),
              let key = ClipHistory.key(),
              let plain = ClipHistory.open(raw, key),
              let text = String(data: plain, encoding: .utf8) else { return [] }
        return StageFour.decodeClips(text)
    }

    static func save(_ clips: [StageFour.Clip]) {
        guard let key = ClipHistory.key(),
              let sealed = ClipHistory.seal(Data(StageFour.encodeClips(clips).utf8), key) else { return }
        try? sealed.write(to: url(), options: .atomic)
    }

    static func clear() {
        try? FileManager.default.removeItem(at: url())
    }
}

private func store(_ name: String) -> URL {
    let dir = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask).first
        ?? URL(fileURLWithPath: NSTemporaryDirectory())
    let folder = dir.appendingPathComponent("BridgeLink", isDirectory: true)
    try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
    return folder.appendingPathComponent(name)
}

extension LinkModel {
    func loadEasy() {
        let markerSet = UserDefaults.standard.bool(forKey: "clipPlainCleaned")
        let marker = ClipHistory.startupCleanup(fileURL: ClipFile.url(), historyOn: clipHistoryOn, markerSet: markerSet)
        UserDefaults.standard.set(marker, forKey: "clipPlainCleaned")
        clips = ClipFile.load()
        dropOldListFile()
        refreshBeacon()
        loadFive()
    }

    func rememberClip(_ text: String) {
        guard ClipHistory.shouldWrite(clipHistoryOn, text) else { return }
        clips = StageFour.add(clips, text, Features.sensitiveText(text), nowMs())
        ClipFile.save(clips)
    }

    func clearClipHistory() {
        clips = []
        ClipFile.clear()
        toast.show("Clipboard history cleared")
    }

    func dropOldListFile() {
        let url = store("inbox.txt")
        try? FileManager.default.removeItem(at: url)
    }

    func pinClip(_ id: String) {
        let on = !(clips.first { $0.id == id }?.pinned ?? false)
        clips = StageFour.pin(clips, id, on)
        ClipFile.save(clips)
        toast.show(on ? "Pinned" : "Unpinned")
    }

    func deleteClip(_ id: String) {
        clips = StageFour.delete(clips, id)
        ClipFile.save(clips)
        toast.show("Deleted from clipboard history")
    }

    func armLeaveLock() {
        guard lockOn, !atDesk else { return }
        if linkGoneAt == nil { linkGoneAt = Date() }
        leaveTimer?.invalidate()
        leaveTimer = Timer.scheduledTimer(withTimeInterval: 1, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.tickLeaveLock() }
        }
    }

    func tickLeaveLock() {
        guard let linkGoneAt else { return }
        let gone = Int64(Date().timeIntervalSince(linkGoneAt) * 1000)
        let delay = Int64(StageFour.delaySeconds(lockDelay)) * 1000
        let linkUp = live != nil
        if !MacLeave.shouldLock(lockOn, atDesk, linkUp, gone, delay) {
            if linkUp || !lockOn || atDesk { clearLeaveLock() }
            return
        }
        clearLeaveLock()
        Task.detached { [weak self] in
            let line = MacLock.lock()
            await MainActor.run { self?.note(line) }
        }
    }

    func clearLeaveLock() {
        leaveTimer?.invalidate()
        leaveTimer = nil
        linkGoneAt = nil
    }

    func useClip(_ id: String) {
        guard let clip = clips.first(where: { $0.id == id }) else { return }
        NSPasteboard.general.clearContents()
        NSPasteboard.general.setString(clip.text, forType: .string)
        tell("Copied from history")
    }

    func sendMedia(_ raw: String) {
        lastMedia = raw
        guard case .paired = phase else {
            note("Connect and pair before sending")
            toast.show(ButtonWords.notConnected)
            return
        }
        guard let parts = StageFour.splitCommand(raw) else {
            note("That media button is not supported")
            return
        }
        send(type: "media", payload: ["action": parts.action, "volume": parts.volume], on: live)
        note("Sent a media command")
        toast.show("Sent a media command")
    }

    func pollMacMedia() {
        let open = mediaWatch
        let paired: Bool
        if case .paired = phase { paired = true } else { paired = false }
        guard MediaWatch.shouldPoll(open, paired, mediaBusy) else { return }
        mediaBusy = true
        Task.detached { [weak self] in
            let sample = MacMedia.now()
            await MainActor.run {
                guard let self else { return }
                self.mediaBusy = false
                let stillOpen = self.mediaWatch
                let stillPaired: Bool
                if case .paired = self.phase { stillPaired = true } else { stillPaired = false }
                guard MediaWatch.shouldPoll(stillOpen, stillPaired, false) else { return }
                let line = StageFour.nowLine(sample.title, sample.artist, sample.playing == "1")
                if line == self.lastMacNow { return }
                self.lastMacNow = line
                self.nowPlaying = line
                self.send(type: "media_now", payload: [
                    "title": sample.title,
                    "artist": sample.artist,
                    "playing": sample.playing,
                    "volume": sample.volume,
                ], on: self.live)
            }
        }
    }

    func setLock(on: Bool) {
        lockOn = on
        refreshBeacon()
        pushLock()
        toast.show(on ? "Lock when the phone leaves is on" : "Lock when the phone leaves is off")
    }

    func setDesk(_ on: Bool) {
        atDesk = on
        pushLock()
        note(on ? "At the desk. The Mac will not lock." : "Leaving the desk can lock the Mac.")
        toast.show(on ? "At the desk. The Mac will not lock." : "Leaving the desk can lock the Mac.")
    }

    func pushLock() {
        let body = StageFour.formatSetup(on: lockOn, far: lockFar, delay: lockDelay, desk: atDesk)
        guard let setup = StageFour.parseSetup(body) else { return }
        lockFar = setup.far
        lockDelay = setup.delay
        UserDefaults.standard.set(lockOn, forKey: "lockOn")
        UserDefaults.standard.set(atDesk, forKey: "atDesk")
        UserDefaults.standard.set(lockFar, forKey: "lockFar")
        UserDefaults.standard.set(lockDelay, forKey: "lockDelay")
        guard case .paired = phase else {
            note(lockOn ? "Lock when you leave is on. Pair the phone so it can watch the signal." : "Lock when you leave is off.")
            toast.show(lockOn ? "Lock when you leave is on" : "Lock when you leave is off")
            return
        }
        send(type: "lock_setup", payload: ["body": body], on: live)
        toast.show(lockOn ? "Lock when you leave is on" : "Lock when you leave is off")
        note(lockOn ? "Lock when you leave is on. This Mac never unlocks itself from the phone." : "Lock when you leave is off.")
    }

    func handleEasy(_ envelope: ParsedEnvelope, _ connection: NWConnection) -> Bool {
        switch envelope.type {
        case "media":
            if let watch = MediaWatch.command(envelope.text("action")) {
                mediaWatch = watch.action == "watch"
                if mediaWatch { pollMacMedia() }
                return true
            }
            let action = envelope.text("action")
            let volume = envelope.text("volume")
            let connection = connection
            Task.detached { [weak self] in
                let line = MacMedia.perform(action, volume)
                let sample = MacMedia.now()
                await MainActor.run {
                    guard let self else { return }
                    self.note(line)
                    self.nowPlaying = StageFour.nowLine(sample.title, sample.artist, sample.playing == "1")
                    self.send(type: "media_now", payload: [
                        "title": sample.title,
                        "artist": sample.artist,
                        "playing": sample.playing,
                        "volume": sample.volume,
                    ], on: connection)
                }
            }
            return true
        case "media_now":
            nowPlaying = StageFour.nowLine(envelope.text("title"), envelope.text("artist"), envelope.text("playing") == "1")
            nowArt = envelope.text("art")
            if let level = VolumeStep.parse(envelope.text("volume")) { volumeText = String(level) }
            note(nowPlaying)
            return true
        case "lock":
            guard LeaveLock.allow(lockOn, StageFour.lockRequest(envelope.text("reason"))) else {
                note(lockOn ? "Ignored a request to unlock. BridgeLink never unlocks the Mac." : "Lock when you leave is off.")
                return true
            }
            Task.detached { [weak self] in
                let line = MacLock.lock()
                await MainActor.run {
                    self?.note(line)
                }
            }
            return true
        case "lock_setup":
            guard let setup = StageFour.parseSetup(envelope.text("body")) else {
                note("Lock settings were not understood")
                return true
            }
            let kept = StageFour.keepOwnSwitch(lockOn, atDesk, setup)
            lockFar = kept.far
            lockDelay = kept.delay
            UserDefaults.standard.set(lockFar, forKey: "lockFar")
            UserDefaults.standard.set(lockDelay, forKey: "lockDelay")
            refreshBeacon()
            note("Updated the walk-away distance and wait. The switch stays as you set it.")
            return true
        default:
            return false
        }
    }

    func refreshBeacon() {
        if lockOn {
            if beacon == nil { beacon = LeaveBeacon() }
            beacon?.start()
        } else {
            beacon?.stop()
        }
    }

    private func nowMs() -> Int64 {
        Int64(Date().timeIntervalSince1970 * 1000)
    }
}
