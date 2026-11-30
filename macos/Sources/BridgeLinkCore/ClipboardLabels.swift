import Foundation

/// Stored clipboard modes stay off, auto, and ask. The Mac shows Off, Auto, and Manual.
public enum ClipboardLabels {
    public static func label(_ stored: String?) -> String {
        switch stored?.trimmingCharacters(in: .whitespacesAndNewlines) {
        case "auto": return "Auto"
        case "ask": return "Manual"
        default: return "Off"
        }
    }
}
