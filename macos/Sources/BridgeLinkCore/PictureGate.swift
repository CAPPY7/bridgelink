import Foundation

/// Pictures from a phone that is not the live pair are dropped.
public enum PictureGate {
    public static func allow(isLive: Bool) -> Bool {
        isLive
    }
}
