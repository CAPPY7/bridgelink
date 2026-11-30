import Foundation

/// The last 300 log lines, kept in memory for the local diagnostics file. Nothing is uploaded.
public enum DiagRing {
    private static let lock = NSLock()
    private static var lines: [String] = []
    public static let cap = 300

    public static func add(_ line: String) {
        let clean = line.replacingOccurrences(of: "\n", with: " ")
        if clean.isEmpty { return }
        lock.lock()
        lines.append(clean)
        if lines.count > cap { lines.removeFirst(lines.count - cap) }
        lock.unlock()
    }

    public static func text() -> String {
        lock.lock()
        let copy = lines
        lock.unlock()
        if copy.isEmpty { return "" }
        return "\nlog\n" + copy.joined(separator: "\n") + "\n"
    }

    public static func reset() {
        lock.lock()
        lines.removeAll()
        lock.unlock()
    }
}
