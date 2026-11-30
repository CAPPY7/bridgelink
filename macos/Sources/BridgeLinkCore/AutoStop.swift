import Foundation

/// Mirror, webcam, phone control and the trackpad stop when unused, or after a maximum time.
public enum AutoStop {
    public enum Decision: Equatable {
        case keep
        case warn
        case stopIdle
        case stopMax
    }

    /// idleMin 0 never stops for idle. maxMin 0 never stops for time.
    /// Warn is the last 60 seconds before a stop.
    public static func decide(nowMs: Int64, startedMs: Int64, lastUsedMs: Int64, idleMin: Int, maxMin: Int) -> Decision {
        if startedMs <= 0 { return .keep }
        let maxDecision = timeDecision(nowMs: nowMs, fromMs: startedMs, minutes: maxMin, stop: .stopMax)
        let idleFrom = lastUsedMs > 0 ? lastUsedMs : startedMs
        let idleDecision = timeDecision(nowMs: nowMs, fromMs: idleFrom, minutes: idleMin, stop: .stopIdle)
        if maxDecision == .stopMax { return .stopMax }
        if idleDecision == .stopIdle { return .stopIdle }
        if maxDecision == .warn || idleDecision == .warn { return .warn }
        return .keep
    }

    private static func timeDecision(nowMs: Int64, fromMs: Int64, minutes: Int, stop: Decision) -> Decision {
        if minutes <= 0 || fromMs <= 0 { return .keep }
        let limit = fromMs + Int64(minutes) * 60_000
        let left = limit - nowMs
        if left <= 0 { return stop }
        if left <= 60_000 { return .warn }
        return .keep
    }
}
