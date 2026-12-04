package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Smartphone
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Alignment
import androidx.compose.material3.OutlinedTextField
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import app.bridgelink.android.R

@Composable
fun HomePage(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val on = model.linked
    DesignScroll {
        HeroCard(model, actions)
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
        if (!on) {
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

/** Files from the Mac first (tap opens, the share icon shares), then the latest link lines. */
@Composable
private fun RecentActivity(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val now = System.currentTimeMillis()
    val zone = java.util.TimeZone.getDefault()
    val files = model.received.take(5)
    val notes = model.lines.take(3)
    ListCard(Modifier.testTag("recent-activity")) {
        LoadLine(model, "received") { actions.searchHistory() }
        if (files.isEmpty() && notes.isEmpty() && model.failed != "received" && model.loading != "received") {
            Text(
                PageStateCopy.empty("received"),
                color = c.muted,
                modifier = Modifier.padding(BridgeTokens.s16),
            )
        }
        files.forEachIndexed { index, row ->
            if (index > 0) RowDivider()
            ActivityRow(
                kind = FileKinds.of(row.name),
                title = FileRowText.middle(row.name, 40),
                line = app.bridgelink.android.protocol.HistoryWords.subtitle("file", "in", row.size, row.at, now, zone),
                tag = "open-" + row.id,
                onClick = { actions.openHistory(row.id) },
                trailing = {
                    IconButton(onClick = { actions.shareHistory(row.id) }, modifier = Modifier.testTag("share-" + row.id)) {
                        LineIcon(R.drawable.lc_share_2, "Share " + row.name, c.muted, BridgeTokens.buttonIcon)
                    }
                },
            )
        }
        notes.forEachIndexed { index, line ->
            if (index > 0 || files.isNotEmpty()) RowDivider()
            ActivityRow(FileKind.NOTE, line, "Activity")
        }
    }
}

@Composable
fun MessagesPage(model: PhoneModel, actions: PhoneActions) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(BridgeTokens.s24),
        verticalArrangement = Arrangement.spacedBy(BridgeTokens.s12),
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(BridgeTokens.s12)) {
                Text("Messages", style = MaterialTheme.typography.headlineMedium)
                if (model.messages.isEmpty() && model.loading != "messages" && model.failed != "messages") {
                    EmptyState(
                        Icons.Filled.Email,
                        PageStateCopy.empty("messages"),
                        "Turn texts on, allow SMS, then tap Refresh. New texts also show on the Mac.",
                    )
                }
                Text(
                    "Read and reply from the Mac, or from this phone. Android may ask you to allow restricted settings before SMS works on a sideloaded app.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LoadLine(model, "messages") { actions.refreshSms() }
                BigButton(if (model.smsOn) "Texts are on" else "Turn texts on", "sms-on", actions::enableSms)
                BigButton("Refresh texts", "sms-refresh", actions::refreshSms, tonal = true)
                BigButton("Show SMS steps", "sms-steps", actions::smsSteps, tonal = true)
                if (model.simCount > 1) {
                    OutlinedTextField(
                        value = model.sim,
                        onValueChange = { model.sim = it },
                        modifier = Modifier.fillMaxWidth().testTag("sms-sim"),
                        label = { Text("SIM, 0 or 1") },
                        singleLine = true,
                    )
                }
                OutlinedTextField(
                    value = model.smsTo,
                    onValueChange = { model.smsTo = it },
                    modifier = Modifier.fillMaxWidth().testTag("sms-to"),
                    label = { Text("Phone number") },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = model.smsBody,
                    onValueChange = { model.smsBody = it },
                    modifier = Modifier.fillMaxWidth().testTag("sms-body"),
                    label = { Text("Message") },
                    minLines = 2,
                )
                BigButton("Send text", "sms-send", actions::sendSms)
            }
        }
        items(model.messages.take(30), key = { it.id }) { sms ->
            Column {
                Text((if (sms.incoming) "From " else "To ") + sms.address, style = MaterialTheme.typography.titleSmall)
                Text(sms.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun RemotePage(model: PhoneModel, actions: PhoneActions) {
    DisposableEffect(Unit) {
        actions.media("watch")
        onDispose { actions.media("idle") }
    }
    PageScroll {
        Text("Remote", style = MaterialTheme.typography.headlineMedium)
        Text(model.nowPlaying, style = MaterialTheme.typography.titleMedium)
        Text(
            "These buttons control music on the Mac. The Mac can also control music on this phone when notification access is on.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BigButton("Play", "media-play", { actions.media("play") })
        BigButton("Pause", "media-pause", { actions.media("pause") }, tonal = true)
        BigButton("Next", "media-next", { actions.media("next") }, tonal = true)
        BigButton("Previous", "media-prev", { actions.media("previous") }, tonal = true)
        VolumeControl(model, actions)
        Text("Trackpad", style = MaterialTheme.typography.titleMedium)
        Text(
            if (model.trackpadOn) "On. Drag to move the Mac pointer. Two fingers scroll." else "Off. The Mac must allow BridgeLink under Accessibility.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        BigButton(if (model.trackpadOn) "Turn trackpad off" else "Turn trackpad on", "trackpad", actions::toggleTrackpad)
        Text(if (model.trackpadOn) "Phone trackpad: On" else "Phone trackpad: Off")
        Text(if (model.macAllows) "Mac allows it: Yes" else "Mac allows it: No — press Allow on the Mac")
        Text(
            if (model.macAccess) "Mac Accessibility: Yes"
            else "Mac Accessibility: No — on the Mac: System Settings, Privacy and Security, Accessibility, turn on BridgeLink",
        )
        if (model.macAllows && !model.macAccess) {
            Text("If BridgeLink is already on in Accessibility, remove it with the minus button and add it again. macOS sometimes keeps an old entry after an update.")
        }
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .height(BridgeTokens.preview)
                .testTag("trackpad")
                .pointerInput(model.trackpadOn, model.dragMode) {
                    if (!model.trackpadOn) return@pointerInput
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        var scrolling = false
                        var moved = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val pressed = event.changes.filter { it.pressed }
                            if (pressed.isEmpty()) break
                            if (pressed.size >= 2) {
                                scrolling = true
                                val delta = pressed[0].positionChange()
                                val sent = model.dragDelta(0.0, -delta.y.toDouble())
                                if (sent != null) actions.pointer("scroll", 0, sent[1], "")
                            } else if (!scrolling) {
                                val delta = pressed[0].positionChange()
                                if (delta.x != 0f || delta.y != 0f) {
                                    moved = true
                                    val kind = if (model.dragMode) "drag" else "move"
                                    val sent = model.dragDelta(delta.x.toDouble(), delta.y.toDouble())
                                    if (sent != null) actions.pointer(kind, sent[0], sent[1], "")
                                }
                            }
                            pressed.forEach { it.consume() }
                        }
                        val rest = model.dragUp()
                        if (rest != null && (moved || scrolling)) {
                            val kind = if (scrolling) "scroll" else if (model.dragMode) "drag" else "move"
                            actions.pointer(kind, rest[0], rest[1], "")
                        }
                        if (scrolling) {
                            // A two-finger scroll is not a click.
                        } else if (moved && model.dragMode) {
                            actions.pointer("drag_end", 0, 0, "")
                        } else if (!moved) {
                            actions.pointer("tap", 0, 0, "")
                        }
                    }
                },
            shape = RoundedCornerShape(BridgeTokens.s16),
            color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
            Box(Modifier.fillMaxWidth().height(BridgeTokens.preview).padding(BridgeTokens.s12)) {
                Text("Drag here. A short press clicks. Two fingers scroll.")
            }
        }
        BigButton("Right click", "right-click", { actions.pointer("right", 0, 0, "") }, tonal = true)
        BigButton(if (model.dragMode) "Dragging is on" else "Next drag holds the click", "drag-mode", { model.dragMode = !model.dragMode }, tonal = true)
        BigButton("Slide next", "slide-next", { actions.pointer("slide", 0, 0, "next") }, tonal = true)
        BigButton("Slide previous", "slide-prev", { actions.pointer("slide", 0, 0, "prev") }, tonal = true)
        BigButton("Laser pointer", "laser", { actions.pointer("laser", 1, 0, "") }, tonal = true)
        BigButton("Laser off", "laser-off", { actions.pointer("laser", 0, 0, "") }, tonal = true)
        OutlinedTextField(
            value = model.typeText,
            onValueChange = { model.typeText = it },
            modifier = Modifier.fillMaxWidth().testTag("type-text"),
            label = { Text("Type on the Mac") },
            singleLine = true,
        )
        BigButton("Type", "type-send", { actions.pointer("key", 0, 0, model.typeText) })
    }
}

/** Mac volume: a slider plus quieter and louder buttons. The value is sent when the finger lifts. */
@Composable
fun VolumeControl(model: PhoneModel, actions: PhoneActions) {
    val level = app.bridgelink.android.protocol.VolumeStep.parse(model.volume)?.toInt() ?: 50
    SectionCard {
        Text("Mac volume · $level%", style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("volume-label"))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s8)) {
            androidx.compose.material3.FilledTonalIconButton(
                onClick = {
                    val next = app.bridgelink.android.protocol.VolumeStep.nudge(model.volume, -app.bridgelink.android.protocol.VolumeStep.STEP)
                    model.volume = next.toString()
                    actions.media("volume:$next")
                },
                modifier = Modifier.testTag("volume-down"),
            ) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Remove, contentDescription = "Quieter") }
            androidx.compose.material3.Slider(
                value = level.toFloat(),
                onValueChange = { model.volume = it.toInt().toString() },
                onValueChangeFinished = { actions.media("volume:" + model.volume) },
                valueRange = 0f..100f,
                modifier = Modifier.weight(1f).testTag("volume"),
            )
            androidx.compose.material3.FilledTonalIconButton(
                onClick = {
                    val next = app.bridgelink.android.protocol.VolumeStep.nudge(model.volume, app.bridgelink.android.protocol.VolumeStep.STEP)
                    model.volume = next.toString()
                    actions.media("volume:$next")
                },
                modifier = Modifier.testTag("volume-up"),
            ) { androidx.compose.material3.Icon(androidx.compose.material.icons.Icons.Filled.Add, contentDescription = "Louder") }
        }
    }
}
