import Combine
import Foundation

/// Mirror page text. "Picture is live" only after a decoded frame is on screen.
public final class MirrorLive: ObservableObject {
    public static let starting = "Starting…"
    public static let live = "Picture is live"
    public static let waiting = "No picture yet. Waiting for the phone."
    public static let stopped = "The phone stopped sharing."
    public static let failed = "The picture could not be shown."
    public static let asking = "Tap Allow on your phone to share its screen."

    @Published public private(set) var line: String = starting
    public private(set) var sawFrame = false
    public private(set) var askKey = false
    private var onAt: Int64 = 0
    private var lastAsk: Int64 = 0
    private var armed = false
    private var asked = false

    public init() {}

    public func mirrorOn(nowMs: Int64) {
        onAt = nowMs
        armed = true
        sawFrame = false
        askKey = false
        lastAsk = 0
        asked = false
        line = Self.starting
    }

    /// The phone is showing its Allow screen. Keep saying so until a frame arrives.
    public func waitingForAllow() {
        guard armed, !sawFrame else { return }
        asked = true
        line = Self.asking
    }

    public func frame(nowMs: Int64) {
        _ = nowMs
        sawFrame = true
        askKey = false
        line = Self.live
    }

    /// Call about once a second. Asks for a keyframe 2s after start, then at most every 5s.
    public func tick(nowMs: Int64) {
        askKey = false
        guard armed, !sawFrame else { return }
        if asked {
            line = Self.asking
        } else if nowMs - onAt >= 5_000 {
            line = Self.waiting
        }
        if nowMs - onAt >= 2_000 && (lastAsk == 0 || nowMs - lastAsk >= 5_000) {
            askKey = true
            lastAsk = nowMs
        }
    }

    public func failedDecode() {
        line = Self.failed
    }

    public func stoppedSharing() {
        sawFrame = false
        armed = false
        asked = false
        onAt = 0
        line = Self.stopped
    }
}
