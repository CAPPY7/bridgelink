import AppKit
import BridgeLinkCore
import Foundation
import Network
import Security

extension LinkModel {
    func startMirror() {
        guard phoneReady() else {
            six.mirrorStatus = "Connect your phone first. Then press Start mirror."
            toast.show(ButtonWords.notConnected)
            return
        }
        let picture = StageSix.quality(six.quality)
        six.mirrorOn = true
        six.picW = picture.width
        six.picH = picture.height
        mirrorLive.mirrorOn(nowMs: clockMs())
        six.mirrorStatus = mirrorLive.line
        toast.show("Starting Mirror. Allow the screen on the phone.")
        armMirrorWatch()
        send(type: "mirror_start", payload: ["quality": StageSix.qualityName(six.quality)], on: live)
        six.pump.onNeedKey = { [weak self] in
            Task { @MainActor in
                self?.send(type: "mirror_key", payload: [:], on: self?.live)
            }
        }
    }

    func stopMirror() {
        guard StageSix.stopWhenClosed(false) else { return }
        six.mirrorOn = false
        mirrorLive.stoppedSharing()
        six.mirrorStatus = mirrorLive.line
        toast.show("Mirror stopped")
        stopMirrorClock()
        send(type: "mirror_stop", payload: [:], on: live)
    }

    func startCamera() {
        guard phoneReady() else {
            six.camStatus = "Connect your phone first. Then press Start camera."
            toast.show(ButtonWords.notConnected)
            return
        }
        six.camOn = true
        six.camStatus = "Asking the phone for the camera."
        toast.show("Asking the phone for the camera")
        send(type: "cam_start", payload: [
            "facing": StageSix.facing(six.facing),
            "zoom": String(StageSix.zoom(six.zoom)),
            "flash": StageSix.flashOn(six.facing, six.flash) ? "1" : "0",
            "mic": six.mic ? "1" : "0",
        ], on: live)
    }

    func stopCamera() {
        six.camOn = false
        six.camStatus = "Camera is off."
        toast.show("Camera is off")
        send(type: "cam_stop", payload: [:], on: live)
    }

    func updateCamera() {
        guard six.camOn else { return }
        let facing = StageSix.facing(six.facing)
        let zoom = StageSix.zoom(six.zoom)
        let flash = StageSix.flashOn(facing, six.flash)
        six.facing = facing
        six.zoom = zoom
        six.flash = flash
        send(type: "cam_set", payload: [
            "facing": facing,
            "zoom": String(zoom),
            "flash": flash ? "1" : "0",
            "mic": six.mic ? "1" : "0",
        ], on: live)
    }

    func sendControl(_ kind: String, _ x: Int, _ y: Int, _ x2: Int, _ y2: Int, _ text: String) {
        guard let tap = StageSix.control(kind, x, y, x2, y2, text) else {
            note("That touch was not sent.")
            return
        }
        send(type: "control", payload: [
            "kind": tap.kind,
            "x": String(tap.x),
            "y": String(tap.y),
            "x2": String(tap.x2),
            "y2": String(tap.y2),
            "text": tap.text,
        ], on: live)
        six.controlOn = true
        auto.noteUse("Phone control", nowMs: clockMs())
    }

    func handleSix(_ envelope: ParsedEnvelope, _ connection: NWConnection) -> Bool {
        switch envelope.type {
        case "mirror_stop":
            six.mirrorOn = false
            mirrorLive.stoppedSharing()
            stopMirrorClock()
            // The phone says why it stopped, for example "Screen sharing stopped on the phone."
            let why = envelope.text("body")
            six.mirrorStatus = why.isEmpty ? mirrorLive.line : why
            return true
        case "mirror_on":
            let wasOn = six.mirrorOn
            let w = Int(envelope.text("w")) ?? six.picW
            let h = Int(envelope.text("h")) ?? six.picH
            if w > 0 { six.picW = w }
            if h > 0 { six.picH = h }
            six.mirrorOn = true
            if !mirrorLive.sawFrame { mirrorLive.mirrorOn(nowMs: clockMs()) }
            six.mirrorStatus = mirrorLive.line
            armMirrorWatch()
            phoneMirrorOn(wasOn: wasOn)
            return true
        case "mirror_error":
            mirrorLive.failedDecode()
            six.mirrorStatus = mirrorLive.line
            return true
        case "cam_stop":
            six.camOn = false
            let why = envelope.text("body")
            six.camStatus = why.isEmpty ? "The phone stopped the camera." : why
            return true
        case "cam_state":
            let body = envelope.text("body")
            if envelope.text("on") == "1" {
                phoneCameraOn(body)
                return true
            }
            if !body.isEmpty { six.camStatus = body }
            return true
        default:
            return false
        }
    }
}
