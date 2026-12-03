import Foundation

/// The three lines on the menu-bar panel: battery, signal, latest notification.
enum MenuPanelCopy {
    static func battery(_ raw: String) -> String {
        raw.isEmpty ? "Phone —" : raw
    }

    static func signal(_ raw: String) -> String {
        raw.isEmpty ? "Signal —" : raw
    }

    static func latest(_ raw: String) -> String {
        raw.isEmpty ? "No notification yet" : raw
    }
}
