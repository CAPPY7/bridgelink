import Foundation

/// One mapping from the link phase to connecting, connected, disconnected, or failed.
enum MacLinkFace {
    enum Look { case connecting, connected, disconnected, failed, notPaired }

    static func look(_ phase: Phase) -> Look {
        switch phase {
        case .paired: return .connected
        case .failed: return .failed
        case .listening: return .connecting
        case .idle: return .disconnected
        }
    }

    /// Same as look(_:), but a Mac with no paired phone says Not paired instead of Connecting forever.
    static func look(_ phase: Phase, paired: Int) -> Look {
        if case .paired = phase { return .connected }
        if case .failed = phase { return .failed }
        return paired <= 0 ? .notPaired : look(phase)
    }

    static func label(_ look: Look) -> String {
        switch look {
        case .connecting: return "Connecting"
        case .connected: return "Connected"
        case .disconnected: return "Disconnected"
        case .failed: return "Failed"
        case .notPaired: return "Not paired"
        }
    }

    static func explain(_ phase: Phase, host: String, port: UInt16) -> String {
        switch phase {
        case .paired:
            return "Encrypted link on this Wi-Fi."
        case .failed(let reason):
            let text = reason.trimmingCharacters(in: .whitespacesAndNewlines)
            return text.isEmpty ? "The link failed. Try again." : text
        case .listening:
            return "Open BridgeLink on your Android phone on the same Wi-Fi. This Mac is listening at \(host):\(port)."
        case .idle:
            return "Open BridgeLink on your Android phone on the same Wi-Fi."
        }
    }

    static func line(_ phase: Phase, host: String, port: UInt16) -> String {
        label(look(phase)) + ". " + explain(phase, host: host, port: port)
    }

    static let notPairedLine = "No phone is paired. Press Pair new phone on the Devices page."

    static func explain(_ phase: Phase, host: String, port: UInt16, paired: Int) -> String {
        if look(phase, paired: paired) == .notPaired { return notPairedLine }
        return explain(phase, host: host, port: port)
    }

    static func line(_ phase: Phase, host: String, port: UInt16, paired: Int) -> String {
        label(look(phase, paired: paired)) + ". " + explain(phase, host: host, port: port, paired: paired)
    }
}
