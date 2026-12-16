package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.IconButton
import app.bridgelink.android.R

@Composable
fun HomePage(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val on = model.linked
    DesignScroll {
        HeroCard(model, actions)
        // Round feedback2: a file going either way shows its bar and Cancel on Home too.
        if (model.transferDetail.isNotEmpty()) FilesProgress(model, actions, "home-progress")
        if (model.status.contains("key changed", ignoreCase = true)) {
            BigButton("Forget this Mac and scan again", "repair", actions::repair)
        }
        if (model.status.startsWith("This Mac was paired with an older BridgeLink")) {
            BigButton("Forget this Mac", "forget-legacy", actions::forget)
        }
        if (model.status.startsWith("Match code")) {
            BigButton("Codes match", "confirm", actions::confirm)
        }
        SectionHeader("Quick actions")
        val wait = "Connect first"
        TileRow {
            ActionTile(R.drawable.lc_file_text, c.iconWell, c.teal, "Send file", if (on) "Photos or documents" else wait, "quick-file", actions::pickFile, Modifier.weight(1f), dimmed = !on)
            ActionTile(R.drawable.lc_sticky_note, c.indigoWell, c.indigoInk, "Send note", if (on) "Text or a link" else wait, "go-send", { model.page = Page.Send }, Modifier.weight(1f), dimmed = !on)
        }
        TileRow {
            ActionTile(R.drawable.lc_clipboard_list, c.amberWell, c.amberInk, "Clipboard", if (on) "Copy to the Mac" else wait, "quick-clipboard", actions::sendClipboard, Modifier.weight(1f), dimmed = !on)
            ActionTile(R.drawable.lc_radar, c.roseWell, c.roseInk, "Find my Mac", if (on) "Ring the laptop" else wait, "find-sound", actions::ringMac, Modifier.weight(1f), dimmed = !on)
        }
        if (!on && !model.macSaved) {
            SectionHeader("How to connect")
            HowToConnect()
        }
        SectionHeader("Recent activity", "See all", "show-received") {
            model.page = Page.History
            model.historyQuery = "file"
            actions.searchHistory()
        }
        RecentActivity(model, actions)
    }
}

/** The latest real History rows, sent and received, newest first (tap opens, the share icon shares). Link lines only when History is empty. */
@Composable
private fun RecentActivity(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val now = System.currentTimeMillis()
    val zone = java.util.TimeZone.getDefault()
    val items = RecentItems.merge(model.history, model.received, 5)
    val notes = if (items.isEmpty()) model.lines.take(3) else emptyList()
    ListCard(Modifier.testTag("recent-activity")) {
        LoadLine(model, "received") { actions.searchHistory() }
        if (items.isEmpty() && notes.isEmpty() && model.failed != "received" && model.loading != "received") {
            Text(
                PageStateCopy.empty("received"),
                color = c.muted,
                modifier = Modifier.padding(BridgeTokens.s16),
            )
        }
        items.forEachIndexed { index, item ->
            if (index > 0) RowDivider()
            ActivityRow(
                kind = FileKinds.forHistory(item.kind, item.title),
                title = FileRowText.middle(item.title, 40),
                line = app.bridgelink.android.protocol.HistoryWords.subtitle(item.kind, if (item.sent) "out" else "in", item.size, item.at, now, zone),
                tag = "open-" + item.id,
                onClick = { actions.openHistory(item.id) },
                trailing = if (!RecentItems.isFile(item.kind)) null else {
                    {
                        IconButton(onClick = { actions.shareHistory(item.id) }, modifier = Modifier.testTag("share-" + item.id)) {
                            LineIcon(R.drawable.lc_share_2, "Share " + item.title, c.muted, BridgeTokens.buttonIcon)
                        }
                    }
                },
            )
        }
        notes.forEachIndexed { index, line ->
            if (index > 0) RowDivider()
            ActivityRow(FileKind.NOTE, line, "Activity")
        }
    }
}

@Composable
fun MessagesPage(model: PhoneModel, actions: PhoneActions) {
    if (model.smsThread != null) {
        ThreadView(model, actions)
        return
    }
    var query by rememberSaveable { mutableStateOf("") }
    val now = System.currentTimeMillis()
    val zone = java.util.TimeZone.getDefault()
    val all = TextsWords.conversations(model.messages)
    val shown = TextsWords.search(all, query).take(50)
    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().testTag("texts-list"),
            contentPadding = PaddingValues(start = BridgeTokens.s16, end = BridgeTokens.s16, top = BridgeTokens.s4, bottom = BridgeTokens.fab + BridgeTokens.s32),
        ) {
            item {
                Column(Modifier.padding(bottom = BridgeTokens.s12), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s12)) {
                    LoadLine(model, "messages") { actions.refreshSms() }
                    if (all.isNotEmpty()) SearchField(query, { query = it }, "Search messages", "sms-search")
                    if (model.messages.isEmpty() && model.loading != "messages" && model.failed != "messages") {
                        EmptyState(
                            Icons.Filled.Email,
                            PageStateCopy.empty("messages"),
                            "Turn texts on, allow SMS, then tap Refresh. New texts also show on the Mac.",
                        )
                    }
                }
            }
            shown.forEachIndexed { index, conv ->
                item(key = conv.address) {
                    ConversationRow(conv, index == 0, index == shown.lastIndex, now, zone) { model.smsThread = conv.address }
                }
            }
            item {
                Column(Modifier.padding(top = BridgeTokens.s16)) { TextsSettings(model, actions) }
            }
        }
        ComposeFab(
            { model.smsTo = ""; model.smsThread = "" },
            Modifier.align(Alignment.BottomEnd).padding(end = BridgeTokens.s16, bottom = BridgeTokens.s16),
        )
    }
}
