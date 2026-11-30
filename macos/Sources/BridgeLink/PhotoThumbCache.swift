import AppKit
import BridgeLinkCore

/// NSImage cache for photo tiles. The byte cache is ThumbStore, which the tests call too.
final class PhotoThumbCache {
    private let images = NSCache<NSString, NSImage>()
    let stats = ThumbStore()

    init() {
        images.countLimit = 300
    }

    func image(id: String, data: Data) -> NSImage? {
        let key = id as NSString
        if stats.remember(id: id, data: data), let hit = images.object(forKey: key) {
            return hit
        }
        guard let image = NSImage(data: data) else { return nil }
        images.setObject(image, forKey: key)
        return image
    }
}
