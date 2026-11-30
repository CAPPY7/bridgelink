import Foundation

/// Coalesces list updates to at most 10 publishes a second of simulated time.
public final class InboxPace {
    public private(set) var published = 0
    public private(set) var hangsOver250ms = 0
    private var lastPublish: Int64 = -1
    private var held = 0

    public init() {}

    /// One message. A publish happens at most once per 100 ms.
    public func ingest(nowMs: Int64) {
        let started = DispatchTime.now().uptimeNanoseconds
        held += 1
        if lastPublish < 0 || nowMs - lastPublish >= 100 {
            published += 1
            held = 0
            lastPublish = nowMs
        }
        let elapsedMs = (DispatchTime.now().uptimeNanoseconds &- started) / 1_000_000
        if elapsedMs > 250 { hangsOver250ms += 1 }
    }
}
