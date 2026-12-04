package app.bridgelink.android.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** One file, note, or link row shown on Home, Files, or History. Built only from real History rows. */
data class ActivityItem(
    val id: Long,
    val kind: String,
    val sent: Boolean,
    val title: String,
    val size: Long,
    val at: Long,
    val status: String,
)

/** Plain, testable rules for the redesigned pages. No Compose here. */
object RecentItems {
    /** History rows (sent and received) plus Mac files not already in History, newest first. */
    fun merge(history: List<HistoryRow>, received: List<ReceivedRow>, limit: Int): List<ActivityItem> {
        val fromHistory = history.map { ActivityItem(it.id, it.kind, it.direction == "out", it.title.ifBlank { app.bridgelink.android.protocol.HistoryWords.kind(it.kind) }, it.size, it.at, it.status) }
        val ids = fromHistory.map { it.id }.toHashSet()
        val fromMac = received.filter { it.id !in ids }.map { ActivityItem(it.id, "file", false, it.name, it.size, it.at, "done") }
        return (fromHistory + fromMac).sortedByDescending { it.at }.take(limit)
    }

    fun isFile(kind: String): Boolean = kind == "file" || kind == "photo" || kind == "scan"
}

object HistoryGroups {
    /** "Last hour", "Earlier today", "Yesterday", or "Older". */
    fun label(at: Long, now: Long, zone: TimeZone): String {
        if (at <= 0) return "Older"
        if (now - at in 0 until 3_600_000) return "Last hour"
        val then = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = at }
        val today = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = now }
        if (sameDay(then, today)) return "Earlier today"
        today.add(Calendar.DAY_OF_YEAR, -1)
        if (sameDay(then, today)) return "Yesterday"
        return "Older"
    }

    /** Keeps the row order and splits it under the labels above. */
    fun <T> group(rows: List<T>, at: (T) -> Long, now: Long, zone: TimeZone): List<Pair<String, List<T>>> {
        val out = LinkedHashMap<String, MutableList<T>>()
        rows.forEach { out.getOrPut(label(at(it), now, zone)) { mutableListOf() }.add(it) }
        return out.map { it.key to it.value }
    }

    /** History chips: all, files (file, photo, scan), notes, links, clipboard. */
    fun matches(filter: String, kind: String): Boolean = when (filter) {
        "files" -> RecentItems.isFile(kind)
        "notes" -> kind == "note" || kind == "text" || kind.isEmpty()
        "links" -> kind == "link"
        "clipboard" -> kind == "clip" || kind == "clipboard"
        else -> true
    }

    private fun sameDay(a: Calendar, b: Calendar): Boolean =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
}

/** One Texts conversation: the newest message per number. */
data class Conversation(val address: String, val last: SmsRow, val count: Int)

object TextsWords {
    /** Newest first, one row per number. Rows without a time keep their file order. */
    fun conversations(messages: List<SmsRow>): List<Conversation> {
        val byAddress = LinkedHashMap<String, MutableList<SmsRow>>()
        newestFirst(messages).forEach { byAddress.getOrPut(key(it.address)) { mutableListOf() }.add(it) }
        return byAddress.values.map { Conversation(it.first().address, it.first(), it.size) }
    }

    /** Oldest first, for the thread bubbles. */
    fun thread(messages: List<SmsRow>, address: String): List<SmsRow> =
        newestFirst(messages.filter { key(it.address) == key(address) }).reversed()

    fun search(list: List<Conversation>, query: String): List<Conversation> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return list
        return list.filter { it.address.lowercase().contains(q) || it.last.body.lowercase().contains(q) }
    }

    /** "AS" for "Ananya Sharma", "H" for "HDFCBK", empty for a phone number (the avatar shows a person). */
    fun initials(address: String): String {
        val words = address.trim().split(Regex("\\s+")).filter { it.firstOrNull()?.isLetter() == true }
        if (words.isEmpty()) return ""
        return words.take(2).joinToString("") { it.first().uppercaseChar().toString() }
    }

    /** Same number, same colour, every time. */
    fun colorIndex(address: String, size: Int): Int = if (size <= 0) 0 else Math.floorMod(key(address).hashCode(), size)

    /** "12:08" today, "Yesterday", the weekday this week, else "4 Dec". Empty without a time. */
    fun clock(at: Long, now: Long, zone: TimeZone): String {
        if (at <= 0) return ""
        val then = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = at }
        val today = Calendar.getInstance(zone, Locale.US).apply { timeInMillis = now }
        fun fmt(p: String) = SimpleDateFormat(p, Locale.US).apply { timeZone = zone }.format(Date(at))
        if (same(then, today)) return fmt("HH:mm")
        val days = ((startOfDay(today) - startOfDay(then)) / 86_400_000L).toInt()
        if (days == 1) return "Yesterday"
        if (days in 2..6) return fmt("EEE")
        return fmt("d MMM")
    }

    private fun key(address: String): String = address.filter { !it.isWhitespace() && it != '-' }.lowercase()

    private fun newestFirst(messages: List<SmsRow>): List<SmsRow> =
        if (messages.any { it.at > 0 }) messages.sortedByDescending { it.at } else messages

    private fun same(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

    private fun startOfDay(c: Calendar): Long = (c.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

object FilesWords {
    /** Files chips: all, received from the Mac, sent from the phone, photos. Search matches the name. */
    fun filter(items: List<ActivityItem>, chip: String, query: String): List<ActivityItem> {
        val q = query.trim().lowercase()
        return items.filter { RecentItems.isFile(it.kind) }
            .filter {
                when (chip) {
                    "received" -> !it.sent
                    "sent" -> it.sent
                    "photos" -> it.kind == "photo" || FileKinds.of(it.title) == FileKind.PHOTO
                    else -> true
                }
            }
            .filter { q.isEmpty() || it.title.lowercase().contains(q) }
    }

    /** "1.2 MB · from Mac · 2 min ago" or "384 KB · sent · Yesterday, 9:10 PM". */
    fun line(item: ActivityItem, now: Long, zone: TimeZone): String {
        val parts = mutableListOf<String>()
        val size = app.bridgelink.android.protocol.HistoryWords.size(item.size)
        if (size.isNotEmpty()) parts += size
        parts += if (item.sent) "sent" else "from Mac"
        val time = app.bridgelink.android.protocol.HistoryWords.`when`(item.at, now, zone)
        if (time.isNotEmpty()) parts += time
        val state = app.bridgelink.android.protocol.HistoryWords.status(item.status)
        if (state.isNotEmpty()) parts += state
        return parts.joinToString(" · ")
    }
}
