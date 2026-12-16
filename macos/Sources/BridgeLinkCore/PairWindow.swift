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
