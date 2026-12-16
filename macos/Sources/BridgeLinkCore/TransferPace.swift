import Foundation

/// File send progress. MacFiles.send and the phone's send loop build this.
public struct TransferPace: Equatable {
    public var percent: Int
    public var label: String
    public var failed: Bool
    public var done: Bool
    public var speed: String
    public var left: String
    public var sizeLine: String
    /// "28 MB left" (round feedback2: show how much is still to go).
    public var remaining: String = ""

    public init(
        percent: Int = 0,
        label: String = "",
        failed: Bool = false,
        done: Bool = false,
        speed: String = "",
        left: String = "",
        sizeLine: String = ""
    ) {
        self.percent = percent
        self.label = label
        self.failed = failed
        self.done = done
        self.speed = speed
        self.left = left
        self.sizeLine = sizeLine
    }

    /// "12 MB of 40 MB · 28 MB left" under the bar.
    public var amountLine: String {
        [sizeLine, remaining].filter { !$0.isEmpty }.joined(separator: " · ")
    }

    /// Percent, speed, and time left on one line. The send card shows this next to Cancel.
    public var detail: String {
        var parts = ["\(percent)%"]
        if !speed.isEmpty { parts.append(speed) }
        if !left.isEmpty { parts.append(left) }
        return parts.joined(separator: " · ")
    }

    public static func from(line: String) -> TransferPace? {
        guard let range = line.range(of: #"(\d{1,3})%"#, options: .regularExpression) else { return nil }
        let digits = line[range].dropLast()
        let percent = min(100, Int(digits) ?? 0)
        let failed = line.localizedCaseInsensitiveContains("fail") || line.localizedCaseInsensitiveContains("could not")
        return TransferPace(percent: percent, label: line, failed: failed, done: percent >= 100 && !failed)
    }

    /// Byte counts from the real send loop. `startedMs` and `nowMs` are the caller's clock.
    public static func advance(name: String, sent: Int64, total: Int64, startedMs: Int64, nowMs: Int64, failed: Bool = false) -> TransferPace {
        let percent: Int
        if total <= 0 {
            percent = 0
        } else {
            percent = Int(min(100, (sent * 100) / total))
        }
        let elapsed = max(0, nowMs - startedMs)
        let speed = speedText(sent: sent, elapsedMs: elapsed)
        let left = leftText(sent: sent, total: total, elapsedMs: elapsed)
        let done = percent >= 100 && !failed
        var pace = TransferPace(
            percent: percent,
            label: "Sending \(name) — \(percent)%",
            failed: failed,
            done: done,
            speed: speed,
            left: left,
            sizeLine: sizeText(sent: sent, total: total)
        )
        pace.remaining = remainingText(sent: sent, total: total)
        return pace
    }

    /// The same numbers for a file the phone is sending to this Mac. Only the label differs.
    public static func receiving(name: String, got: Int64, total: Int64, startedMs: Int64, nowMs: Int64) -> TransferPace {
        var pace = advance(name: name, sent: got, total: total, startedMs: startedMs, nowMs: nowMs)
        pace.label = "Receiving \(name) — \(pace.percent)%"
        return pace
    }

    /// Redraw the receive card when the percent moves or once a second, not on every 32 KB chunk.
    public static func showReceive(lastPercent: Int, percent: Int, lastShownMs: Int64, nowMs: Int64) -> Bool {
        if lastPercent < 0 || percent != lastPercent { return true }
        return nowMs - lastShownMs >= 1_000
    }

    public static func speedText(sent: Int64, elapsedMs: Int64) -> String {
        if elapsedMs <= 0 || sent < 0 { return "" }
        let perSec = Double(sent) / (Double(elapsedMs) / 1000.0)
        if perSec >= 1_000_000 {
            return String(format: "%.1f MB/s", perSec / 1_000_000.0)
        }
        if perSec >= 1_000 {
            return String(format: "%.0f KB/s", perSec / 1_000.0)
        }
        return String(format: "%.0f B/s", perSec)
    }

    public static func leftText(sent: Int64, total: Int64, elapsedMs: Int64) -> String {
        if total <= 0 || elapsedMs <= 0 { return "" }
        if sent >= total { return "0 s left" }
        if sent <= 0 { return "" }
        let rate = Double(sent) / (Double(elapsedMs) / 1000.0)
        if rate <= 0 { return "" }
        let seconds = Int((Double(total - sent) / rate).rounded())
        if seconds >= 90 { return "\(max(1, seconds / 60)) min left" }
        return "\(max(1, seconds)) s left"
    }

    public static func remainingText(sent: Int64, total: Int64) -> String {
        if total <= 0 { return "" }
        return "\(bytes(max(0, total - sent))) left"
    }

    public static func sizeText(sent: Int64, total: Int64) -> String {
        if total <= 0 { return "" }
        return "\(bytes(sent)) of \(bytes(total))"
    }

    private static func bytes(_ value: Int64) -> String {
        let n = Double(max(0, value))
        if n >= 1_000_000 { return String(format: "%.1f MB", n / 1_000_000.0) }
        if n >= 1_000 { return String(format: "%.0f KB", n / 1_000.0) }
        return "\(Int(n)) B"
    }
}
