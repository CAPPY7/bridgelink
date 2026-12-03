import Foundation

/// Command-1 through Command-9, in sidebar order.
public enum ShortcutMap {
    public static let order = [
        "home", "notifications", "messages", "files", "clipboard",
        "shared", "mirror", "webcam", "photos",
    ]

    public static func page(_ key: String) -> String? {
        guard let index = Int(key), index >= 1, index <= order.count else { return nil }
        return order[index - 1]
    }

    /// Menu shortcuts that are not Command-1 through Command-9.
    public static func command(_ key: String) -> String? {
        if key == "," { return "settings" }
        if key == "w" { return "close" }
        return page(key)
    }
}
