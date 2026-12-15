import BridgeLinkCore
import CryptoKit
import Foundation

/// The Mac side of the shared folder: bytes on disk plus the saved lists that make deletes safe.
/// All work runs on folderPartQueue. The lock guards the saved lists for tests that call from the main thread.
final class SharedBox {
    private let rootURL: URL
    private let supportURL: URL
    private var incoming: [String: Partial] = [:]
    private let lock = NSLock()
    private var baseCache: [String: [String: String]] = [:]
    private var seenCache: String?
    /// The phone's folder id from its last folder_index. Empty for a 1.3.1 phone.
    var peerRoot = ""

    init(root: URL? = nil, support: URL? = nil) {
        let home = FileManager.default.homeDirectoryForCurrentUser
        rootURL = root ?? home.appendingPathComponent("BridgeLink Shared", isDirectory: true)
        supportURL = support ?? home.appendingPathComponent("Library/Application Support/BridgeLink/folder", isDirectory: true)
        try? FileManager.default.createDirectory(at: rootURL, withIntermediateDirectories: true)
        try? FileManager.default.createDirectory(at: supportURL, withIntermediateDirectories: true)
        // 1.3.1 kept its list inside the shared folder. It has no folder id, so it can't be trusted for deletes.
        try? FileManager.default.removeItem(at: rootURL.appendingPathComponent(".seen"))
        dropLeftovers()
    }

    func root() -> URL {
        try? FileManager.default.createDirectory(at: rootURL, withIntermediateDirectories: true)
        return rootURL
    }

    /// Short id of this Mac folder. The phone keeps its saved list per Mac folder.
    func rootId() -> String {
        FolderSync.rootId(rootURL.standardizedFileURL.path)
    }

    func byteCount(_ path: String) -> Int64 {
        guard let file = resolve(Features.safeRelative(path)),
              FileManager.default.fileExists(atPath: file.path),
              let size = try? file.resourceValues(forKeys: [.fileSizeKey]).fileSize else { return -1 }
        return Int64(size)
    }

    func exists(_ path: String) -> Bool {
        guard let file = resolve(Features.safeRelative(path)) else { return false }
        var isDir: ObjCBool = false
        return FileManager.default.fileExists(atPath: file.path, isDirectory: &isDir) && !isDir.boolValue
    }

    func fileURL(_ path: String) -> URL? {
        guard let file = resolve(Features.safeRelative(path)),
              FileManager.default.fileExists(atPath: file.path) else { return nil }
        return file
    }

    /// Move a finished big file into place. Only the agreed version is overwritten; a real conflict keeps both.
    func storeFile(path: String, from tmp: URL, base: String? = nil, landed: ((FolderSync.Stored) -> Void)? = nil) -> String? {
        guard let safe = Features.safeRelative(path), let dest = resolve(safe) else {
            try? FileManager.default.removeItem(at: tmp)
            return "Refused a shared file."
        }
        return land(safe, dest, tmp, streamSha(tmp), base, 0, landed)
    }

    func scan() -> [StageFive.Entry] {
        scanFull().items
    }

    /// Sorted by name and capped, so the same files make the list every time. A folder that can't be read is incomplete.
    func scanFull() -> FolderSync.Scan {
        var prior: [String: StageFive.Entry] = [:]
        for item in StageFive.decodeIndex(seenBody()) where !item.deleted {
            prior[item.path] = item
        }
        var items: [StageFive.Entry] = []
        var broken = false
        var capped = false
        var isDir: ObjCBool = false
        guard FileManager.default.fileExists(atPath: rootURL.path, isDirectory: &isDir), isDir.boolValue else {
            return FolderSync.Scan(items: [], complete: false, capped: false)
        }
        walk(rootURL, "", &items, prior, &broken, &capped)
        return FolderSync.Scan(items: items, complete: !broken, capped: capped)
    }

