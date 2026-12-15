import AppKit
import BridgeLinkCore

/// NSImage cache for photo tiles. The byte cache is ThumbStore, which the tests call too.
final class PhotoThumbCache {
    private let images = NSCache<NSString, NSImage>()
    let stats = ThumbStore()
    /// Times NSImage(data:) ran. A cache hit does not increment this.
    private(set) var decodeCount = 0

    init() {
        images.countLimit = 300
    }

    func image(id: String, data: Data) -> NSImage? {
        // Keyed by the bytes too, so a new picture for the same photo is not hidden by the old one.
        let key = PhotoThumbCache.key(id, data) as NSString
        if let hit = images.object(forKey: key) {
            stats.remember(id: id, data: data)
            return hit
        }
        decodeCount += 1
        guard let image = NSImage(data: data) else { return nil }
        stats.remember(id: id, data: data)
        images.setObject(image, forKey: key)
        return image
    }

    static func key(_ id: String, _ data: Data) -> String {
        var hasher = Hasher()
        hasher.combine(data.prefix(64))
        hasher.combine(data.suffix(64))
        return id + "#" + String(data.count) + "#" + String(hasher.finalize())
    }
}
