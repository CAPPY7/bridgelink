import Foundation

/// Remembers thumbnail bytes so a tile is not decoded again on the next scroll.
public final class ThumbStore {
    private let cache = NSCache<NSString, NSData>()
    public private(set) var decodes = 0

    public init() {
        cache.countLimit = 300
    }

    /// False the first time this id is seen. True when the bytes are already cached.
    @discardableResult
    public func remember(id: String, data: Data) -> Bool {
        let key = id as NSString
        if cache.object(forKey: key) != nil { return true }
        decodes += 1
        cache.setObject(data as NSData, forKey: key)
        return false
    }
}
