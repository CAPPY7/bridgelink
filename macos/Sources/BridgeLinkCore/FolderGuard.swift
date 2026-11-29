import Foundation

public enum FolderGuard {
    /// True when the file stays inside the folder after symlinks are resolved.
    public static func staysInside(root: URL, file: URL) -> Bool {
        let base = canonical(root)
        let path = canonical(file)
        if base.isEmpty || path.isEmpty { return false }
        return path == base || path.hasPrefix(base + "/")
    }

    /// Resolves each existing piece. A missing child of a symlink still follows that symlink.
    private static func canonical(_ url: URL) -> String {
        let parts = url.standardizedFileURL.path.split(separator: "/", omittingEmptySubsequences: true)
        var built = "/"
        let files = FileManager.default
        for part in parts {
            if built != "/" { built += "/" }
            built += part
            guard let dest = try? files.destinationOfSymbolicLink(atPath: built) else { continue }
            if dest.hasPrefix("/") {
                built = dest
            } else {
                let parent = (built as NSString).deletingLastPathComponent
                built = (parent as NSString).appendingPathComponent(dest)
            }
            built = URL(fileURLWithPath: built).standardizedFileURL.path
        }
        return URL(fileURLWithPath: built).resolvingSymlinksInPath().standardizedFileURL.path
    }
}
