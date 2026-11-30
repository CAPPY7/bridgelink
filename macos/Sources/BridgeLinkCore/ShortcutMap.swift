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
}
