import Foundation

/// The Devices row for one phone. DeskPages reads this.
public enum DeviceLine {
    public static let connected = "Connected now"

    public static func status(phasePaired: Bool, liveId: String, deviceId: String, lastSeenMs: Int64, nowMs: Int64) -> String {
        if phasePaired && !liveId.isEmpty && liveId == deviceId {
            return connected
        }
        let seen = lastSeenMs > 0 ? lastSeenMs : 0
        return "Last seen \(seen)"
    }
}