    func part(path: String, offset: Int64, size: Int64, mtime: Int64, sha: String, data: String,
              base: String? = nil, landed: ((FolderSync.Stored) -> Void)? = nil) -> String? {
        let decoded = data.isEmpty ? Data() : Data(base64Encoded: data)
        guard let raw = decoded else { return "Refused a shared file." }
        if !StageFive.partOk(path, offset, raw.count, size) { return "Refused a shared file." }
        guard let safe = Features.safeRelative(path), !sha.isEmpty else { return "Refused a shared file." }
        if incoming[safe] == nil || offset == 0 {
            if let old = incoming[safe] { try? FileManager.default.removeItem(at: old.url) }
            let dir = rootURL.appendingPathComponent(".incoming", isDirectory: true)
            try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
            let tmp = dir.appendingPathComponent(safe.replacingOccurrences(of: "/", with: "_") + "-" + UUID().uuidString.prefix(8))
            FileManager.default.createFile(atPath: tmp.path, contents: nil)
            incoming[safe] = Partial(url: tmp, size: size, sha: sha, written: 0)
        }
        guard var slot = incoming[safe], offset == slot.written, size == slot.size, sha.lowercased() == slot.sha.lowercased() else {
            if let old = incoming[safe] { try? FileManager.default.removeItem(at: old.url) }
            incoming[safe] = nil
            return "Refused a shared file."
        }
        if !raw.isEmpty {
            guard let handle = try? FileHandle(forWritingTo: slot.url) else {
                try? FileManager.default.removeItem(at: slot.url)
                incoming[safe] = nil
                return "Could not store the shared file."
            }
            handle.seekToEndOfFile()
            let wrote = (try? handle.write(contentsOf: raw)) != nil
            try? handle.close()
            if !wrote {
                try? FileManager.default.removeItem(at: slot.url)
                incoming[safe] = nil
                return "Could not store the shared file."
            }
        }
        slot.written += Int64(raw.count)
        incoming[safe] = slot
        if slot.written < size { return nil }
        incoming[safe] = nil
        if streamSha(slot.url).lowercased() != sha.lowercased() {
            try? FileManager.default.removeItem(at: slot.url)
            return "A shared file did not match."
        }
        guard let dest = resolve(safe) else {
            try? FileManager.default.removeItem(at: slot.url)
            return "Refused a shared file."
        }
        return land(safe, dest, slot.url, sha, base, mtime, landed)
    }

    /// Delete every unfinished incoming file, for example when the link drops.
    func dropPartials() {
        for slot in incoming.values { try? FileManager.default.removeItem(at: slot.url) }
        incoming.removeAll()
    }

    func send(path: String, chunk: (Int64, Int64, Int64, String, String) -> Void) -> String? {
        guard let safe = Features.safeRelative(path), let file = resolve(safe),
              FileManager.default.fileExists(atPath: file.path) else { return "That shared file is gone." }
        guard let data = try? Data(contentsOf: file) else { return "Could not read the shared file." }
        let sha = Transfers.sha256Hex(data)
        let size = Int64(data.count)
        let mtime = Int64((try? file.resourceValues(forKeys: [.contentModificationDateKey]).contentModificationDate?.timeIntervalSince1970) ?? 0) * 1000
        if data.isEmpty {
            chunk(0, 0, mtime, sha, "")
            return nil
        }
        var offset = 0
        while offset < data.count {
            let end = min(data.count, offset + StageFive.part)
            chunk(Int64(offset), size, mtime, sha, data.subdata(in: offset..<end).base64EncodedString())
            offset = end
        }
        return nil
    }

    /// Deletes only the exact version the other device deleted. A changed file stays.
    func remove(path: String, sha: String) -> Bool {
        guard let file = resolve(Features.safeRelative(path) ?? ""),
              FileManager.default.fileExists(atPath: file.path) else { return false }
        let local = streamSha(file)
        if local.isEmpty || local.lowercased() != sha.lowercased() { return false }
        return (try? FileManager.default.removeItem(at: file)) != nil || !FileManager.default.fileExists(atPath: file.path)
    }

    struct IndexPlan {
        var wants: [String] = []
        var deletes: [StageFive.Entry] = []
        var removed = false
        var tooBig = false
    }

    /// Three-way compare with the last agreed version. A failed or capped scan never deletes.
    /// Returns what to ask for and which deletes to send again. Runs on folderPartQueue.
    func applyIndex(_ body: String, peer: String) -> IndexPlan {
        peerRoot = peer
        let scan = scanFull()
        var local: [String: StageFive.Entry] = [:]
        for item in scan.items { local[item.path] = item }
        let full = scan.complete && !scan.capped && !scan.items.isEmpty
        var listed = Set<String>()
        var plan = IndexPlan()
        let remotes = StageFive.decodeIndex(body)
        for remote in remotes {
            listed.insert(remote.path)
            if !remote.deleted && remote.size > Int64(Transfers.maxBytes) {
                plan.tooBig = true
                continue
            }
            let have = local[remote.path]
            let there = have != nil || (!full && exists(remote.path))
            let base = baseOf(remote.path)
            let choice = FolderSync.decide(paused: false, localExists: there, localSha: have?.sha ?? "", baseSha: base,
                                           remoteDeleted: remote.deleted, remoteSha: remote.sha)
            if remote.deleted {
                if choice == .delete && remove(path: remote.path, sha: remote.sha) {
                    forget(remote.path)
                    plan.removed = true
                } else if !there {
                    forget(remote.path)
                }
                continue
            }
            if let have, have.sha.lowercased() == remote.sha.lowercased() {
                agree(remote.path, have.sha)
                continue
            }
            if choice == .take || choice == .conflict {
                plan.wants.append(remote.path)
            } else if full && FolderSync.deletedHere(localExists: there, baseSha: base, remoteSha: remote.sha) && !exists(remote.path) {
                // Deleted here after both sides agreed. Ask again; the phone deletes only an unchanged copy.
                plan.deletes.append(StageFive.Entry(path: remote.path, size: remote.size, mtime: remote.mtime, sha: remote.sha, deleted: true))
            }
        }
        if full && remotes.count < StageFive.folderCap {
            for path in baseSnapshot().keys where !listed.contains(path) && local[path] == nil {
                forget(path)
            }
        }
        saveBase()
        return plan
    }

