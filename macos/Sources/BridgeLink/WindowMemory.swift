import CoreGraphics
import Foundation

/// The desk window size. MenuHost saves and restores this. Values stay inside the owner limits.
enum WindowMemory {
    static let widthKey = "deskWidth"
    static let heightKey = "deskHeight"

    static func clamp(width: CGFloat, height: CGFloat) -> CGSize {
        CGSize(
            width: min(Theme.windowMaxW, max(Theme.windowMinW, width)),
            height: min(Theme.windowMaxH, max(Theme.windowMinH, height))
        )
    }

    /// The saved size, made small enough to fit on the screen it opens on (with a small margin).
    /// A size saved on a big external display no longer pushes cards off a laptop screen.
    static func fit(_ size: CGSize, into visible: CGSize, margin: CGFloat = 40) -> CGSize {
        let maxW = max(Theme.windowMinW, visible.width - margin)
        let maxH = max(Theme.windowMinH, visible.height - margin)
        return CGSize(width: min(size.width, maxW), height: min(size.height, maxH))
    }

    static func save(width: CGFloat, height: CGFloat) {
        let size = clamp(width: width, height: height)
        UserDefaults.standard.set(Double(size.width), forKey: widthKey)
        UserDefaults.standard.set(Double(size.height), forKey: heightKey)
    }

    static func restore() -> CGSize {
        let width = UserDefaults.standard.object(forKey: widthKey) as? Double
        let height = UserDefaults.standard.object(forKey: heightKey) as? Double
        guard let width, let height else {
            return CGSize(width: 980, height: 680)
        }
        return clamp(width: CGFloat(width), height: CGFloat(height))
    }
}
