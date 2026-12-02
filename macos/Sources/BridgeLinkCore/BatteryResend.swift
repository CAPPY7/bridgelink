import Foundation

/// The Mac battery is only sent when it changes. A new link resets that memory so the phone always gets it once.
public enum BatteryResend {
    public static func sawAfterNewLink() -> Bool { false }
}
