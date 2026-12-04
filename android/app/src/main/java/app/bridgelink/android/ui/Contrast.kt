package app.bridgelink.android.ui

/** WCAG relative luminance. The test prints the ratios. Nothing here is a guessed ratio. */
object Contrast {
    fun ratio(fgHex: String, bgHex: String): Double {
        val hi = kotlin.math.max(luminance(fgHex), luminance(bgHex))
        val lo = kotlin.math.min(luminance(fgHex), luminance(bgHex))
        return (hi + 0.05) / (lo + 0.05)
    }

    fun luminance(hex: String): Double {
        val clean = hex.trim().removePrefix("#")
        val n = clean.toLong(16)
        val r = channel(((n shr 16) and 0xFF).toInt())
        val g = channel(((n shr 8) and 0xFF).toInt())
        val b = channel((n and 0xFF).toInt())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun channel(value: Int): Double {
        val s = value / 255.0
        return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
    }

    /** Text pairs from the Mac token file and the Android light and dark schemes. */
    fun lowestText(): Double {
        val pairs = listOf(
            "ECEDEF" to "14151A",
            "9AA0AC" to "14151A",
            "ECEDEF" to "1B1D24",
            "0B1020" to "5B8CFF",
            "14151A" to "F4F5F7",
            "4E5663" to "F4F5F7",
            "FFFFFF" to "2F5FE0",
            // Android 1.3 redesign tokens (BridgeTheme.kt LightBridge / DarkBridge).
            "12202A" to "E8F0F0",
            "5A6C75" to "E8F0F0",
            "5A6C75" to "FFFFFF",
            "FFFFFF" to "0C6B67",
            "0C6B67" to "E8F0F0",
            "177A50" to "FFFFFF",
            "E8EEF1" to "0B1216",
            "8C9BA3" to "0B1216",
            "8C9BA3" to "171F25",
            "062321" to "3ECFC4",
        )
        return pairs.minOf { (fg, bg) -> ratio(fg, bg) }
    }

    fun lowestIcon(): Double = ratio("3FCF8E", "14151A")
}
