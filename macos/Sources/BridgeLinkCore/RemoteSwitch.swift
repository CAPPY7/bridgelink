import Foundation

/// The phone may only turn a Mac switch off. Pointer moves need Mac input to be on.
public enum RemoteSwitch {
    public static let onlyHere = "Turn this on from the Mac."

    public static func allowOn(_ turningOn: Bool) -> Bool {
        !turningOn
    }

    /// Turning on from the phone is refused. The switch stays as it is. Turning off is allowed.
    public static func apply(current: Bool, requested: Bool) -> (newValue: Bool, refused: Bool) {
        if requested && !allowOn(requested) { return (current, true) }
        return (requested, false)
    }

    public static func pointer(_ inputOn: Bool) -> Bool {
        inputOn
    }
}
