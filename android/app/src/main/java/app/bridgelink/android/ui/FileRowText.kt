package app.bridgelink.android.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.ui.graphics.vector.ImageVector

/** Name, size, and status for a file row. Size units come from HistoryWords. */
object FileRowText {
    fun middle(name: String, max: Int): String {
        val clean = name.trim()
        if (max < 5 || clean.length <= max) return clean
        val keep = max - 1
        val head = keep / 2
        val tail = keep - head
        return clean.substring(0, head) + "…" + clean.substring(clean.length - tail)
    }

    fun units(bytes: Long): String = app.bridgelink.android.protocol.HistoryWords.size(bytes)

    fun word(status: String): String = when (status) {
        "sending", "active" -> "Sending"
        "failed" -> "Failed"
        "cancelled" -> "Cancelled"
        "done", "" -> "Done"
        else -> status.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
    }

    fun icon(word: String): ImageVector = when (word) {
        "Sending" -> Icons.Filled.Schedule
        "Failed", "Cancelled" -> Icons.Filled.Error
        else -> Icons.Filled.Check
    }
}
