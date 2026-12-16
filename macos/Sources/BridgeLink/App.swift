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

func savedLockInt(_ key: String, _ fallback: Int) -> Int {
    if UserDefaults.standard.object(forKey: key) == nil { return fallback }
    let value = UserDefaults.standard.integer(forKey: key)
    return value == 0 ? fallback : value
}

enum Phase: Equatable {
    case idle
    case listening
    case paired(String)
    case failed(String)
}

@MainActor
final class LinkModel: ObservableObject {
    let session = LinkSessionStore()
    let notes = NoteStore()
    let notify = NotifyStore()
    let media = MediaStore()
    let clipsArea = ClipStore()
    let photos = PhotoArea()
    let track = TrackStore()
    let fileArea = FileArea()
    let settings = SettingsArea()
    let sms = SmsArea()
    let loads = LoadBoard()
    var onStatus: (() -> Void)?
    var openWindow: (() -> Void)?
    var openSetup: (() -> Void)?
    var closeSetup: (() -> Void)?
    var macLevel = -1
    var macCharging = false
    var sawMacBattery = false
    var mediaWatch = false
    var mediaBusy = false
    let texts = InboxBoard()
    let toast = ToastStore()
    let folderFlags = FolderFlags()
    var folderStream: FSEventStreamRef?
    var folderWatchBox: FolderWatchBox?
    let folderSendQueue = DispatchQueue(label: "app.bridgelink.mac.folder-send", qos: .utility)
    let largeWindow = SendWindow()
    var folderDebounce: DispatchWorkItem?
    /// When the first unsent folder change happened (seconds since 1970), so a busy folder still syncs.
    var folderDebounceSince: Double?
    let six = SixHold()
    var pointerExplained = false
    let mirrorLive = MirrorLive()
    let photoGrid = PhotoGridModel()
    let auto = AutoScheduler()
    let thumbs = PhotoThumbCache()
    var retryFailures = 0
    var lastSearchMs: Int64 = 0
    var autoClock: DispatchSourceTimer?
    var mirrorClock: DispatchSourceTimer?
    /// var so tests can use a temporary folder.
    var sharedBox = SharedBox()
    let folderSink: FolderSink
    var beacon: LeaveBeacon?
    var linkGoneAt: Date?
    var leaveTimer: Timer?
    var lastMacNow = ""
    let fileCancel = CancelFlag()
    private var fileSends = 0
    /// The id of the file this Mac is sending now, so file_cancel from the phone can stop it.
    var outgoingId = ""
    /// Where-to-save answers for files from the phone (round feedback2).
    let saveChoice = SaveChoice()
    /// Open save panels, by file id, so a cancelled file closes its question.
    var savePanels: [String: NSSavePanel] = [:]
    /// Tests replace this. Nil shows the real save panel, except in screenshot and test runs.
    var pickSavePlace: ((_ id: String, _ name: String, _ done: @escaping (URL?) -> Void) -> Void)?
    var phoneLowAlerted = false
    var phoneFullAlerted = false
    var dropPanel: DropPanel?
    var haves: [String: Int] = [:]
    var haveWaiters: [String: (Int) -> Void] = [:]
    var lastEcho = ""
    var macFinder: DispatchSourceTimer?
    var pasteCount = 0
    var focusTicks = 0
    var sawFocus = false
    var lastFocus = false

    let files = MacFiles()

