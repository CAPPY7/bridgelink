import Foundation

/// Pairing mode on the Mac. Off by default. "Pair new phone" opens it for two minutes.
/// It closes after the time, after one new phone pairs, or on Cancel. Saved-token reconnects never need it.
public struct PairWindow: Equatable {
    public static let lengthMs: Int64 = 120_000
    public private(set) var openUntil: Int64 = 0

    public init() {}

    public func isOpen(now: Int64) -> Bool {
        now < openUntil
    }

    public mutating func open(now: Int64) {
        openUntil = now + PairWindow.lengthMs
    }

    public mutating func close() {
        openUntil = 0
    }

    /// Whole seconds left, rounded up. 0 when closed.
    public func secondsLeft(now: Int64) -> Int {
        let left = openUntil - now
        if left <= 0 { return 0 }
        return Int((left + 999) / 1000)
    }
}

/// What the Mac does with a hello. Pure, so the order of the checks is tested on its own.
public enum HelloRoute: Equatable {
    /// A saved token matched: reconnect, pairing mode not needed.
    case token
    /// Pairing is closed and the hello has no valid token: drop it with no reply.
    case closed
    /// Pairing is open but the token is unknown: tell the phone it is not paired.
    case badToken
    /// Pairing is open and another match-code pairing is still running.
    case sasBusy
    /// Pairing is open: start a match-code exchange.
    case sasStart
    /// Pairing is open: check the PIN proof from the QR code.
    case pinProof

    public static func decide(tokenMatched: Bool, hasToken: Bool, hasProof: Bool, hasCommit: Bool, pairingOpen: Bool, sasBusy: Bool) -> HelloRoute {
        if tokenMatched { return .token }
        if !pairingOpen { return .closed }
        if hasToken { return .badToken }
        if !hasProof && hasCommit { return sasBusy ? .sasBusy : .sasStart }
        return .pinProof
    }
}

/// Words the Mac shows for pairing mode.
public enum PairWords {
    public static let closed = "Pairing is closed. Press Pair new phone to add a phone."
    public static let opened = "Pairing is open for 2 minutes. Scan the QR on the new phone."
    public static let timedOut = "Pairing closed after 2 minutes."
    public static let cancelled = "Pairing cancelled."
    public static let busy = "Another phone is pairing. Try again in a minute."
    public static let dropped = "Pairing is closed. A phone that is not paired tried to connect."

    public static func blocked(_ ip: String) -> String {
        "A device at \(ip) failed to connect 3 times. It is blocked for 1 minute."
    }
}

/// What the Mac says after Forget. It never claims other phones stay linked when none are left.
public enum ForgetWords {
    public static let all = "Forgot all phones. Press Pair new phone to add one again."
    public static let nothing = "No phone is paired. Press Pair new phone to add one."

    public static func tail(left: Int) -> String {
        if left <= 0 { return "No phones are paired now. Press Pair new phone to add one." }
        if left == 1 { return "1 other paired phone stays linked." }
        return "\(left) other paired phones stay linked."
    }

    public static func one(name: String, left: Int) -> String {
        let shown = name.trimmingCharacters(in: .whitespacesAndNewlines)
        return "Forgot \(shown.isEmpty ? "the phone" : shown). " + tail(left: left)
    }
}

/// The Devices card in plain words. Pure, so tests can check exactly what the owner sees.
public struct DevicesFace: Equatable {
    public enum State: Equatable { case noPhone, waiting, connected }
    public let state: State
    public let title: String
    public let tag: String
    public let line: String
    /// The phone that Forget phone and Rename act on. Nil means those buttons are hidden.
    public let targetId: String?
    public let showRing: Bool
    public let battery: String

    public var showForget: Bool { targetId != nil }
    public var showRename: Bool { targetId != nil }

    public static func make(connectedName: String?, phones: [(id: String, name: String)], liveDeviceId: String, battery: String) -> DevicesFace {
        if phones.isEmpty && connectedName == nil {
            return DevicesFace(state: .noPhone, title: "No phone paired", tag: "Not paired",
                               line: "Press Pair new phone, then scan the QR with the phone.",
                               targetId: nil, showRing: false, battery: "–")
        }
        let live = phones.first { $0.id == liveDeviceId }
        if let connectedName {
            return DevicesFace(state: .connected, title: connectedName, tag: "Connected",
                               line: "Encrypted link on this Wi-Fi.",
                               targetId: live?.id, showRing: true, battery: battery.isEmpty ? "–" : battery)
        }
        let target = live ?? (phones.count == 1 ? phones[0] : nil)
        let title = target?.name ?? "\(phones.count) paired phones"
        return DevicesFace(state: .waiting, title: title, tag: "Waiting for phone",
                           line: "Open BridgeLink on the phone, on the same Wi-Fi. It reconnects by itself.",
                           targetId: target?.id, showRing: false, battery: "Not connected")
    }
}
