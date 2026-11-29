import Foundation

/// The phone may only turn a Mac switch off. Pointer moves need Mac input to be on.
public enum RemoteSwitch {
    public static let onlyHere = "Turn this on from the phone."

    public static func allowOn(_ turningOn: Bool) -> Bool {
        !turningOn
    }

    public static func pointer(_ inputOn: Bool) -> Bool {
        inputOn
    }
}
