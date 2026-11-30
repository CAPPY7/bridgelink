import Foundation

/// Decides whether a screenshot's page area (right of the sidebar) is blank.
/// A blank page means the renderer drew only the sidebar, so the design check would compare nothing.
public enum ShotCheck {
    /// Pages start right of the 232 pt sidebar. 30% of the width is safely past it at 980 and 1280 pt.
    public static let pageStart = 0.30
    public static let minSpread = 4.0
    public static let minLevels = 16

    /// `rgba` is 8-bit RGBA (or RGBX) pixels, `bytesPerRow` bytes per row.
    public static func pageIsBlank(rgba: [UInt8], width: Int, height: Int, bytesPerRow: Int, start: Double = pageStart) -> Bool {
        guard width > 0, height > 0, bytesPerRow >= width * 4, rgba.count >= bytesPerRow * height else { return true }
        let firstX = min(width - 1, max(0, Int(Double(width) * start)))
        var levels = Set<UInt8>()
        var sum = 0.0
        var sumSq = 0.0
        var count = 0.0
        for y in 0..<height {
            let row = y * bytesPerRow
            for x in firstX..<width {
                let i = row + x * 4
                let r = Double(rgba[i]), g = Double(rgba[i + 1]), b = Double(rgba[i + 2])
                let gray = 0.299 * r + 0.587 * g + 0.114 * b
                levels.insert(UInt8(max(0, min(255, gray.rounded()))))
                sum += gray
                sumSq += gray * gray
                count += 1
            }
        }
        let mean = sum / count
        let spread = (max(0, sumSq / count - mean * mean)).squareRoot()
        return spread < minSpread || levels.count < minLevels
    }
}
