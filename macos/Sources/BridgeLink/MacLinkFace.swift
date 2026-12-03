import Foundation

/// One mapping from the link phase to connecting, connected, disconnected, or failed.
enum MacLinkFace {
    enum Look { case connecting, connected, disconnected, failed }

    static func look(_ phase: Phase) -> Look {
        switch phase {
        case .paired: return .connected
        case .failed: return .failed
        case .listening: return .connecting
        case .idle: return .disconnected
        }
    }

    static func label(_ look: Look) -> String {
        switch look {
        case .connecting: return "Connecting"
        case .connected: return "Connected"
        case .disconnected: return "Disconnected"
        case .failed: return "Failed"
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
}