    var listener: NWListener?
    var listenerGen = 0
    var listenAttempt = 0
    var listenerReady = false
    var lastListenError: Int32?
    var pathMonitor: NWPathMonitor?
    var pinClock: DispatchSourceTimer?
    var silenceClock: DispatchSourceTimer?
    var lastRx = Date()
    var live: NWConnection?
    /// Last media command the window sent, for example "volume:50".
    var lastMedia = ""
    /// Message types this process asked send() to write. The socket may still be down.
    var sent: [String] = []
    /// Every connection that has not paired yet, by its own id. A newer one never replaces an older one.
    var pendingLinks: [UUID: NWConnection] = [:]
    /// The address of each waiting connection, for the per-address cap.
    var pendingIPs: [UUID: String] = [:]
    var pendingSet = PendingSet()
    var liveID = UUID()
    let queue = DispatchQueue(label: "app.bridgelink.mac")
    var book = DeviceBook()
    var pendingGate = PendingGate()
    var pendingCount = 0
    var liveDeviceId = ""
    var sasConnectionID: UUID?
    var sasPhoneCommit = ""
    var sasPhoneNonce = ""
    var sasMacNonce = ""
    var sasExpected = ""
    var sasName = "Phone"
    var sasMacConfirmed = false
    var sasPhoneCode: String?
    var sasFails = 0
    /// The code that was on screen when this Mac tapped Codes match. Empty until then.
    var sasConfirmedCode = ""
    var gate: PairingGate
    /// Pairing mode. Off by default; Pair new phone opens it for two minutes.
    var pairWindow = PairWindow()
    var lastClosedNoteMs: Int64 = 0
    /// Last time a blocked-address banner was shown, per address.
    var blockAlerted: [String: Int64] = [:]
    /// Tests set this to see Mac banners. swift test has no app bundle, so the real center cannot run there.
    var alertSink: ((MacAlert) -> Void)?
    /// Token hashes of phones this Mac forgot. Such a phone gets a clear "not paired" answer instead
    /// of a silent drop, so it stops retrying. Hashes only, never tokens. Capped at 50.
    var forgottenHashes: [String] = UserDefaults.standard.stringArray(forKey: "forgottenPhones") ?? []
    var gateStarted = Int64(Date().timeIntervalSince1970 * 1000)

    init() {
        folderSink = FolderSink(flags: folderFlags)
        // Pairing starts closed: this gate expired long ago, and no PIN is shown.
        gate = PairingGate(token: PairingGate.newToken(), now: 0)
        session.onPhase = { [weak self] in self?.refreshFolderWatchFromPhase() }
        fileArea.onFolder = { [weak self] in
            guard let self else { return }
            self.folderFlags.update(on: self.fileArea.folderOn, paused: self.fileArea.folderPaused)
            self.refreshFolderWatch()
        }
        pin = ""
        loadBook()
        let saved = HistoryFile.load(from: historyURL())
        if !saved.isEmpty {
            lines = saved
            publishHistory()
        }
        refreshAddresses()
        refreshMacBatteryLabel()
        OldMessages.dropSaved()
        if ProcessInfo.processInfo.environment["BRIDGELINK_SHOTS"] != nil { return }
        loadEasy()
        start()
        watchNetwork()
        armPinClock()
        armSilenceClock()
    }

    /// A fresh PIN. It also restarts the two-minute pairing window.
    func newPin() {
        let token = PairingGate.newToken()
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        pin = token
        pinLeft = 120
        gateStarted = now
        gate = PairingGate(token: token, now: now)
        pairWindow.open(now: now)
        session.pairingOpen = true
        if case .paired = phase {} else { phase = .listening }
        note("New PIN. Phones that are already paired stay linked.")
        toast.show("New PIN. Phones that are already paired stay linked.")
    }

    /// The Pair new phone button.
    func openPairing() {
        newPin()
        note(PairWords.opened)
        toast.show(PairWords.opened)
    }

    /// Cancel, the two-minute timeout, or one new phone paired. The PIN stops working at once.
    func closePairing(_ why: String) {
        pairWindow.close()
        session.pairingOpen = false
        gate = PairingGate(token: PairingGate.newToken(), now: 0)
        pin = ""
        pinLeft = 0
        if let sid = sasConnectionID, sid != liveID {
            pendingLinks[sid]?.cancel()
            finishPending(sid)
        }
        clearSas()
        note(why)
        if why == PairWords.cancelled { toast.show("Pairing cancelled") }
    }

    func pairingIsOpen(now: Int64 = Int64(Date().timeIntervalSince1970 * 1000)) -> Bool {
        pairWindow.isOpen(now: now)
    }

    /// The Codes match button. It confirms only the match-code connection and only the code that was on screen.
    func confirmMatch(shown: String) {
        guard let sid = sasConnectionID, let connection = pendingLinks[sid] else {
            tell("No phone is waiting to match a code.")
            return
        }
        guard !sasExpected.isEmpty, !shown.isEmpty, constantTimeEquals(shown, sasExpected) else {
            sasMacConfirmed = false
            sasConfirmedCode = ""
            tell("The match code changed. Check both screens again.")
            return
        }
        sasMacConfirmed = true
        sasConfirmedCode = shown
        tell("This Mac confirmed \(shown). Confirm the same code on the phone.")
        finishSas(connection: connection, id: sid)
    }

