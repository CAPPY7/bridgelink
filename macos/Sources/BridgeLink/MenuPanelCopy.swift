import Foundation

/// The three lines on the menu-bar panel: battery, signal, latest notification.
enum MenuPanelCopy {
    /// The stored "no signal yet" value. It is shown as plain words.
    static let noSignal = "Signal —"

    static func battery(_ raw: String) -> String {
        raw.isEmpty ? "No phone battery" : raw
    }

    static func signal(_ raw: String) -> String {
        (raw.isEmpty || raw == noSignal) ? "No signal" : raw
    }

    static func latest(_ raw: String) -> String {
        raw.isEmpty ? "No notification yet" : raw
    }
}
