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
    func handle(_ data: Data, connection: NWConnection, id: UUID, pending: Bool) {
        guard let envelope = try? EnvelopeCodec.parse(data) else { return }
        // Ignore old relay messages and old rule messages. They are never sent.
        if OldMessages.ignore(envelope.type) { return }
        lastRx = Date()
        if envelope.type == "hello" {
            let now = Int64(Date().timeIntervalSince1970 * 1000)
            let token = envelope.text("token")
            let proof = envelope.text("proof")
            let name = envelope.text("name").isEmpty ? "Phone" : envelope.text("name")
            let ip = Self.endpointHost(connection)
            let device = token.isEmpty ? nil : book.match(token: token)
            if device == nil, !token.isEmpty, forgottenHashes.contains(sha256Hex(token)) {
                // A phone this Mac forgot. Tell it once, so it stops retrying and shows "pair again".
                send(type: "error", payload: ["code": "bad_token", "body": "This Mac forgot this phone. Pair again."],
                     on: connection, done: { connection.cancel() })
                finishPending(id)
                DiagRing.add("hello result=forgotten ip=\(ip)")
                return
            }
            let sasBusy = sasConnectionID.map { $0 != id && pendingLinks[$0] != nil } ?? false
            let route = HelloRoute.decide(
                tokenMatched: device != nil,
                hasToken: !token.isEmpty,
                hasProof: !proof.isEmpty,
                hasCommit: !envelope.text("commit").isEmpty,
                pairingOpen: pairingIsOpen(now: now),
                sasBusy: sasBusy
            )
            switch route {
            case .token:
                guard let device else { return }
                if promote(connection, id: id, name: device.name, token: token, deviceId: device.id) {
                    book.touch(id: device.id, now: now)
                    saveBook()
                }
                DiagRing.add("hello result=token ok")
            case .closed:
                // No reply and no prompt. A stranger learns nothing. The token itself is never logged.
                if !token.isEmpty {
                    failFrom(ip: ip, now: now)
                    DiagRing.add("hello result=bad_token ip=\(ip)")
                } else {
                    DiagRing.add("hello result=closed ip=\(ip)")
                }
                connection.cancel()
                finishPending(id)
                if now - lastClosedNoteMs > 30_000 {
                    lastClosedNoteMs = now
                    note(PairWords.dropped)
                }
            case .badToken:
                failFrom(ip: ip, now: now)
                send(type: "error", payload: ["code": "bad_token", "body": "This phone is not paired"], on: connection)
                DiagRing.add("hello result=bad_token ip=\(ip)")
                connection.cancel()
                finishPending(id)
                note("Rejected an unknown phone. Paired phones stay linked.")
            case .sasBusy:
                send(type: "error", payload: ["code": "pair_busy", "body": PairWords.busy], on: connection)
                connection.cancel()
                finishPending(id)
                note("A second phone tried to pair during a match code. It was refused.")
            case .sasStart:
                let macNonce = UUID().uuidString.replacingOccurrences(of: "-", with: "")
                sasConnectionID = id
                sasPhoneCommit = envelope.text("commit")
                sasMacNonce = macNonce
                sasPhoneNonce = ""
                sasName = name
                sasExpected = ""
                sasMacConfirmed = false
                sasConfirmedCode = ""
                sasPhoneCode = nil
                sasFails = 0
                matchCode = ""
                send(type: "sas", payload: ["commit": sasCommit(macNonce)], on: connection)
                note("Phone started a match. The code appears after both sides commit.")
            case .pinProof:
                let expected = pairingProof(pin: pin, fingerprint: fingerprint)
                if !proof.isEmpty && gate.observe(matched: constantTimeEquals(expected, proof), now: now) {
                    pairNew(connection, id: id, name: name, now: now)
                } else {
                    failFrom(ip: ip, now: now)
                    send(type: "error", payload: ["code": "bad_proof", "body": "Wrong or expired PIN"], on: connection)
                    connection.cancel()
                    finishPending(id)
                    note("Rejected a PIN. Paired phones stay linked.")
                }
            }
            return
        }
        if envelope.type == "sas_reveal" && pending {
            guard id == sasConnectionID else { return }
            let revealed = envelope.text("nonce")
            if !sasRevealMatches(commit: sasPhoneCommit, nonce: revealed) {
                send(type: "error", payload: ["code": "bad_code", "body": "The other side changed its code"], on: connection)
                connection.cancel()
                clearSas()
                finishPending(id)
                note("The phone changed its code. Paired phones stay linked.")
                return
            }
            sasPhoneNonce = revealed
            send(type: "sas_reveal", payload: ["nonce": sasMacNonce], on: connection)
            let code = sasCode(macFingerprint: fingerprint, phoneNonce: revealed, macNonce: sasMacNonce)
            if code != sasExpected {
                // A new code on screen: an earlier Codes match tap does not carry over.
                sasMacConfirmed = false
                sasConfirmedCode = ""
            }
            sasExpected = code
            matchCode = sasExpected
            note("Match code \(sasExpected). Tap Codes match on both screens.")
            return
        }
        if envelope.type == "sas_confirm" && pending {
            guard id == sasConnectionID else { return }
            sasPhoneCode = envelope.text("code")
            finishSas(connection: connection, id: id)
            return
        }
        guard !pending, liveID == id else {
            send(type: "error", payload: ["code": "pair_first", "body": "Pair first"], on: connection)
            return
        }
        switch envelope.type {
        case "text":
            note(envelope.text("body"))
            notify("Note from the phone", envelope.text("body"))
        case "clipboard":
            let text = envelope.text("body")
            if clipboardMode == "off" {
                note("Ignored clipboard from the phone")
                return
            }
            if clipboardMode == "ask" || looksSensitive(text) {
                pendingClipboard = text
                note(looksSensitive(text) ? "Sensitive clipboard is waiting" : "Clipboard is waiting")
                notify("Clipboard from the phone", "Open BridgeLink to accept it")
                return
            }
            applyClipboard(text)
        case "ping":
            send(type: "pong", payload: [:], on: connection)
        case "link":
            if let url = Transfers.acceptUrl(envelope.text("url")) {
                if linksAlways, let open = URL(string: url) {
                    NSWorkspace.shared.open(open)
                    note("Opened a link from the phone")
                } else {
                    pendingLink = url
                    note("Link from the phone. Open it only if you trust it.")
                    notify("Link from the phone", "Open BridgeLink to open it")
                }
            } else {
                note("Refused a link that is not http or https")
            }
        case "clipboard_image":
            if clipboardMode == "off" {
                note("Ignored clipboard from the phone")
                break
            }
            guard let data = Data(base64Encoded: envelope.text("data")), StageRules.imageFits(data.count) else {
                note("Skipped a clipboard image")
                break
            }
            let board = NSPasteboard.general
            board.clearContents()
            board.setData(data, forType: .png)
            note("Clipboard image updated")
        case "notify_dismiss":
            removeNote(key: envelope.text("key"))
            if lastNotifyKey == envelope.text("key") { lastNotifyKey = "" }
            note("The phone dismissed a notification")
        case "dnd":
            if envelope.text("label") == "mac" { break }
            if envelope.text("need") == "1" {
                phonePause = false
                note("Allow Do Not Disturb access on the phone. Open Settings, then Special app access, then Do Not Disturb access, and turn BridgeLink on.")
                break
            }
            let reply = envelope.text("on") == "1"
            phoneQuiet = reply
            phonePause = DndFollow.shown(guess: phonePause, reply: reply)
            if dndSync {
                note(phoneQuiet ? "Phone is in Do Not Disturb. Banners stay quiet." : "Phone left Do Not Disturb")
            }
        case "file_begin":
            let fileId = envelope.text("id")
            if envelope.text("dest") == "folder" {
                if !folderFlags.allows() {
                    send(type: "file_cancel", payload: ["id": fileId], on: live)
                    break
                }
                folderSink.begin(fileId, envelope.text("path"), Int(envelope.text("size")) ?? -1) { [weak self] ok in
                    guard let self else { return }
                    if ok {
                        self.send(type: "file_have", payload: ["id": fileId, "offset": "0"], on: self.live)
                        self.note("Receiving a shared file")
                    } else {
                        self.send(type: "file_cancel", payload: ["id": fileId], on: self.live)
                    }
                }
                break
            }
            let from = Int(envelope.text("from")) ?? 0
            let scan = envelope.text("scan") == "1" || envelope.text("scan") == "true"
            let size = Int(envelope.text("size")) ?? -1
            let shownName = Transfers.sanitizeName(envelope.text("name"))
            files.begin(id: fileId, name: envelope.text("name"), size: size, from: from, scan: scan) { [weak self] line, have in
                Task { @MainActor in
                    self?.send(type: "file_have", payload: ["id": fileId, "offset": String(have)], on: self?.live)
                    self?.note(line)
                    if line.hasPrefix("Receiving") {
                        self?.startReceive(id: fileId, name: shownName, size: size)
                        // Round feedback2: ask where to save at once. Scans keep their auto-open folder.
                        if !scan { self?.askSaveLocation(id: fileId, name: shownName) }
                    }
                }
            }
        case "file_chunk":
            if folderSink.has(envelope.text("id")) {
                let fileId = envelope.text("id")
                let offset = Int(envelope.text("offset")) ?? -1
                let raw = envelope.text("data")
                folderSink.chunk(fileId, offset, raw) { [weak self] line in
                    guard let self else { return }
                    if let line {
                        self.note(line)
                    } else {
                        let added = Data(base64Encoded: raw)?.count ?? 0
                        if offset >= 0 {
                            self.send(type: "file_have", payload: ["id": fileId, "offset": String(offset + added)], on: self.live)
                        }
                    }
                }
                break
            }
            let chunkId = envelope.text("id")
            files.chunkTracked(id: chunkId, offset: Int(envelope.text("offset")) ?? -1, base64: envelope.text("data")) { [weak self] outcome in
                Task { @MainActor in self?.onIncomingChunk(id: chunkId, outcome) }
            }
        case "file_end":
            if folderSink.has(envelope.text("id")) {
                folderSink.finish(envelope.text("id"), envelope.text("sha256"), sharedBox) { [weak self] line in
                    self?.note(line)
                }
                break
            }
            let endId = envelope.text("id")
            files.finish(id: endId, sha256: envelope.text("sha256")) { [weak self] line, url, opened in
                Task { @MainActor in
                    guard let self else { return }
                    self.finishReceive(id: endId)
                    if let url {
                        self.placeReceived(id: endId, url: url, line: line, opened: opened)
                    } else {
                        self.dropSaveQuestion(id: endId)
                        self.note(line)
                        self.toast.show(line)
                        self.notify("File from the phone", line)
                    }
                }
            }
        case "file_cancel":
            if folderSink.has(envelope.text("id")) { folderSink.drop(envelope.text("id")) }
            files.cancel(id: envelope.text("id"))
            dropSaveQuestion(id: envelope.text("id"))
            if fileArea.receiveId == envelope.text("id") {
                phoneStoppedReceive(id: envelope.text("id"))
            } else if !outgoingId.isEmpty, outgoingId == envelope.text("id"), fileSending {
                // Round feedback2: Cancel on the phone stops the file this Mac is sending, on both sides.
                fileCancel.on = true
                toast.show(ButtonWords.phoneStopped)
            } else {
                note("File cancelled")
            }
        case "file_have":
            noteHave(id: envelope.text("id"), offset: Int(envelope.text("offset")) ?? 0)
        case "find_mac":
            startFindMac()
        case "find_stop":
            stopFindMac()
            note("Find stopped")
        case "notify":
            let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
            guard Features.enabled(flags, "notify", fallback: false) else { return }
            if phoneQuiet && dndSync {
                note("Notification held while the phone is in Do Not Disturb")
                return
            }
            let app = envelope.text("app")
            if StageRules.appBlocked(UserDefaults.standard.string(forKey: "notifyOff") ?? "", app) { return }
            lastNotifyKey = envelope.text("key")
            canReply = envelope.text("reply") == "1"
            let shown = Features.notificationShown(
                app: envelope.text("app"),
                title: envelope.text("title"),
                body: envelope.text("body"),
                unlocked: macUnlocked(),
                showText: showNotificationText
            )
            postNote(key: envelope.text("key"), title: shown.title, body: shown.body, reply: canReply)
            latestNote = shown.title
            note("Notification from the phone")
        case "otp":
            let otpFlags = UserDefaults.standard.string(forKey: "flags") ?? ""
            guard Features.enabled(otpFlags, "otp", fallback: false) else { return }
            copyConcealed(envelope.text("body"))
            note("Copied a code. It will clear in a minute.")
        case "battery":
            if envelope.text("label") == "mac" { break }
            let level = envelope.text("level")
            let levelInt = Int(level) ?? -1
            let charging = envelope.text("charging") == "1"
            if StageRules.fullBattery(level: levelInt, alreadyAlerted: phoneFullAlerted) {
                phoneFullAlerted = true
                notify("Phone is fully charged", "The phone battery is at 100%.")
            }
            if levelInt < 100 { phoneFullAlerted = false }
            if Features.lowBattery(level: levelInt, charging: charging, alreadyAlerted: phoneLowAlerted) {
                phoneLowAlerted = true
                notify("Phone battery is low", "The phone battery is at \(level)%.")
            }
            if levelInt > 15 || charging { phoneLowAlerted = false }
            if level.isEmpty {
                phoneBattery = ""
            } else {
                let chargingText = charging ? ", charging" : ""
                phoneBattery = "Phone battery \(level)%\(chargingText)"
            }
            onStatus?()
        case "signal":
            let bars = Int(envelope.text("bars")) ?? 0
            phoneSignal = SignalRules.words(bars)
        case "call":
            let callFlags = UserDefaults.standard.string(forKey: "flags") ?? ""
            guard Features.enabled(callFlags, "calls", fallback: false) else { break }
            let key = envelope.text("key")
            let stable = key.isEmpty ? "call" : key
            if envelope.text("state") == "ended" {
                removeNote(key: stable)
                note("The call ended")
                break
            }
            let label = envelope.text("label")
            postCall(key: stable, title: label.isEmpty ? "Incoming call" : label)
            note(label.isEmpty ? "Incoming call" : label)
        case "photo_page":
            applyPhotoPage(envelope.text("offset"), envelope.text("ids"), envelope.text("more") == "1")
        case "photo_thumb":
            applyPhotoThumb(envelope.text("id"), envelope.text("name"), envelope.text("data"))
        case "forget":
            // Only the phone on this link can forget itself. Before 1.3.2 a "deviceId" here could
            // remove any other saved phone. The phone app never sends one.
            let forgotten = liveDeviceId
            if !forgotten.isEmpty {
                book.forget(id: forgotten)
            }
            saveBook()
            live?.cancel()
            live = nil
            liveDeviceId = ""
            phase = .listening
            MacInput.releaseHeld()
            note("The phone forgot this Mac")
        case "error":
            let body = envelope.text("body")
            let code = envelope.text("code")
            if handleAsk(code: code, feature: envelope.text("feature"), body: body) { break }
            if code == "remote_switch" || !body.isEmpty {
                note(body)
                if body.contains("show this phone's screen") { six.mirrorStatus = body }
                if body.contains("use this phone's camera") { six.camStatus = body }
            }
        default:
            if handleSix(envelope, connection) { break }
            if handleFive(envelope, connection) { break }
            if handleEasy(envelope, connection) { break }
            note(envelope.type)
            send(type: "error", payload: ["code": "unsupported_type", "body": "Unsupported"], on: connection)
        }
    }

    /// Makes a waiting connection the live link. Looks the id up in the waiting list, so a newer
    /// connection never blocks an older one. Returns false when it did not happen.
    @discardableResult
    func promote(_ connection: NWConnection, id: UUID, name: String, token: String, deviceId: String, firstPair: Bool = false) -> Bool {
        guard promoteAllowed(connection, id: id, deviceId: deviceId) else { return false }
        live?.cancel()
        liveID = id
        live = connection
        liveDeviceId = deviceId
        finishPending(id)
        phase = .paired(name)
        clearLeaveLock()
        send(type: "paired", payload: ["token": token, "deviceId": deviceId], on: connection)
        send(type: ConnectHello.ok, payload: [:], on: connection)
        send(type: "mac_awake", payload: [:], on: connection)
        lastRx = Date()
        // Before 1.3.4 every reconnect wrote "Paired with ...". Now only a new phone gets that line.
        note(firstPair ? "Paired with \(name)" : "\(name) connected again")
        // A new link always gets the battery, even when it did not change since the last link.
        // Before 1.1.8 a phone that was quit and opened again never saw the Mac battery.
        sawMacBattery = BatteryResend.sawAfterNewLink()
        sendMacBattery()
        startFive()
        return true
    }

    /// The checks promote makes, without changing anything except refusing a busy second phone.
    func promoteAllowed(_ connection: NWConnection, id: UUID, deviceId: String) -> Bool {
        guard pendingSet.contains(id.uuidString) || liveID == id else { return false }
        if !SecondPhone.allow(liveDeviceId, deviceId, live != nil && liveID != id) {
            send(type: "error", payload: ["code": "busy", "body": "Another phone is connected"], on: connection)
            connection.cancel()
            finishPending(id)
            note("Another phone tried to connect. This one stays paired.")
            return false
        }
        return true
    }

    /// A new phone passed the PIN or the match code. It is saved only when it can really become the live link.
    func pairNew(_ connection: NWConnection, id: UUID, name: String, now: Int64) {
        guard promoteAllowed(connection, id: id, deviceId: "") else { return }
        let issued = UUID().uuidString.replacingOccurrences(of: "-", with: "")
        let device = book.remember(name: name, token: issued, now: now)
        guard promote(connection, id: id, name: name, token: issued, deviceId: device.id, firstPair: true) else {
            book.forget(id: device.id)
            return
        }
        saveBook()
        closePairing("Pairing closed. \(name) was added.")
        postAlert(MacAlert(
            id: "newphone-" + device.id,
            title: "New phone paired",
            body: "\(name) can now use this Mac. If this was not you, remove it.",
            category: MacAlert.newPhone,
            info: [MacAlert.deviceKey: device.id]
        ))
    }

    func finishSas(connection: NWConnection, id: UUID) {
        guard id == sasConnectionID else { return }
        let confirmed = sasMacConfirmed && !sasConfirmedCode.isEmpty && constantTimeEquals(sasConfirmedCode, sasExpected)
        let decision = sasDecision(macConfirmed: confirmed, phoneCode: sasPhoneCode, expected: sasExpected)
        switch decision {
        case .waitForMac:
            note("The phone confirmed. Tap Codes match on this Mac if the codes are the same.")
        case .accept:
            let name = sasName
            clearSas()
            pairNew(connection, id: id, name: name, now: Int64(Date().timeIntervalSince1970 * 1000))
        case .reject:
            sasFails += 1
            if sasFails >= 3 {
                failFrom(ip: Self.endpointHost(connection), now: Int64(Date().timeIntervalSince1970 * 1000))
                send(type: "error", payload: ["code": "bad_code", "body": "The match codes did not agree"], on: connection)
                connection.cancel()
                clearSas()
                finishPending(id)
                note("Match codes did not agree. Paired phones stay linked.")
            } else {
                sasPhoneCode = nil
                note("Those codes do not match. Look at both screens.")
            }
        }
    }

    /// One failed try from an address. A banner shows only when this starts a block, and at most
    /// once every 30 minutes per address, so a forgotten phone that keeps retrying is not noisy.
    func failFrom(ip: String, now: Int64) {
        guard pendingGate.fail(ip: ip, now: now) else { return }
        DiagRing.add("blocked ip=\(ip)")
        note(PairWords.blocked(ip))
        if let last = blockAlerted[ip], now - last < 30 * 60_000 { return }
        blockAlerted[ip] = now
        postAlert(MacAlert(id: "blocked-" + ip, title: "Blocked a device", body: PairWords.blocked(ip), category: "", info: [:]))
    }

    func clearSas() {
        sasConnectionID = nil
        sasPhoneCode = nil
        sasMacConfirmed = false
        sasConfirmedCode = ""
        sasExpected = ""
        matchCode = ""
    }

    func loadBook() {
        guard let data = UserDefaults.standard.data(forKey: "devices"),
              let decoded = try? JSONDecoder().decode([PairedDevice].self, from: data) else { return }
        book = DeviceBook(devices: decoded)
        publishPairs()
    }

    func saveBook() {
        if let data = try? JSONEncoder().encode(book.devices) {
            UserDefaults.standard.set(data, forKey: "devices")
        }
        publishPairs()
    }

    func publishPairs() {
        pairedSummary = book.devices.map(\.name).joined(separator: ", ")
        phoneList = book.devices
    }

    func applyClipboard(_ text: String) {
        let board = NSPasteboard.general
        board.clearContents()
        board.setString(text, forType: .string)
        lastEcho = Features.echoKey(text)
        rememberClip(text)
        note("Clipboard updated")
        notify("Clipboard from the phone", "Clipboard updated")
    }

    func copyConcealed(_ text: String) {
        guard !text.isEmpty else { return }
        let board = NSPasteboard.general
        board.clearContents()
        board.setString(text, forType: .string)
        board.setString("", forType: NSPasteboard.PasteboardType("org.nspasteboard.ConcealedType"))
        lastEcho = Features.echoKey(text)
        DispatchQueue.main.asyncAfter(deadline: .now() + 60) {
            if NSPasteboard.general.string(forType: .string) == text {
                NSPasteboard.general.clearContents()
            }
        }
    }

}
