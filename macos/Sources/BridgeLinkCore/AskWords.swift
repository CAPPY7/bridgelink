import Foundation

/// What the Mac says when the phone answers an ask (camera, screen, photos) or starts one itself.
/// The phone sends an `error` with a `code` and a `feature`. Plain logic, so tests can run it.
public enum AskWords {
    public struct Reply: Equatable {
        public let feature: String
        public let line: String
        /// The Mac should stop waiting: turn the camera or mirror state off.
        public let stops: Bool
        /// Worth a Mac notification, because you may be looking at another page or app.
        public let notifies: Bool
        public let title: String
    }

    public static let camera = "camera"
    public static let mirror = "mirror"
    public static let photos = "photos"

    public static let phoneCamTitle = "Your phone turned on its camera"
    public static let phoneCamBody = "Open BridgeLink, then Webcam, to see it."
    public static let phoneMirrorTitle = "Your phone is sharing its screen"
    public static let phoneMirrorBody = "Open BridgeLink, then Mirror, to see it."
    public static let waitLine = "Tap Allow on your phone."
    public static let photosOff = "Phone photos are off on the phone. On the phone, open BridgeLink, then Settings, and turn on Phone photos."

    /// The phone's feature field. Older phones only sent a sentence, so read that too.
    public static func feature(_ field: String, body: String) -> String {
        let clean = field.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if clean == "camera" || clean == "cam" { return camera }
        if clean == "mirror" || clean == "screen" { return mirror }
        if clean == "photos" { return photos }
        if body.contains("show this phone's screen") { return mirror }
        if body.contains("use this phone's camera") { return camera }
        return ""
    }

    /// nil means this error is not about an ask, and the old handling applies.
    public static func reply(code: String, feature field: String, body: String) -> Reply? {
        let feature = feature(field, body: body)
        if feature.isEmpty { return nil }
        let line = body.isEmpty ? fallback(code, feature) : body
        switch code {
        case "ask_wait":
            return Reply(feature: feature, line: waitLine, stops: false, notifies: false, title: "")
        case "denied":
            return Reply(feature: feature, line: line, stops: true, notifies: true, title: "Your phone said no")
        case "feature_off":
            return Reply(feature: feature, line: line, stops: true, notifies: true, title: offTitle(feature))
        default:
            return nil
        }
    }

    public static func offTitle(_ feature: String) -> String {
        switch feature {
        case camera: return "The camera is off on your phone"
        case mirror: return "Screen share is off on your phone"
        case photos: return "Phone photos are off on your phone"
        default: return "Check your phone"
        }
    }

    public static func receivingTitle(_ name: String) -> String {
        "Receiving \(name)"
    }

    public static let receivingBody = "From your phone. Open BridgeLink to see the progress."

    /// Only a big file gets a notification. Small files finish before you could look.
    public static func notifyReceive(size: Int) -> Bool {
        size >= 20 * 1024 * 1024
    }

    private static func fallback(_ code: String, _ feature: String) -> String {
        if code == "denied" { return "The phone said no." }
        if feature == photos { return photosOff }
        return "Turn it on in BridgeLink Settings on the phone."
    }
}
