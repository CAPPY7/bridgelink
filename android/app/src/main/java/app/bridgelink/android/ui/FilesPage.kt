package app.bridgelink.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import app.bridgelink.android.R

/**
 * Files: what is sending now, the three file actions, the shared folder, then recent files from
 * History (sent and received). Folder item counts in the mockup are not shown: the phone does not count them.
 */
@Composable
fun FilesPage(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    var chip by rememberSaveable { mutableStateOf("all") }
    var query by rememberSaveable { mutableStateOf("") }
    val now = System.currentTimeMillis()
    val zone = java.util.TimeZone.getDefault()
    DesignScroll {
        if (model.transferDetail.isNotEmpty()) FilesProgress(model, actions)
        LoadLine(model, "files") { actions.pickFile() }
        SearchField(query, { query = it }, "Search files", "files-search")
        ChipRow(
            listOf("all" to "All", "received" to "Received", "sent" to "Sent", "photos" to "Photos"),
            chip,
            "files-chip",
        ) { chip = it }
        GroupLabel("Send and sync")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
            FolderTile(R.drawable.lc_upload, "Send files", "To the Mac", "files-send", Modifier.weight(1f), actions::pickFile)
            FolderTile(R.drawable.lc_scan_line, "Scan", "Makes a PDF", "scan-doc", Modifier.weight(1f), actions::scanDoc)
            // Round feedback2: Shared Folder is hidden for now. SharedFolderGate.ON brings it back.
            if (app.bridgelink.android.protocol.SharedFolderGate.ON) {
                FolderTile(R.drawable.lc_folder_sync, "Shared", FolderWords.state(model.folderOn, model.folderPaused), "folder-on", Modifier.weight(1f), actions::syncFolder)
            }
        }
        if (app.bridgelink.android.protocol.SharedFolderGate.ON) SharedFolderCard(model, actions)
        GroupLabel("Recent")
        val items = FilesWords.filter(RecentItems.merge(model.history, model.received, 50), chip, query).take(20)
        ListCard(Modifier.testTag("files-recent")) {
            if (items.isEmpty() && model.loading != "files" && model.failed != "files") {
                Text(PageStateCopy.empty("files"), color = c.muted, fontSize = BridgeTokens.rowSub, modifier = Modifier.padding(BridgeTokens.s16))
            }
            items.forEachIndexed { index, item ->
                if (index > 0) RowDivider()
                ActivityRow(
                    kind = FileKinds.forHistory(item.kind, item.title),
                    title = FileRowText.middle(item.title, 40),
                    line = FilesWords.line(item, now, zone),
                    tag = "file-" + item.id,
                    onClick = { actions.openHistory(item.id) },
                    trailing = { DirBox(item.sent) },
                )
            }
        }
        FootNote("Scan makes a PDF when Google Play services can open the scanner. Other files stay closed on the Mac until you press Open.")
    }
}

object FolderWords {
    fun state(on: Boolean, paused: Boolean): String = when {
        !on -> "Off · turn on"
        paused -> "Paused"
        else -> "On · sync now"
    }
}

/** Small tile like the mockup's folder cards: icon well, title, one short line. */
@Composable
private fun FolderTile(icon: Int, title: String, line: String, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val c = Bridge.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(BridgeTokens.tileRadius),
        color = c.card,
        border = BorderStroke(BridgeTokens.hairline, if (c.dark) c.line else c.ink.copy(alpha = 0.05f)),
        modifier = modifier.testTag(tag),
    ) {
        Column(Modifier.padding(BridgeTokens.s12), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s2)) {
            IconWell(icon, c.iconWell, c.teal)
            Text(title, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.chipText, maxLines = 1, modifier = Modifier.padding(top = BridgeTokens.s6))
            Text(line, color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.tileSub, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** The shared folder: which folder, and pause or resume. Both switches (phone and Mac) must be on. */
@Composable
private fun SharedFolderCard(model: PhoneModel, actions: PhoneActions) {
    ListCard(Modifier.testTag("shared-folder")) {
        ActionSetting(R.drawable.lc_folder, "Shared folder", model.folderLabel, "folder-choose", actions::chooseFolder)
        RowDivider()
        ActionSetting(
            if (model.folderPaused) R.drawable.lc_play else R.drawable.lc_pause,
            if (model.folderPaused) "Resume sync" else "Pause sync",
            if (model.folderPaused) "New files wait until you resume." else "Turn it on in the Mac app too.",
            "folder-pause",
            actions::pauseFolder,
        )
    }
}

/** The file card: which file and which way, the bar, how much is left, and Cancel. Files and Home show it. */
@Composable
internal fun FilesProgress(model: PhoneModel, actions: PhoneActions, tag: String = "files-progress") {
    val c = Bridge.colors
    val detail = model.transferDetail
    val percent = SendWords.percent(detail)
    val word = FileRowText.word(if (model.failed == "files") "failed" else "sending")
    ListCard(Modifier.testTag(tag)) {
        Column(Modifier.padding(BridgeTokens.s14), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s8)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s12)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        if (model.failed == "files") word else model.transferTitle.ifEmpty { word },
                        color = c.ink,
                        fontFamily = Jakarta,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = BridgeTokens.rowTitle,
                        modifier = Modifier.testTag("transfer-word").semantics { liveRegion = LiveRegionMode.Polite },
                    )
                    Text(detail, color = c.muted, fontSize = BridgeTokens.rowSub, modifier = Modifier.testTag("transfer-detail"))
                }
                PillButton("Cancel", R.drawable.lc_circle_stop, "files-cancel", actions::cancelFile, c.roseWell, c.roseInk, Modifier.fillMaxWidth(0.42f))
            }
            if (percent != null) {
                LinearProgressIndicator(
                    progress = { percent / 100f },
                    modifier = Modifier.fillMaxWidth().height(BridgeTokens.progressBar).clip(RoundedCornerShape(BridgeTokens.progressBar)),
                    color = c.teal,
                    trackColor = c.mint,
                    drawStopIndicator = {},
                )
            }
        }
    }
}
