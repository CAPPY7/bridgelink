import Foundation

/// The Mac switch is the real permission. The phone can ask, but it cannot turn the Mac on.
public enum TrackpadGate {
    public enum Route: Equatable {
        case perform
        case replyState
    }

    public static func state(macOn: Bool, trusted: Bool) -> (ready: Bool, missing: [String]) {
        var missing: [String] = []
        if !macOn { missing.append("mac") }
        if !trusted { missing.append("access") }
        return (missing.isEmpty, missing)
    }

    /// A pointer is performed only when the Mac switch is on and Accessibility is allowed.
    public static func route(kind: String, macOn: Bool, trusted: Bool) -> Route {
        _ = kind
        return state(macOn: macOn, trusted: trusted).ready ? .perform : .replyState
    }
}
