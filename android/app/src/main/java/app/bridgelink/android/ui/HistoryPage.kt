package app.bridgelink.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.History
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import app.bridgelink.android.protocol.HistoryWords

/**
 * History: search, kind chips, rows grouped by time. Tap a row for Open, Resend, and Delete.
 * Clear is in the top bar. The mockup's Clipboard chip is not here: copies are saved as notes.
 */
@Composable
fun HistoryPage(model: PhoneModel, actions: PhoneActions) {
    val now = System.currentTimeMillis()
    val zone = java.util.TimeZone.getDefault()
    var chip by rememberSaveable { mutableStateOf("all") }
    var open by rememberSaveable { mutableLongStateOf(-1L) }
    val rows = model.history.filter { HistoryGroups.matches(chip, it.kind) }
    val groups = HistoryGroups.group(rows, { it.at }, now, zone)
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = BridgeTokens.s16, end = BridgeTokens.s16, top = BridgeTokens.s4, bottom = BridgeTokens.s24),
        verticalArrangement = Arrangement.spacedBy(BridgeTokens.s0),
    ) {
        item {
            Column(Modifier.padding(bottom = BridgeTokens.s8), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s8)) {
                    Column(Modifier.weight(1f)) {
                        SearchField(model.historyQuery, { model.historyQuery = it }, "Search history", "history-query")
                    }
                    TextButton(onClick = actions::searchHistory, modifier = Modifier.heightIn(min = BridgeTokens.buttonMin).testTag("history-search")) {
                        Text("Search", color = Bridge.colors.teal, fontFamily = Jakarta, fontWeight = FontWeight.Bold)
                    }
                }
                ChipRow(
                    listOf("all" to "All", "files" to "Files", "notes" to "Notes", "links" to "Links"),
                    chip,
                    "history-chip",
                ) { chip = it }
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
        groups.forEach { (label, list) ->
            item(key = "label-$label") {
                Column(Modifier.padding(top = BridgeTokens.s8, bottom = BridgeTokens.s6)) { GroupLabel(label) }
            }
            list.forEachIndexed { index, row ->
                item(key = row.id) {
                    HistoryCard(row, index == 0, index == list.lastIndex, now, zone, open == row.id, { open = if (open == row.id) -1L else row.id }, actions)
                }
            }
        }
        if (model.history.isNotEmpty()) {
            item { Column(Modifier.padding(top = BridgeTokens.s12)) { FootNote("History is kept on this phone for 24 hours. Passwords and codes are never saved.") } }
        }
    }
}

@Composable
private fun HistoryCard(
    row: HistoryRow,
    first: Boolean,
    last: Boolean,
    now: Long,
    zone: java.util.TimeZone,
    expanded: Boolean,
    toggle: () -> Unit,
    actions: PhoneActions,
) {
    val c = Bridge.colors
    val title = FileRowText.middle(row.title.ifBlank { HistoryWords.kind(row.kind) }, 32)
    val word = FileRowText.word(row.status)
    val r = BridgeTokens.listRadius
    val z = BridgeTokens.s0
    val shape = RoundedCornerShape(if (first) r else z, if (first) r else z, if (last) r else z, if (last) r else z)
    Column(Modifier.fillMaxWidth().background(c.card, shape)) {
        if (!first) RowDivider()
        Surface(onClick = toggle, color = Color.Transparent, modifier = Modifier.fillMaxWidth().testTag("history-row-" + row.id)) {
            Row(
                Modifier.padding(horizontal = BridgeTokens.s14, vertical = BridgeTokens.s10),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s12),
            ) {
                FileBadge(FileKinds.forHistory(row.kind, row.title))
                Column(Modifier.weight(1f)) {
                    Text(title, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        HistoryWords.subtitle(row.kind, row.direction, row.size, row.at, now, zone),
                        color = c.muted,
                        fontFamily = Jakarta,
                        fontWeight = FontWeight.Medium,
                        fontSize = BridgeTokens.rowSub,
                        maxLines = 2,
                        // Its own semantics node, so the grey line stays findable inside the tappable row.
                        modifier = Modifier.semantics(mergeDescendants = true) {}.testTag("history-sub-" + row.id),
                    )
                }
                // The grey line already says when, so the right side shows the state word and the direction.
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(BridgeTokens.s4)) {
                    Text(
                        word,
                        color = if (row.status == "failed") c.roseInk else c.faint,
                        fontFamily = Jakarta,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = BridgeTokens.rowTime,
                        modifier = Modifier.testTag("history-state-" + row.id),
                    )
                    DirBox(row.direction == "out")
                }
            }
        }
        if (expanded) {
            Row(Modifier.fillMaxWidth().padding(start = BridgeTokens.s48(), end = BridgeTokens.s8, bottom = BridgeTokens.s4), horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s4)) {
                RowAction("Open", "history-open-" + row.id) { actions.openHistory(row.id) }
                RowAction("Resend", "history-resend-" + row.id) { actions.resendHistory(row.id) }
                RowAction("Delete", "history-delete-" + row.id) { actions.deleteHistory(row.id) }
            }
        }
    }
}

@Composable
private fun RowAction(text: String, tag: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = BridgeTokens.buttonMin).testTag(tag)) {
        Text(text, color = Bridge.colors.teal, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.rowSub)
    }
}

private fun BridgeTokens.s48() = fileIcon + s14 + s12 - s8
