import Foundation

/// Sleep and lock pause the trackpad. They do not change the saved on/off choice.
public struct WakeTrack: Equatable {
    public var savedOn: Bool
    public var live: Bool

    public init(savedOn: Bool, live: Bool) {
        self.savedOn = savedOn
        self.live = live
    }

    public func paused() -> WakeTrack {
        WakeTrack(savedOn: savedOn, live: false)
    }

    public func resumed() -> WakeTrack {
        WakeTrack(savedOn: savedOn, live: savedOn)
    }

    public func userSet(_ on: Bool) -> WakeTrack {
        WakeTrack(savedOn: on, live: on)
    }
}
