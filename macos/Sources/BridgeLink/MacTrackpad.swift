import AppKit
import BridgeLinkCore
import Foundation

/// Phone trackpad asks. The Mac switch is the only thing that turns control on.
enum MacTrackpad {
    @MainActor
    static func handle(_ model: LinkModel, _ envelope: ParsedEnvelope) -> Bool {
        switch envelope.type {
        case "input_ask":
            if model.trackpadOn {
                sendState(model)
            } else {
                model.trackpadAsk = true
                model.note("Your phone wants to use the trackpad.")
                sendState(model)
            }
            return true
        case "input":
            let wantOn = envelope.text("on") == "1"
            let decision = RemoteSwitch.apply(current: model.trackpadOn, requested: wantOn)
            if decision.refused {
                model.note(RemoteSwitch.onlyHere)
                model.send(type: "error", payload: ["code": "remote_switch", "switch": "input", "body": RemoteSwitch.onlyHere], on: model.live)
                sendState(model)
                return true
            }
            model.trackpadOn = decision.newValue
            let flags = UserDefaults.standard.string(forKey: "flags") ?? ""
            UserDefaults.standard.set(StageRules.setFlag(flags, "input", model.trackpadOn), forKey: "flags")
            model.note(model.trackpadOn ? "Phone trackpad is on" : "Phone trackpad is off")
            sendState(model)
            return true
        case "pointer":
            let trusted = MacInput.trusted()
            let route = TrackpadGate.route(kind: envelope.text("kind"), macOn: model.trackpadOn && !model.trackpadPaused, trusted: trusted)
            if route == .replyState {
                sendState(model)
                if !model.trackpadOn { model.note("Phone trackpad is off") }
                else { model.notePointerOnce() }
                return true
            }
            _ = MacInput.perform(
                kind: envelope.text("kind"),
                x: Int(envelope.text("x")) ?? 0,
                y: Int(envelope.text("y")) ?? 0,
                text: envelope.text("text")
            )
            model.auto.noteUse("Trackpad", nowMs: model.clockMs())
            return true
        default:
            return false
        }
    }

    @MainActor
    static func sendState(_ model: LinkModel) {
        let trusted = MacInput.trusted()
        model.send(type: "input_state", payload: [
            "mac": model.trackpadOn ? "1" : "0",
            "access": trusted ? "1" : "0",
        ], on: model.live)
    }

    @MainActor
    static func allow(_ model: LinkModel) {
        model.trackpadAsk = false
        model.setTrackpad(true)
    }

    @MainActor
    static func notNow(_ model: LinkModel) {
        model.trackpadAsk = false
        sendState(model)
        model.toast.show("Phone trackpad stays off")
    }
}
