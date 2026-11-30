import Foundation

/// Empty, loading, and error sentences. Pages use these words.
public enum EmptyCopy {
    public static let photos = "No photos yet"
    public static let messages = "No messages yet"
    public static let files = "No files yet"
    public static let notifications = "No notifications yet"
    public static let clipboard = "No clipboard items yet"
    public static let loading = "Loading…"
    public static let failed = "Something went wrong. Try again."

    public static func line(_ page: String, empty: Bool, failedPage: Bool) -> String {
        if failedPage { return failed }
        if !empty { return "" }
        switch page {
        case "photos": return photos
        case "messages": return messages
        case "files": return files
        case "notifications": return notifications
        case "clipboard": return clipboard
        default: return "Nothing here yet"
        }
    }
}
