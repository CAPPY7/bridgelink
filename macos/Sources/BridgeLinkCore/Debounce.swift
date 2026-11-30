import Foundation

/// Search boxes and the note box wait 250 ms after the last key.
public enum Debounce {
    public static let waitMs: Int64 = 250

    public static func ready(lastMs: Int64, nowMs: Int64) -> Bool {
        lastMs <= 0 || nowMs - lastMs >= waitMs
    }
}
