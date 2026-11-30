import Foundation

/// Which port the Mac listener uses, and how long to wait before trying again.
/// The port stays put unless the last error was "address already in use".
public enum ListenPlan {
    /// EADDRINUSE on macOS.
    public static let addressInUse: Int32 = 48

    /// Saved port, or 8787. Moves to the next port only after address-in-use.
    public static func port(saved: Int?, attempt: Int, lastError: Int32?) -> UInt16 {
        let base = clamp(saved)
        guard lastError == addressInUse else { return UInt16(base) }
        let step = max(1, attempt)
        let next = base + step
        if next > 65_535 { return UInt16(base) }
        return UInt16(next)
    }

    /// 1, 2, 4, 8, then 15 seconds, forever. There is no give-up while the network is up.
    public static func retryDelay(attempt: Int) -> Double {
        let n = max(1, attempt)
        if n >= 5 { return 15 }
        return Double(1 << (n - 1))
    }

    /// The listener keeps trying. A high attempt count is not a reason to stop.
    public static func givesUp(attempt: Int) -> Bool {
        _ = attempt
        return false
    }

    private static func clamp(_ saved: Int?) -> Int {
        guard let saved, saved >= 1, saved <= 65_535 else { return 8787 }
        return saved
    }
}
