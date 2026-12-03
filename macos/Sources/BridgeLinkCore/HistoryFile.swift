import Foundation

/// Activity lines saved on disk. The file is JSON. It is not a secret store.
/// 1.1.8: each line has a time, and lines older than 24 hours delete themselves.
public enum HistoryFile {
    public static let keepSeconds: TimeInterval = 24 * 60 * 60
    public static let cap = 200

    public struct Entry: Codable, Equatable {
        public var at: TimeInterval
        public var line: String

        public init(at: TimeInterval, line: String) {
            self.at = at
            self.line = line
        }
    }

    /// Lines newer than 24 hours, newest first.
    public static func load(from url: URL, now: Date = Date()) -> [String] {
        entries(from: url, now: now).map(\.line)
    }

    public static func entries(from url: URL, now: Date = Date()) -> [Entry] {
        guard let data = try? Data(contentsOf: url) else { return [] }
        let cutoff = now.timeIntervalSince1970 - keepSeconds
        if let saved = try? JSONDecoder().decode([Entry].self, from: data) {
            return Array(saved.filter { $0.at >= cutoff }.prefix(cap))
        }
        // A file from 1.1.7 or older has no times. Its lines are as old as the file.
        if let old = try? JSONDecoder().decode([String].self, from: data) {
            let stamp = ((try? FileManager.default.attributesOfItem(atPath: url.path))?[.modificationDate] as? Date)
                ?? now
            let at = stamp.timeIntervalSince1970
            guard at >= cutoff else { return [] }
            return Array(old.prefix(cap)).map { Entry(at: at, line: $0) }
        }
        return []
    }

    public static func append(line: String, url: URL, now: Date = Date()) -> [String] {
        var next = entries(from: url, now: now)
        let trimmed = line.trimmingCharacters(in: .whitespacesAndNewlines)
        if !trimmed.isEmpty { next.insert(Entry(at: now.timeIntervalSince1970, line: trimmed), at: 0) }
        next = Array(next.prefix(cap))
        write(next, to: url)
        return next.map(\.line)
    }

    /// Drops lines older than 24 hours and saves the rest. The app calls this on a timer.
    @discardableResult
    public static func prune(url: URL, now: Date = Date()) -> [String] {
        guard FileManager.default.fileExists(atPath: url.path) else { return [] }
        let kept = entries(from: url, now: now)
        write(kept, to: url)
        return kept.map(\.line)
    }

    /// Drops one line and saves the rest. Newest-first order stays.
    @discardableResult
    public static func delete(line: String, url: URL, now: Date = Date()) -> [String] {
        var next = entries(from: url, now: now)
        next.removeAll { $0.line == line }
        write(next, to: url)
        return next.map(\.line)
    }

    /// Removes every activity line.
    @discardableResult
    public static func clear(url: URL) -> [String] {
        write([], to: url)
        return []
    }

    private static func write(_ entries: [Entry], to url: URL) {
        try? FileManager.default.createDirectory(at: url.deletingLastPathComponent(), withIntermediateDirectories: true)
        if let data = try? JSONEncoder().encode(entries) {
            try? data.write(to: url, options: .atomic)
        }
    }
}
