import Foundation

/// WCAG relative luminance. Theme and the tests call this. Ratios are computed, not stored.
public enum Contrast {
    public static func ratio(fg: String, bg: String) -> Double {
        let hi = max(luminance(fg), luminance(bg))
        let lo = min(luminance(fg), luminance(bg))
        return (hi + 0.05) / (lo + 0.05)
    }

    public static func luminance(_ hex: String) -> Double {
        let clean = hex.trimmingCharacters(in: .whitespacesAndNewlines).replacingOccurrences(of: "#", with: "")
        let value = Int(clean, radix: 16) ?? 0
        let r = channel((value >> 16) & 0xFF)
        let g = channel((value >> 8) & 0xFF)
        let b = channel(value & 0xFF)
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    public static func lowestText() -> Double {
        let pairs = [
            (ThemeTokens.hex.text, ThemeTokens.hex.window),
            (ThemeTokens.hex.secondary, ThemeTokens.hex.window),
            (ThemeTokens.hex.text, ThemeTokens.hex.card),
            (ThemeTokens.hex.onAccent, ThemeTokens.hex.accent),
            (ThemeTokens.light.text, ThemeTokens.light.window),
            (ThemeTokens.light.secondary, ThemeTokens.light.window),
            (ThemeTokens.light.onAccent, ThemeTokens.light.accent),
        ]
        return pairs.map { ratio(fg: $0.0, bg: $0.1) }.min() ?? 0
    }

    public static func lowestIcon() -> Double {
        ratio(fg: ThemeTokens.hex.connected, bg: ThemeTokens.hex.window)
    }

    private static func channel(_ value: Int) -> Double {
        let s = Double(value) / 255.0
        if s <= 0.03928 { return s / 12.92 }
        return pow((s + 0.055) / 1.055, 2.4)
    }
}
