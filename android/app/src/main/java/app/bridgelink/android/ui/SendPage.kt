package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import app.bridgelink.android.R
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

@Composable
fun SendPage(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    DesignScroll {
        if (!model.status.startsWith("Paired") && !model.linked) {
            Text(
                "Pair first. Until then, Send will wait.",
                color = c.muted,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.testTag("send-wait"),
            )
        }
        SectionHeader("Choose what to send")
        TileRow {
            ActionTile(R.drawable.lc_file_text, c.iconWell, c.teal, "Choose file", "PDF, docs, photos, up to 4 GB", "send-file", actions::pickFile, Modifier.weight(1f))
            ActionTile(R.drawable.lc_image, c.iconWell, c.teal, "Text from photo", "Copy words from a picture", "text-photo", actions::pickTextPhoto, Modifier.weight(1f))
        }
        Text(
            "Files go one by one, not as a whole folder.",
            color = c.muted,
            style = MaterialTheme.typography.bodySmall,
        )
        if (model.ocrText.isNotEmpty()) {
            ListCard {
                Column(Modifier.padding(BridgeTokens.s16), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s8)) {
                    Text(model.ocrText, color = c.ink)
                    if (model.ocrWarn) {
                        Text("This looks sensitive. Send it only if you mean to.", color = MaterialTheme.colorScheme.error)
                    }
                    BigButton("Send to Mac clipboard", "ocr-send", actions::sendOcr)
                    BigButton("Cancel", "ocr-cancel", actions::cancelOcr, tonal = true)
                }
            }
        }
        SectionHeader("Or send a note")
        OutlinedTextField(
            value = model.message,
            onValueChange = { model.message = it },
            modifier = Modifier.fillMaxWidth().heightIn(min = BridgeTokens.noteMin).testTag("message"),
            placeholder = { Text("Type a note for the Mac…", color = c.faint) },
            label = { Text("Note for the Mac") },
            shape = RoundedCornerShape(BridgeTokens.tileRadius),
            colors = fieldColors(),
            minLines = 3,
        )
        PillButton("Send note", R.drawable.lc_send, "send", actions::sendNote, c.teal, c.onTeal)
        OutlinedTextField(
            value = model.link,
            onValueChange = { model.link = it },
            modifier = Modifier.fillMaxWidth().testTag("link"),
            label = { Text("Link to open on the Mac") },
            placeholder = { Text("https://…", color = c.faint) },
            leadingIcon = { LineIcon(R.drawable.lc_link, null, c.muted, BridgeTokens.buttonIcon) },
            shape = RoundedCornerShape(BridgeTokens.buttonRadius),
            colors = fieldColors(),
            singleLine = true,
        )
        BigButton("Open link on Mac", "send-link", actions::sendLink, tonal = true)
        if (model.transferDetail.isNotEmpty()) {
            SectionHeader("In progress")
            SendProgress(model, actions)
        }
        SectionHeader("Clipboard")
        ClipboardBlock(model, actions)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = Bridge.colors.card,
    unfocusedContainerColor = Bridge.colors.card,
    unfocusedBorderColor = Bridge.colors.line,
    focusedBorderColor = Bridge.colors.teal,
)

/** The send that is running now, with its percent bar, and the cancel button. */
@Composable
private fun SendProgress(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val detail = model.transferDetail
    val percent = SendWords.percent(detail)
    ListCard(Modifier.testTag("send-progress")) {
        Column(Modifier.padding(BridgeTokens.s16), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s12)) {
                FileBadge(if (detail.isEmpty()) FileKind.OTHER else FileKind.DOC)
                Column(Modifier.weight(1f)) {
                    Text(
                        if (detail.isEmpty()) "Nothing is sending" else model.transferTitle.ifEmpty { "Sending to the Mac" },
                        color = c.ink,
                        fontFamily = Jakarta,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = BridgeTokens.rowTitle,
                    )
                    if (detail.isEmpty()) {
                        Text("Pick a file or send a note.", color = c.muted, fontSize = BridgeTokens.rowSub)
                    } else {
                        Text(detail, color = c.muted, fontSize = BridgeTokens.rowSub, modifier = Modifier.testTag("transfer-detail"))
                    }
                }
                if (percent != null) {
                    Text("$percent%", color = c.teal, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.tileTitle)
                }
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
            // Only a running send can be cancelled. A finished one clears the row, so no stale button stays.
            if (detail.isNotEmpty()) BigButton("Cancel send", "cancel-file", actions::cancelFile, outlined = true)
        }
    }
}

/** Plain parsing for the Send page. No Android types, so the unit test can run it. */
object SendWords {
    /** "23% · 2.3 MB/s · 3 s left" gives 23. Anything else gives null, and no bar is drawn. */
    fun percent(detail: String): Int? {
        val match = Regex("^\\s*(\\d{1,3})%").find(detail) ?: return null
        val value = match.groupValues[1].toInt()
        return if (value in 0..100) value else null
    }
}

@Composable
private fun ClipboardBlock(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    Text(
        "Android shares the clipboard only while BridgeLink is open. Use Send clipboard here, the Send clipboard Quick Settings tile, or the button on the BridgeLink notification.",
        color = c.muted,
        style = MaterialTheme.typography.bodySmall,
    )
    PillButton("Send clipboard", R.drawable.lc_clipboard, "clipboard", actions::sendClipboard, c.mint, c.tealDeep)
    Text("Clipboard history", style = MaterialTheme.typography.titleMedium, color = c.ink)
    Text(
        "Off until you turn it on. Copies older than 24 hours are removed. The saved file is locked to this phone. Passwords are not kept.",
        color = c.muted,
        style = MaterialTheme.typography.bodySmall,
    )
    BigButton(
        if (model.clipHistory) "Turn off clipboard history" else "Keep clipboard history",
        "clip-history",
        actions::toggleClipHistory,
    )
    BigButton("Clear history", "clip-clear", actions::clearClips, tonal = true)
    OutlinedTextField(
        value = model.clipQuery,
        onValueChange = { model.clipQuery = it },
        modifier = Modifier.fillMaxWidth().testTag("clip-query"),
        label = { Text("Search history") },
        shape = RoundedCornerShape(BridgeTokens.buttonRadius),
        colors = fieldColors(),
        singleLine = true,
    )
    val shown = model.clips.filter { row ->
        model.clipQuery.isBlank() || row.text.contains(model.clipQuery, ignoreCase = true)
    }.take(12)
    if (shown.isEmpty()) {
        Text("Nothing in clipboard history yet.", color = c.muted)
    } else {
        ListCard {
            shown.forEachIndexed { index, row ->
                if (index > 0) RowDivider()
                Column(Modifier.padding(horizontal = BridgeTokens.s14, vertical = BridgeTokens.s10)) {
                    Text(
                        (if (row.pinned) "Pinned. " else "") + row.text.replace('\n', ' '),
                        color = c.ink,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s4)) {
                        ClipAction(if (row.pinned) "Unpin" else "Pin", "pin-" + row.id) { actions.pinClip(row.id) }
                        ClipAction("Use", "use-" + row.id) { actions.useClip(row.id) }
                        ClipAction("Delete", "delete-" + row.id) { actions.deleteClip(row.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun ClipAction(text: String, tag: String, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = Modifier.heightIn(min = BridgeTokens.buttonMin).testTag(tag)) {
        Text(text, color = Bridge.colors.teal, fontWeight = FontWeight.SemiBold)
    }
}
