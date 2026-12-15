import Foundation

/// Shared-folder safety rules (1.3.2). Matches FolderSync.java line for line.
/// Never delete or overwrite a file on the other device unless we are sure the user deleted or changed it.
/// "Base" is the last version both devices agreed on, per file.
public enum FolderSync {
    public static let baseHead = "#bridgelink-base"
    public static let seenHead = "#bridgelink-seen"
    public static let capLine = "Only the first \(StageFive.folderCap) shared files sync. Move some files out of the shared folder."
    public static let unreadableLine = "Could not read the whole shared folder. Nothing was deleted on the other device."
    public static let tooBig = "A shared file over 4 GB was skipped."
    /// The Mac pushes at most this long after the first change, even while files keep changing.
    public static let maxWaitSeconds: Double = 60

    public enum Place: String { case write, same, overwrite, moveLocal, copyIncoming }

    public struct Scan {
        public let items: [StageFive.Entry]
        public let complete: Bool
        public let capped: Bool

        public init(items: [StageFive.Entry], complete: Bool, capped: Bool) {
            self.items = items
            self.complete = complete
            self.capped = capped
        }
    }

    public struct Stored: Equatable {
        public let path: String
        public let sha: String

        public init(path: String, sha: String) {
            self.path = path
            self.sha = sha
        }
    }

    public static func decide(paused: Bool, localExists: Bool, localSha: String, baseSha: String?,
                              remoteDeleted: Bool, remoteSha: String) -> StageFive.Choice {
        if paused { return .skip }
        if remoteDeleted {
            return StageFive.decide(paused: false, localExists: localExists, localSha: localSha, remoteDeleted: true, remoteSha: remoteSha)
        }
        if remoteSha.isEmpty { return .skip }
        if !localExists { return same(baseSha, remoteSha) ? .keep : .take }
        if localSha.isEmpty { return .skip }
        if same(localSha, remoteSha) { return .skip }
        if same(localSha, baseSha) { return .take }
        if same(remoteSha, baseSha) { return .keep }
        return .conflict
    }

    /// Seconds until the next push: the quiet time after the last change, but never later than maxWaitSeconds after the first.
    public static func debounceDelay(quiet: Double, firstAt: Double, now: Double) -> Double {
        max(0, min(quiet, firstAt + maxWaitSeconds - now))
    }

    public static func deletedHere(localExists: Bool, baseSha: String?, remoteSha: String) -> Bool {
        !localExists && same(baseSha, remoteSha)
    }

    /// Overwrite only the agreed version. On a real conflict the lower sha256 keeps the name on both devices.
    public static func place(exists: Bool, localSha: String, baseSha: String?, incomingSha: String) -> Place {
        if !exists { return .write }
        if same(localSha, incomingSha) { return .same }
        if let baseSha, !baseSha.isEmpty, same(localSha, baseSha) { return .overwrite }
        if localSha.isEmpty || incomingSha.isEmpty { return .copyIncoming }
        return incomingSha.lowercased() < localSha.lowercased() ? .moveLocal : .copyIncoming
    }

    public static func conflictNames(_ path: String) -> [String] {
        guard let safe = Features.safeRelative(path) else { return [] }
        var names: [String] = []
        if let legacy = StageFive.conflictName(safe) { names.append(legacy) }
        for n in 1..<100 { names.append(conflictPath(safe, n)) }
        return names
    }

    public static func conflictPath(_ safe: String, _ n: Int) -> String {
        let slash = safe.lastIndex(of: "/")
        let dir = slash == nil ? "" : String(safe[...slash!])
        let file = slash == nil ? safe : String(safe[safe.index(after: slash!)...])
        if let dot = file.lastIndex(of: "."), dot != file.startIndex {
            return dir + String(file[..<dot]) + " (conflict \(n))" + String(file[dot...])
        }
        return dir + file + " (conflict \(n))"
    }

    public static func deletes(seen: [StageFive.Entry], scan: Scan, stillThere: (String) -> Bool) -> [StageFive.Entry] {
        if !scan.complete { return [] }
        if scan.items.isEmpty && hadFiles(seen) { return [] }
        return StageFive.removed(seen, scan.items).filter { !stillThere($0.path) }
    }

    public static func heldBack(seen: [StageFive.Entry], scan: Scan) -> Bool {
        if !scan.complete { return hadFiles(seen) }
        return scan.items.isEmpty && hadFiles(seen)
    }

    public static func rootId(_ place: String) -> String {
        if place.isEmpty { return "" }
        return String(Transfers.sha256Hex(Data(place.utf8)).prefix(16))
    }

    public static func wrapSeen(_ root: String, _ body: String) -> String {
        seenHead + "\t" + root + "\n" + body
    }

    public static func seenBody(_ raw: String, _ root: String) -> String {
        if raw.isEmpty { return "" }
        let parts = raw.split(separator: "\n", maxSplits: 1, omittingEmptySubsequences: false).map(String.init)
        if parts[0] != seenHead + "\t" + root { return "" }
        return parts.count > 1 ? parts[1] : ""
    }

    public static func encodeBase(_ local: String, _ peer: String, _ base: [String: String]) -> String {
        var out = baseHead + "\t" + clean(local) + "\t" + clean(peer)
        for path in base.keys.sorted() {
            guard let sha = base[path], !sha.isEmpty else { continue }
            out += "\n" + StageFive.escapeField(path) + "\t" + sha
        }
        return out
    }

    public static func decodeBase(_ raw: String, _ local: String, _ peer: String) -> [String: String] {
        if raw.isEmpty { return [:] }
        let lines = raw.split(separator: "\n", omittingEmptySubsequences: false).map(String.init)
        if lines[0] != baseHead + "\t" + clean(local) + "\t" + clean(peer) { return [:] }
        var base: [String: String] = [:]
        for line in lines.dropFirst() {
            let parts = line.split(separator: "\t", maxSplits: 1, omittingEmptySubsequences: false).map(String.init)
            if parts.count < 2 || parts[1].isEmpty { continue }
            if let path = Features.safeRelative(StageFive.unescapeField(parts[0])) { base[path] = parts[1] }
        }
        return base
    }

    private static func hadFiles(_ seen: [StageFive.Entry]) -> Bool {
        seen.contains { !$0.deleted }
    }

    private static func clean(_ root: String) -> String {
        root.replacingOccurrences(of: "\t", with: " ").replacingOccurrences(of: "\n", with: " ")
    }

    private static func same(_ a: String?, _ b: String?) -> Bool {
        guard let a, let b, !a.isEmpty, !b.isEmpty else { return false }
        return a.lowercased() == b.lowercased()
    }
}
