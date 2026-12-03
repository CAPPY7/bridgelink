package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Link
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import app.bridgelink.android.protocol.HistoryWords

@Composable
fun HistoryPage(model: PhoneModel, actions: PhoneActions) {
    val now = System.currentTimeMillis()
    val zone = java.util.TimeZone.getDefault()
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(BridgeTokens.s24),
        verticalArrangement = Arrangement.spacedBy(BridgeTokens.s12),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(BridgeTokens.s12)) {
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
                    Column(Modifier.weight(1f)) {
                        BigButton("Search", "history-search", actions::searchHistory, outlined = true)
                    }
                    Column(Modifier.weight(1f)) {
                        BigButton("Clear history", "history-clear", actions::clearHistory, tonal = true)
                    }
                }
                LoadLine(model, "history") { actions.searchHistory() }
                if (model.history.isEmpty() && model.loading != "history" && model.failed != "history") {
                    EmptyState(
                        Icons.Filled.History,
                        PageStateCopy.empty("history"),
                        "Files, links, and notes you send or receive show up here.",
                    )
                }
            }
        }
        items(model.history, key = { it.id }) { row -> HistoryCard(row, now, zone, actions) }
    }
}

@Composable
private fun HistoryCard(row: HistoryRow, now: Long, zone: java.util.TimeZone, actions: PhoneActions) {
    val title = FileRowText.middle(row.title.ifBlank { HistoryWords.kind(row.kind) }, 32)
    val word = FileRowText.word(row.status)
    SectionCard {
        ListItem(
            modifier = Modifier.testTag("history-sub-" + row.id),
            headlineContent = { Text(title, style = MaterialTheme.typography.titleMedium) },
            supportingContent = {
                Column {
                    Text(
                        HistoryWords.subtitle(row.kind, row.direction, row.size, row.at, now, zone),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (row.size > 0) {
                        Text(FileRowText.units(row.size), style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            leadingContent = {
                Icon(
                    kindIcon(row.kind),
                    contentDescription = HistoryWords.kind(row.kind),
                    modifier = Modifier.size(BridgeTokens.s32),
                )
            },
            trailingContent = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(FileRowText.icon(word), contentDescription = word)
                    Text(word, modifier = Modifier.testTag("history-state-" + row.id))
                }
            },
        )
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
