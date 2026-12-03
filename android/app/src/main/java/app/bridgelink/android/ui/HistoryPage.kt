package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import app.bridgelink.android.protocol.HistoryWords

@Composable
fun HistoryPage(model: PhoneModel, actions: PhoneActions) {
    PageScroll {
        Text("History", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Files, links, and notes from the last 24 hours. Older items delete themselves. Passwords and codes are never saved.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = model.historyQuery,
            onValueChange = { model.historyQuery = it },
            modifier = Modifier.fillMaxWidth().testTag("history-query"),
            label = { Text("Search") },
            singleLine = true,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s8)) {
            Column(Modifier.weight(1f)) { BigButton("Search", "history-search", actions::searchHistory) }
            Column(Modifier.weight(1f)) { BigButton("Clear history", "history-clear", actions::clearHistory, tonal = true) }
        }
        if (model.history.isEmpty()) {
            EmptyState(Icons.Filled.History, "Nothing in the last 24 hours", "Files, links, and notes you send or receive show up here.")
        }
        val now = System.currentTimeMillis()
        val zone = java.util.TimeZone.getDefault()
        model.history.forEach { row -> HistoryCard(row, now, zone, actions) }
    }
}

@Composable
private fun HistoryCard(row: HistoryRow, now: Long, zone: java.util.TimeZone, actions: PhoneActions) {
    SectionCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s12)) {
            Icon(kindIcon(row.kind), contentDescription = HistoryWords.kind(row.kind), modifier = Modifier.size(BridgeTokens.s32))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s4)) {
                Text(
                    row.title.ifBlank { HistoryWords.kind(row.kind) },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    HistoryWords.subtitle(row.kind, row.direction, row.size, row.at, now, zone),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("history-sub-" + row.id),
                )
                val status = HistoryWords.status(row.status)
                if (status.isNotEmpty()) {
                    Text(status, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s4)) {
            TextButton(onClick = { actions.openHistory(row.id) }) { Text("Open") }
            TextButton(onClick = { actions.resendHistory(row.id) }) { Text("Resend") }
            TextButton(onClick = { actions.deleteHistory(row.id) }) { Text("Delete") }
        }
    }
}

private fun kindIcon(kind: String): ImageVector = when (kind) {
    "file", "scan" -> Icons.Filled.Description
    "photo" -> Icons.Filled.Image
    "link" -> Icons.Filled.Link
    else -> Icons.Filled.ChatBubble
}