    // MARK: Saved lists (app support, never inside the shared folder)

    /// The list this Mac last sent, only when it was made for this same folder.
    func seenBody() -> String {
        lock.lock()
        defer { lock.unlock() }
        if seenCache == nil {
            seenCache = (try? String(contentsOf: seenURL(), encoding: .utf8)) ?? ""
        }
        return FolderSync.seenBody(seenCache ?? "", rootId())
    }

    func saveSeen(_ body: String) {
        let raw = FolderSync.wrapSeen(rootId(), body)
        lock.lock()
        defer { lock.unlock() }
        if raw == seenCache { return }
        seenCache = raw
        try? raw.write(to: seenURL(), atomically: true, encoding: .utf8)
    }

    func baseOf(_ path: String) -> String? {
        lock.lock()
        defer { lock.unlock() }
        return loadBase()[path]
    }

    func agree(_ path: String, _ sha: String) {
        guard let safe = Features.safeRelative(path), !sha.isEmpty else { return }
        lock.lock()
        defer { lock.unlock() }
        var base = loadBase()
        base[safe] = sha.lowercased()
        baseCache[baseKey()] = base
    }

    func forget(_ path: String) {
        lock.lock()
        defer { lock.unlock() }
        var base = loadBase()
        base[path] = nil
        baseCache[baseKey()] = base
    }

    func baseSnapshot() -> [String: String] {
        lock.lock()
        defer { lock.unlock() }
        return loadBase()
    }

    func saveBase() {
        lock.lock()
        defer { lock.unlock() }
        let text = FolderSync.encodeBase(rootId(), peerRoot, loadBase())
        try? text.write(to: supportURL.appendingPathComponent("folder-base.txt"), atomically: true, encoding: .utf8)
    }

    private func baseKey() -> String {
        rootId() + "\t" + peerRoot
    }

    /// Caller holds the lock. Another phone folder starts with no agreed versions, so nothing is overwritten or deleted.
    private func loadBase() -> [String: String] {
        let key = baseKey()
        if let hit = baseCache[key] { return hit }
        let raw = (try? String(contentsOf: supportURL.appendingPathComponent("folder-base.txt"), encoding: .utf8)) ?? ""
        let base = FolderSync.decodeBase(raw, rootId(), peerRoot)
        baseCache = [key: base]
        return base
    }

    private func seenURL() -> URL {
        supportURL.appendingPathComponent("folder-seen.txt")
    }

    // MARK: Placing files

    private func land(_ safe: String, _ dest: URL, _ tmp: URL, _ sha: String, _ base: String?, _ mtime: Int64,
                      _ landed: ((FolderSync.Stored) -> Void)?) -> String? {
        let fm = FileManager.default
        var isDir: ObjCBool = false
        let exists = fm.fileExists(atPath: dest.path, isDirectory: &isDir)
        if exists && isDir.boolValue {
            try? fm.removeItem(at: tmp)
            return "Refused a shared file."
        }
        let local = exists ? streamSha(dest) : ""
        var target = dest
        switch FolderSync.place(exists: exists, localSha: local, baseSha: base, incomingSha: sha) {
        case .same:
            try? fm.removeItem(at: tmp)
            landed?(FolderSync.Stored(path: safe, sha: sha))
            return nil
        case .write, .overwrite:
            target = dest
        case .moveLocal:
            guard let aside = freeCopy(safe) else {
                try? fm.removeItem(at: tmp)
                return "Refused a shared file."
            }
            do {
                try fm.moveItem(at: dest, to: aside)
            } catch {
                try? fm.removeItem(at: tmp)
                return "Could not store the shared file."
            }
        case .copyIncoming:
            if copyWith(safe, sha) {
                try? fm.removeItem(at: tmp)
                return nil
            }
            guard let copy = freeCopy(safe) else {
                try? fm.removeItem(at: tmp)
                return "Refused a shared file."
            }
            target = copy
        }
        try? fm.createDirectory(at: target.deletingLastPathComponent(), withIntermediateDirectories: true)
        if fm.fileExists(atPath: target.path) {
            do {
                try fm.removeItem(at: target)
            } catch {
                try? fm.removeItem(at: tmp)
                return "Could not store the shared file."
            }
        }
        do {
            try fm.moveItem(at: tmp, to: target)
        } catch {
            try? fm.removeItem(at: tmp)
            return "Could not store the shared file."
        }
        if mtime > 0 {
            try? fm.setAttributes([.modificationDate: Date(timeIntervalSince1970: Double(mtime) / 1000)], ofItemAtPath: target.path)
        }
        if target.path == dest.path { landed?(FolderSync.Stored(path: safe, sha: sha)) }
        return nil
    }

