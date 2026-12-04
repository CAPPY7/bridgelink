package app.bridgelink.android.ui

/** Plain words for the home screen. No Android types, so the unit test can run it. */
object StatusText {
    const val NOT_CONNECTED_HINT = "Stay on the same Wi-Fi as the Mac."

    fun dot(status: String): String {
        val text = status.trim()
        if (text.startsWith("Paired")) return "on"
        if (text.isEmpty() || text.startsWith("Not connected") || text.startsWith("Forgot")) return "off"
        return "wait"
    }

    fun title(status: String): String {
        val prefix = "Paired with "
        return if (status.startsWith(prefix)) status.removePrefix(prefix) else "Not connected"
    }

    /** The Home card. The status sentence is a second line and does not change this title. */
    fun title(linked: Boolean, phase: String, macName: String): String {
        if (linked) {
            val name = macName.trim().ifEmpty { "the Mac" }
            return "Connected to $name"
        }
        if (phase == "CONNECTING" || phase == "BACKOFF") return "Reconnecting…"
        if (phase == "FATAL") return "Needs attention"
        return "Not connected"
    }

    /** The one status word on the Home hero. The Mac name sits in the Mac tile, not here. */
    fun word(linked: Boolean, phase: String): String {
        if (linked) return "Connected"
        return title(false, phase, "")
    }

    fun dot(linked: Boolean, phase: String): String {
        if (linked) return "on"
        if (phase == "CONNECTING" || phase == "BACKOFF") return "wait"
        return "off"
    }

    /** Newest matching line wins. History is stored newest first. */
    fun macBattery(lines: List<String>): String {
        val line = lines.firstOrNull { it.startsWith("Mac battery ") } ?: return "—"
        return line.removePrefix("Mac battery ").trim().ifEmpty { "—" }
    }

    /** "Mac battery 80%" from the service. Returns "80%", or null when the line is about something else. */
    fun macBatteryFromStatus(status: String?): String? {
        val text = status?.trim() ?: return null
        if (!text.startsWith("Mac battery ")) return null
        return text.removePrefix("Mac battery ").trim().ifEmpty { null }
    }

    /**
     * The second line on the Home card. It must never argue with the title:
     * a linked phone does not say "Not connected", and an unlinked phone does not say "Paired".
     */
    fun detail(linked: Boolean, phase: String, status: String): String {
        val text = if (addressOnly(status)) "Found the Mac on this Wi-Fi. Connecting…" else status.trim()
        if (linked) {
            if (text.isEmpty() || unlinkedWords(text)) return "Encrypted link on this Wi-Fi."
            return text
        }
        if (text.startsWith("Paired") || text.startsWith("Connected") || text == "The Mac is awake.") {
            if (phase == "CONNECTING" || phase == "BACKOFF") return "Looking for the Mac on this Wi-Fi…"
            return "Open BridgeLink on the Mac, on the same Wi-Fi."
        }
        // The hero already says "Reconnecting…". The line under it must not repeat it.
        if (text.startsWith("Reconnecting") || text.startsWith("Connecting…") || text == "Connecting") {
            return "Looking for the Mac on this Wi-Fi…"
        }
        // The hero already says "Not connected". The line under it says what to do instead.
        if (text.isEmpty() || text.startsWith("Not connected")) return NOT_CONNECTED_HINT
        return text
    }

    /** True when the whole line is a host, or "Found" plus a host. A sentence is not an address. */
    fun addressOnly(status: String): Boolean {
        var text = status.trim()
        if (text.startsWith("Found ")) text = text.removePrefix("Found ").trim()
        return hostPort(text)
    }

    private fun hostPort(text: String): Boolean {
        if (text.isEmpty() || text.any { it.isWhitespace() }) return false
        val colons = text.count { it == ':' }
        if (colons >= 2 && text.all { it.isDigit() || it == ':' || it in 'a'..'f' || it in 'A'..'F' }) return true
        if (text.startsWith("[")) {
            val end = text.indexOf(']')
            if (end <= 1) return false
            val inside = text.substring(1, end)
            val rest = text.substring(end + 1)
            if (rest.isNotEmpty() && !rest.matches(Regex(":\\d{1,5}"))) return false
            return inside.contains(':') && inside.all { it.isDigit() || it == ':' || it in 'a'..'f' || it in 'A'..'F' }
        }
        val colon = text.lastIndexOf(':')
        if (colon > 0 && text.substring(colon + 1).matches(Regex("\\d{1,5}")) && text.substring(0, colon).count { it == ':' } == 0) {
            return ipv4(text.substring(0, colon))
        }
        return ipv4(text)
    }

    private fun ipv4(text: String): Boolean {
        val parts = text.split('.')
        if (parts.size != 4) return false
        return parts.all { part ->
            val n = part.toIntOrNull() ?: return false
            n in 0..255 && (part.length == 1 || !part.startsWith("0"))
        }
    }

    private fun unlinkedWords(text: String): Boolean =
        text.startsWith("Not connected") || text.startsWith("Disconnected") || text.startsWith("Reconnecting") ||
            text.startsWith("Connecting to") || text.startsWith("Found the Mac") || text.startsWith("Could not reach") ||
            text.startsWith("Looking for the Mac")

    fun phoneBattery(level: Int, charging: Boolean): String {
        if (level < 0 || level > 100) return "—"
        return if (charging) "$level% charging" else "$level%"
    }
}
