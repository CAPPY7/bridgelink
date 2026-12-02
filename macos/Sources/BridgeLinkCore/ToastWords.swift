import Foundation

/// Words for the Mac toast. Each tap on a switch or button says what happened.
public enum ToastWords {
    public static let seconds: Double = 2.6
    public static let macFolderOff = "Turn on Shared Folder on the Mac too. Open BridgeLink, Shared Folder, and turn it on."

    public static func macNotifications(_ allowed: Bool) -> String {
        allowed ? "Notifications are on" : "Notifications are off. Turn them on in System Settings."
    }

    public static func mirror(_ on: Bool) -> String {
        on ? "Notification mirroring is on" : "Notification mirroring is off"
    }

    public static func dismiss(sent: Bool) -> String {
        sent ? "Dismissed on the phone" : "No phone notification to dismiss yet"
    }
}