    /// A conflict copy that already holds these bytes, so the same conflict is never saved twice.
    private func copyWith(_ safe: String, _ sha: String) -> Bool {
        for name in FolderSync.conflictNames(safe) {
            guard let copy = resolve(name) else { return false }
            if !FileManager.default.fileExists(atPath: copy.path) { continue }
            if streamSha(copy).lowercased() == sha.lowercased() { return true }
        }
        return false
    }

    /// The first free conflict name. Never an existing copy.
    private func freeCopy(_ safe: String) -> URL? {
        for name in FolderSync.conflictNames(safe) {
            guard let copy = resolve(name) else { return nil }
            if !FileManager.default.fileExists(atPath: copy.path) { return copy }
        }
        return nil
    }

    private func walk(_ dir: URL, _ prefix: String, _ items: inout [StageFive.Entry], _ prior: [String: StageFive.Entry],
                      _ broken: inout Bool, _ capped: inout Bool) {
        let kids: [URL]
        do {
            kids = try FileManager.default.contentsOfDirectory(
                at: dir,
                includingPropertiesForKeys: [.fileSizeKey, .contentModificationDateKey, .isDirectoryKey],
                options: .skipsHiddenFiles
            ).sorted { $0.lastPathComponent < $1.lastPathComponent }
        } catch {
            broken = true
            return
        }
        for kid in kids {
            if capped { return }
            let name = kid.lastPathComponent
            if name.hasPrefix(".") { continue }
            let path = prefix.isEmpty ? name : prefix + "/" + name
            var isDir: ObjCBool = false
            guard FileManager.default.fileExists(atPath: kid.path, isDirectory: &isDir) else { continue }
            if isDir.boolValue {
                walk(kid, path, &items, prior, &broken, &capped)
                continue
            }
            // A name the phone would change (tab, colon, direction mark) can never sync. Leave it out.
            if Features.safeRelative(path) != path { continue }
            if items.count >= StageFive.folderCap {
                capped = true
                return
            }
            let values = try? kid.resourceValues(forKeys: [.fileSizeKey, .contentModificationDateKey])
            let size = Int64(values?.fileSize ?? 0)
            let mtime = Int64((values?.contentModificationDate?.timeIntervalSince1970 ?? 0) * 1000)
            let old = prior[path]
            let sha: String
            if let old, old.size == size, old.mtime == mtime, !old.sha.isEmpty {
                sha = old.sha
            } else {
                sha = streamSha(kid)
            }
            if sha.isEmpty {
                broken = true
                continue
            }
            items.append(StageFive.Entry(path: path, size: size, mtime: mtime, sha: sha, deleted: false))
        }
    }

    private func dropLeftovers() {
        let dir = rootURL.appendingPathComponent(".incoming", isDirectory: true)
        let old = (try? FileManager.default.contentsOfDirectory(at: dir, includingPropertiesForKeys: nil)) ?? []
        for file in old { try? FileManager.default.removeItem(at: file) }
    }

    private func streamSha(_ file: URL) -> String {
        guard let handle = try? FileHandle(forReadingFrom: file) else { return "" }
        defer { try? handle.close() }
        var hasher = SHA256()
        while true {
            let chunk = (try? handle.read(upToCount: 64 * 1024)) ?? Data()
            if chunk.isEmpty { break }
            hasher.update(data: chunk)
        }
        return hasher.finalize().map { String(format: "%02x", $0) }.joined()
    }

    private func resolve(_ safe: String?) -> URL? {
        guard let safe else { return nil }
        let file = rootURL.appendingPathComponent(safe)
        if !FolderGuard.staysInside(root: rootURL, file: file) { return nil }
        return file.standardizedFileURL.resolvingSymlinksInPath()
    }

    private struct Partial {
        var url: URL
        var size: Int64
        var sha: String
        var written: Int64
    }
}