    /// Forget phone. Acts on the phone on the link. Pressing it with nothing to forget does nothing,
    /// so History never fills with repeats.
    func forget() {
        let id = liveDeviceId
        guard !id.isEmpty || live != nil else { return }
        let name = book.devices.first { $0.id == id }?.name ?? ""
        if !id.isEmpty, let device = book.devices.first(where: { $0.id == id }) {
            rememberForgotten([device.tokenHash])
            book.forget(id: id)
            saveBook()
        }
        dropLiveAfterForget(tell: id)
        tell(ForgetWords.one(name: name, left: book.devices.count))
    }

    /// Tells the phone (when it is on the link) and closes the link after the message is out.
    /// A fresh liveID stops the close handler from adding "Phone disconnected" on top.
    func dropLiveAfterForget(tell id: String) {
        let link = live
        if let link, !id.isEmpty {
            send(type: "forget", payload: ["deviceId": id], on: link, done: { link.cancel() })
        } else {
            link?.cancel()
        }
        live = nil
        liveID = UUID()
        liveDeviceId = ""
        MacInput.releaseHeld()
        phase = .listening
    }

    func rememberForgotten(_ hashes: [String]) {
        var next = forgottenHashes.filter { !hashes.contains($0) } + hashes.filter { !$0.isEmpty }
        if next.count > 50 { next.removeFirst(next.count - 50) }
        forgottenHashes = next
        UserDefaults.standard.set(next, forKey: "forgottenPhones")
    }

    /// True when a phone is on the link. Otherwise one plain line, and nothing pretends it was sent.
    func phoneReady() -> Bool {
        if case .paired = phase, live != nil { return true }
        note(phoneList.isEmpty ? ForgetWords.nothing : "Your phone is not connected. Nothing was sent.")
        toast.show(ButtonWords.notConnected)
        return false
    }

    func toggleLogin() {
        do {
            if SMAppService.mainApp.status == .enabled {
                try SMAppService.mainApp.unregister()
            } else {
                try SMAppService.mainApp.register()
            }
            launchAtLogin = SMAppService.mainApp.status == .enabled
            toast.show(launchAtLogin ? "BridgeLink opens at login" : "BridgeLink does not open at login")
        } catch {
            tell("Login item failed. Move BridgeLink to Applications, then try again.")
        }
    }

    func quit() {
        stopFolderWatch()
        NSApp.terminate(nil)
    }

    func refreshFolderWatchFromPhase() {
        let up: Bool
        if case .paired = phase { up = true } else { up = false }
        folderFlags.setLinked(up)
        refreshFolderWatch()
        // A dropped link ends any file arriving from the phone. The partial stays for a resume.
        if !up && !fileArea.receiveId.isEmpty { clearReceive() }
        // Phone facts are only true while it is on the link. Old values must not stay on screen.
        if !up { clearPhoneFacts() }
        // An unfinished shared-folder file is dropped too; it restarts from the start next time.
        if !up {
            let box = sharedBox
            folderPartQueue.async { box.dropPartials() }
        }
    }

    func clearPhoneFacts() {
        if !phoneBattery.isEmpty { phoneBattery = "" }
        if phoneSignal != "Signal —" { phoneSignal = "Signal —" }
        // A page waiting for the phone (photos, texts) would spin forever. It shows Try again instead.
        for page in ["photos", "messages"] where loads.loading(page) { loads.fail(page) }
        if six.camOn {
            six.camOn = false
            six.camStatus = "The phone disconnected. The camera stopped."
        }
        if six.mirrorOn {
            six.mirrorOn = false
            mirrorLive.stoppedSharing()
            six.mirrorStatus = "The phone disconnected. The mirror stopped."
            stopMirrorClock()
        }
    }

    func refreshMacBatteryLabel() {
        if let sample = MacPower.sample() {
            macBattery = sample.charging ? "\(sample.level)% charging" : "\(sample.level)%"
        } else {
            macBattery = ""
        }
    }

