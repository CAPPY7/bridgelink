import Foundation

/// The activity row the Mac window shows. No "in" or "out" codes. A real clock time.
public enum HistoryWords {
    public static func row(line: String, at: TimeInterval, now: Date = Date()) -> String {
        let when = clock(at, now: now)
        let text = line.trimmingCharacters(in: .whitespacesAndNewlines)
        if text.hasPrefix("Saved "), let folder = savedFolder(text) {
            let name = StageFour.fileTitle(text)
            let size = sizeSuffix(text)
            let place = "Saved in \(folder)"
            let middle = size.isEmpty ? "From the phone · \(place)" : "From the phone · \(place) · \(size)"
            return "\(name)\n\(middle) · \(when)"
        }
        return "\(plain(text))\n\(when)"
    }

    /// Extracts the folder from "Saved report.pdf in Desktop" or "Saved report.pdf in Downloads/BridgeLink · 12 KB".
    public static func savedFolder(_ line: String) -> String? {
        var text = line.trimmingCharacters(in: .whitespacesAndNewlines)
        guard text.hasPrefix("Saved ") else { return nil }
        text = String(text.dropFirst(6))
        guard let inRange = text.range(of: " in ", options: .backwards) else { return nil }
        var tail = String(text[inRange.upperBound...])
        if let dot = tail.range(of: " · ") {
            tail = String(tail[..<dot.lowerBound])
        }
        tail = tail.trimmingCharacters(in: .whitespacesAndNewlines)
        return tail.isEmpty ? nil : tail
    }

    /// Drops a stored direction code. Ordinary sentences are left alone.
    public static func plain(_ line: String) -> String {
        if line.hasPrefix("out ") { return "To the phone " + String(line.dropFirst(4)) }
        if line.hasPrefix("in ") { return "From the phone " + String(line.dropFirst(3)) }
        return line
    }

    public static func bytes(_ count: Int) -> String {
        if count <= 0 { return "" }
        if count < 1024 { return "\(count) B" }
        let kb = Double(count) / 1024
        if kb < 1024 {
            return kb < 10 ? String(format: "%.1f KB", kb) : String(format: "%.0f KB", kb)
        }
        let mb = kb / 1024
        if mb < 1024 {
            return mb < 10 ? String(format: "%.1f MB", mb) : String(format: "%.0f MB", mb)
        }
        return String(format: "%.1f GB", mb / 1024)
    }

    public static func clock(_ at: TimeInterval, now: Date) -> String {
        let date = Date(timeIntervalSince1970: at)
        let delta = now.timeIntervalSince(date)
        if delta >= 0 && delta < 60 { return "Just now" }
        if delta >= 60 && delta < 3600 { return "\(Int(delta / 60)) min ago" }
        let time = timeFormatter.string(from: date)
        if Calendar.current.isDateInToday(date) { return "Today, \(time)" }
        if Calendar.current.isDateInYesterday(date) { return "Yesterday, \(time)" }
        return dayFormatter.string(from: date)
    }

    private static func sizeSuffix(_ line: String) -> String {
        guard let mark = line.range(of: " · ") else { return "" }
        let tail = String(line[mark.upperBound...])
        if tail.contains("B") { return tail }
        return ""
    }

    private static let timeFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "h:mm a"
        return formatter
    }()

    private static let dayFormatter: DateFormatter = {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "MMM d, h:mm a"
        return formatter
    }()
}
