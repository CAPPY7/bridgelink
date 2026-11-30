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
        let key = id as NSString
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
}