    func showDesk() {
        openWindow?()
    }

    func mirrorLater() {
        showDesk()
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.3) {
            NotificationCenter.default.post(name: .bridgePage, object: DeskTab.mirror.rawValue)
        }
        note("Open Mirror in the window. Allow the screen on the phone when it asks.")
        toast.show(ButtonWords.mirrorOpen)
    }

    func sendDropped(_ urls: [URL]) {
        for url in urls {
            sendFile(url)
        }
    }

    func setMirror(_ on: Bool) {
        mirrorOn = on
        let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
        UserDefaults.standard.set(MirrorFlags.apply(flags, on), forKey: "flags")
        toast.show(ToastWords.mirror(on))
    }

    func setShowNotificationText(_ on: Bool) {
        showNotificationText = on
        UserDefaults.standard.set(on, forKey: "showNotificationText")
        toast.show(on ? "Notification text is on" : "Notification text is off")
    }

    func setClipboardMode(_ mode: String) {
        clipboardMode = mode
        UserDefaults.standard.set(mode, forKey: "clipboardMode")
        toast.show(mode == "off" ? "Clipboard from the phone is off" : mode == "auto" ? "Clipboard from the phone is automatic" : "Clipboard from the phone asks first")
    }

    func acceptClipboard() {
        let text = pendingClipboard
        pendingClipboard = ""
        guard !text.isEmpty else { return }
        applyClipboard(text)
        toast.show("Copied the phone clipboard")
    }

    func notifications() {
        UNUserNotificationCenter.current().getNotificationSettings { settings in
            if settings.authorizationStatus == .denied {
                Task { @MainActor in
                    if let url = URL(string: "x-apple.systempreferences:com.apple.Notifications-Settings.extension") {
                        NSWorkspace.shared.open(url)
                    }
                    self.note("Notifications are off. Turn them on for BridgeLink in System Settings.")
                    self.toast.show(ToastWords.macNotifications(false))
                }
                return
            }
            UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound]) { ok, _ in
                Task { @MainActor in
                    self.note(ok ? "Notifications allowed" : "Notifications were not allowed")
                    self.toast.show(ToastWords.macNotifications(ok))
                }
            }
        }
    }

    func sendDraft() {
        let text = draft.trimmingCharacters(in: .whitespacesAndNewlines)
        draft = ""
        guard !text.isEmpty else {
            toast.show("Write a note or a link first")
            return
        }
        guard phoneReady() else {
            draft = text
            return
        }
        send(type: "text", payload: ["body": text], on: live)
        note("Sent")
        toast.show("Sent")
    }

    /// One Home field. A single web link uses sendLink. Anything else uses sendDraft.
    func sendNoteOrLink() {
        let text = draft.trimmingCharacters(in: .whitespacesAndNewlines)
        if text.isEmpty {
            toast.show("Write a note or a link first")
            return
        }
        if NoteRoute.sendIsLink(text) {
            linkDraft = text
            draft = ""
            sendLink()
        } else {
            sendDraft()
        }
    }

    func sendLink() {
        guard let url = Transfers.acceptUrl(linkDraft) else {
            note("Only http and https links can be sent.")
            return
        }
        guard phoneReady() else { return }
        linkDraft = ""
        send(type: "link", payload: ["url": url], on: live)
        note("Sent a link")
        toast.show("Sent a link")
    }

    func openPendingLink() {
        guard let url = URL(string: pendingLink) else { return }
        pendingLink = ""
        NSWorkspace.shared.open(url)
        toast.show("Opened the link from the phone")
    }

    func pickFile() {
        let panel = NSOpenPanel()
        panel.canChooseFiles = true
        panel.canChooseDirectories = true
        panel.allowsMultipleSelection = true
        guard panel.runModal() == .OK else { return }
        for url in panel.urls { sendFile(url) }
    }

    func sendFile(_ url: URL) {
        guard case .paired = phase else {
            note("Connect and pair before sending")
            toast.show(ButtonWords.notConnected)
            return
        }
        toast.show(ButtonWords.sending(Transfers.sanitizeName(url.lastPathComponent)))
        fileCancel.on = false
        fileSends += 1
        fileSending = true
        loads.begin("files")
        let flag = fileCancel
        files.send(url: url, emit: { [weak self] type, payload, finished in
            Task { @MainActor in
                guard let self else {
                    finished()
                    return
                }
                // The phone can stop this file with file_cancel and its id.
                if type == "file_begin" { self.outgoingId = payload["id"] ?? "" }
                self.send(type: type, payload: payload, on: self.live, done: finished)
            }
        }, wait: { [weak self] id, fallback in
            let gate = DispatchSemaphore(value: 0)
            var value = fallback
            DispatchQueue.main.async {
                self?.waitHave(id: id, fallback: fallback) { got in
                    value = got
                    gate.signal()
                }
            }
            gate.wait()
            return value
        }, progress: { [weak self] pace in
            Task { @MainActor in
                guard let self else { return }
                // Round feedback2: progress updates the card only. It no longer adds History rows.
                self.transfer = pace
            }
        }, cancelled: {
            flag.on
        }, done: { [weak self] line in
            Task { @MainActor in
                guard let self else { return }
                self.fileSends = max(0, self.fileSends - 1)
                self.fileSending = self.fileSends > 0
                if line.localizedCaseInsensitiveContains("could not") || line.localizedCaseInsensitiveContains("fail") {
                    self.loads.fail("files")
                } else {
                    self.loads.ready("files")
                }
                if self.fileSends == 0 { self.outgoingId = "" }
                self.note(line)
                self.toast.show(ButtonWords.sendDone(line))
            }
        })
    }

    func waitHave(id: String, fallback: Int, done: @escaping (Int) -> Void) {
        if let known = haves.removeValue(forKey: id) {
            done(known)
            return
        }
        haveWaiters[id] = done
        DispatchQueue.main.asyncAfter(deadline: .now() + 0.8) { [weak self] in
            guard let self, let waiter = self.haveWaiters.removeValue(forKey: id) else { return }
            waiter(self.haves.removeValue(forKey: id) ?? fallback)
        }
    }

    func noteHave(id: String, offset: Int) {
        if let waiter = haveWaiters.removeValue(forKey: id) {
            waiter(offset)
        } else {
            haves[id] = offset
        }
    }

    func sendClipboard() {
        guard phoneReady() else { return }
        let board = NSPasteboard.general
        if pasteMarked(board) {
            note("Skipped a password-manager clipboard")
            toast.show("Skipped a password-manager clipboard")
            return
        }
        let text = board.string(forType: .string) ?? ""
        if !text.isEmpty && Features.sensitiveText(text) {
            note("Skipped sensitive clipboard")
            toast.show("Skipped sensitive clipboard")
            return
        }
        if text.isEmpty {
            if let image = board.data(forType: .png) ?? board.data(forType: .tiff), StageRules.imageFits(image.count) {
                let key = Features.echoKey(image.base64EncodedString())
                if lastEcho == key { return }
                lastEcho = key
                send(type: "clipboard_image", payload: ["data": image.base64EncodedString()], on: live)
                note("Sent a clipboard image")
                toast.show("Sent a clipboard image")
            }
            return
        }
        if Features.isEcho(lastEcho, text) { return }
        rememberClip(text)
        send(type: "clipboard", payload: ["body": text], on: live)
        note("Sent clipboard")
        toast.show("Sent clipboard")
    }

    func pasteMarked(_ board: NSPasteboard) -> Bool {
        let types = board.types ?? []
        let concealed = types.contains(NSPasteboard.PasteboardType("org.nspasteboard.ConcealedType"))
        let transient = types.contains(NSPasteboard.PasteboardType("org.nspasteboard.TransientType"))
        return StageRules.skipPasswordClip(concealed, transient, false)
    }

    func ring() {
        guard phoneReady() else { return }
        send(type: "ring", payload: ["flash": "0", "vibrate": "1"], on: live)
        note("Ringing the phone")
        toast.show(ButtonWords.ringing)
    }

    func stopRing() {
        guard phoneReady() else { return }
        send(type: "find_stop", payload: [:], on: live)
        note("Asked the phone to stop")
        toast.show(ButtonWords.ringStopped)
    }
}

