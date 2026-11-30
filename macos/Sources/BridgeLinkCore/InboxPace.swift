import Foundation

/// Gates list publishes to at most 10 a second of the caller's clock.
/// The Mac model calls this from InboxBoard.accept, which is the sms_new path.
public final class InboxPace {
    public private(set) var published = 0
    public private(set) var hangsOver250ms = 0
    public var staged: [StageFive.Sms]?
    private var lastPublish: Int64 = -1

    public init() {}

    /// Records how long the real list update took. A hang is one update over 250 ms.
    public func note(_ elapsedMs: Int64) {
        if elapsedMs > 250 { hangsOver250ms += 1 }
    }

    /// True when the caller should assign the published array.
    public func due(_ nowMs: Int64) -> Bool {
        if lastPublish >= 0 && nowMs - lastPublish < 100 { return false }
        lastPublish = nowMs
        published += 1
        return true
    }
}
