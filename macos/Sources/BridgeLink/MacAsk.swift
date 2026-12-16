import AppKit
import BridgeLinkCore
import Foundation
import UserNotifications

/// 1.3.2: the Mac shows what the phone is doing.
/// A file arriving from the phone gets a progress card with Cancel. When the phone answers a camera,
/// screen, or photos ask (or starts its camera or screen itself) the Mac says so on the page and,
/// when it matters, with a notification.
extension LinkModel {
    // MARK: Incoming file card

    func startReceive(id: String, name: String, size: Int) {
        let now = clockMs()
        fileArea.receiveId = id
        fileArea.receiveName = name
        fileArea.receiveStartMs = now
        fileArea.receiveShownMs = now
        fileArea.receive = TransferPace.receiving(name: name, got: 0, total: Int64(max(0, size)), startedMs: now, nowMs: now)
        if AskWords.notifyReceive(size: size) {
            notifyDesk(AskWords.receivingTitle(name), AskWords.receivingBody)
        }
    }

    func onIncomingChunk(id: String, _ outcome: MacFiles.ChunkOutcome) {
        if outcome.ignored { return }
        if let line = outcome.line {
            note(line)
            if outcome.dropped {
                // Tell the phone to stop, so it does not keep sending a file nobody is saving.
                send(type: "file_cancel", payload: ["id": id], on: live)
                dropSaveQuestion(id: id)
                toast.show(line)
                if fileArea.receiveId == id { clearReceive() }
            }
            return
        }
        guard fileArea.receiveId == id else { return }
        let now = clockMs()
        let pace = TransferPace.receiving(
            name: outcome.name.isEmpty ? fileArea.receiveName : outcome.name,
            got: Int64(outcome.got),
            total: Int64(outcome.total),
            startedMs: fileArea.receiveStartMs,
            nowMs: now
        )
        let shown = fileArea.receive.label.isEmpty ? -1 : fileArea.receive.percent
        if TransferPace.showReceive(lastPercent: shown, percent: pace.percent, lastShownMs: fileArea.receiveShownMs, nowMs: now) {
            fileArea.receiveShownMs = now
            fileArea.receive = pace
        }
    }

    func finishReceive(id: String) {
        if fileArea.receiveId == id { clearReceive() }
    }

    /// The phone sent file_cancel for the file it was sending here.
    func phoneStoppedReceive(id: String) {
        guard fileArea.receiveId == id else { return }
        let name = fileArea.receiveName
        clearReceive()
        let line = name.isEmpty ? "The phone stopped sending the file." : "The phone stopped sending \(name)."
        note(line)
        toast.show(line)
    }

    /// Cancel on the receive card. The phone stops its send loop and clears its own row.
    func cancelReceive() {
        let id = fileArea.receiveId
        guard !id.isEmpty else { return }
        let name = fileArea.receiveName
        send(type: "file_cancel", payload: ["id": id], on: live)
        files.cancel(id: id)
        dropSaveQuestion(id: id)
        clearReceive()
        let line = name.isEmpty ? "Stopped the file from the phone." : "Stopped \(name) from the phone."
        note(line)
        toast.show(line)
    }

    func clearReceive() {
        fileArea.receiveId = ""
        fileArea.receiveName = ""
        fileArea.receive = TransferPace()
    }

    // MARK: Camera, screen, and photos answers

    /// Returns true when the phone's error was about an ask. Then the right page shows the reason.
    func handleAsk(code: String, feature: String, body: String) -> Bool {
        guard let reply = AskWords.reply(code: code, feature: feature, body: body) else { return false }
        switch reply.feature {
        case AskWords.camera:
            six.camStatus = reply.line
            if reply.stops { six.camOn = false }
        case AskWords.mirror:
            if reply.stops {
                six.mirrorOn = false
                mirrorLive.stoppedSharing()
                six.mirrorStatus = reply.line
            } else {
                mirrorLive.waitingForAllow()
                six.mirrorStatus = mirrorLive.line
            }
        case AskWords.photos:
            if reply.stops {
                photos.phoneSaysOff = true
                loads.ready("photos")
            }
        default:
            break
        }
        note(reply.line)
        if reply.notifies { notifyDesk(reply.title, reply.line) }
        return true
    }

    /// cam_state with on=1: the phone turned its camera on from its own screen.
    func phoneCameraOn(_ body: String) {
        let wasOn = six.camOn
        six.camOn = true
        if !body.isEmpty { six.camStatus = body }
        if !wasOn {
            note(AskWords.phoneCamTitle)
            notifyDesk(AskWords.phoneCamTitle, AskWords.phoneCamBody)
        }
    }

    /// mirror_on that this Mac did not ask for: the phone started sharing from its own screen.
    func phoneMirrorOn(wasOn: Bool) {
        guard !wasOn else { return }
        note(AskWords.phoneMirrorTitle)
        notifyDesk(AskWords.phoneMirrorTitle, AskWords.phoneMirrorBody)
    }

    /// A banner whose click opens the BridgeLink window. Tests and screenshot runs have no app bundle,
    /// so the notification center is skipped there and only the title is kept for the test to read.
    func notifyDesk(_ title: String, _ body: String) {
        six.lastNote = title
        if ProcessInfo.processInfo.environment["BRIDGELINK_SHOTS"] != nil || Bundle.main.bundleIdentifier == nil { return }
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.userInfo = ["desk": "1"]
        let request = UNNotificationRequest(identifier: "ask-" + UUID().uuidString, content: content, trigger: nil)
        UNUserNotificationCenter.current().add(request)
    }
}
