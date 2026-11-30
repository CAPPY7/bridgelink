import Foundation

/// The Allow banner. The Mac window shows this text when the phone asks.
public enum TrackpadAsk {
    public static let banner = "Your phone wants to use the trackpad."
    public static let allow = "Allow"
    public static let notNow = "Not now"
    public static let accessibility = "Open Accessibility settings"
    public static let settingsURL = "x-apple.systempreferences:com.apple.preference.security?Privacy_Accessibility"

    public static func shows(_ ask: Bool) -> Bool { ask }
}

public struct TrackpadBanner: Equatable {
    public var ask: Bool
    public var saved: Bool

    public init(ask: Bool, saved: Bool) {
        self.ask = ask
        self.saved = saved
    }

    public var text: String { TrackpadAsk.shows(ask) ? TrackpadAsk.banner : "" }

    public func allow() -> TrackpadBanner {
        TrackpadBanner(ask: false, saved: true)
    }

    public func notNow() -> TrackpadBanner {
        TrackpadBanner(ask: false, saved: saved)
    }
}
