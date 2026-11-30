import Foundation

/// The phone may only turn a Mac switch off. Pointer moves need Mac input to be on.
public enum RemoteSwitch {
    public static let onlyHere = "Turn this on from the Mac."

    public static func allowOn(_ turningOn: Bool) -> Bool {
        !turningOn
    }

    /// Turning on from the phone is refused only while the Mac switch is off. The switch stays as it is.
    /// When the Mac switch is already on, an "on" from the phone is accepted and changes nothing.
    /// Turning off is always allowed.
    public static func apply(current: Bool, requested: Bool) -> (newValue: Bool, refused: Bool) {
        if requested && !current && !allowOn(requested) { return (current, true) }
        if requested && current { return (true, false) }
        return (requested, false)
    }

    public static func pointer(_ inputOn: Bool) -> Bool {
        inputOn
    }
}
