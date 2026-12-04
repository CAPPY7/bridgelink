package app.bridgelink.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import app.bridgelink.android.R

/** One conversation row: avatar, number or name, last message, time, and how many texts. */
@Composable
fun ConversationRow(conv: Conversation, first: Boolean, last: Boolean, now: Long, zone: java.util.TimeZone, open: () -> Unit) {
    val c = Bridge.colors
    val r = BridgeTokens.listRadius
    val shape = RoundedCornerShape(if (first) r else BridgeTokens.s0, if (first) r else BridgeTokens.s0, if (last) r else BridgeTokens.s0, if (last) r else BridgeTokens.s0)
    Column(Modifier.fillMaxWidth().background(c.card, shape)) {
        if (!first) RowDivider()
        Surface(onClick = open, color = Color.Transparent, modifier = Modifier.fillMaxWidth().testTag("conv-" + conv.address)) {
            Row(
                Modifier.padding(horizontal = BridgeTokens.s14, vertical = BridgeTokens.s10),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s12),
            ) {
                Avatar(TextsWords.initials(conv.address), c.avatars[TextsWords.colorIndex(conv.address, c.avatars.size)])
                Column(Modifier.weight(1f)) {
                    Text(conv.address, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.rowTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        (if (conv.last.incoming) "" else "You: ") + conv.last.body,
                        color = c.muted,
                        fontFamily = Jakarta,
                        fontWeight = FontWeight.Medium,
                        fontSize = BridgeTokens.rowSub,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(BridgeTokens.s6)) {
                    val time = TextsWords.clock(conv.last.at, now, zone)
                    if (time.isNotEmpty()) Text(time, color = c.faint, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.rowTime)
                }
            }
        }
    }
}

/** The teal pencil at the bottom right. Starts a new text. */
@Composable
fun ComposeFab(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val c = Bridge.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(BridgeTokens.fabRadius),
        color = c.teal,
        shadowElevation = BridgeTokens.s6,
        modifier = modifier.size(BridgeTokens.fab).testTag("sms-new"),
    ) {
        Box(contentAlignment = Alignment.Center) { LineIcon(R.drawable.lc_pencil, "New text", c.onTeal, BridgeTokens.buttonIcon) }
    }
}

/** Settings for Texts under the list: on, steps, and the SIM when there are two. */
@Composable
fun TextsSettings(model: PhoneModel, actions: PhoneActions) {
    Column(verticalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
        SettingGroup(
            "Texts on this phone",
            listOf(
                {
                    ActionSetting(
                        R.drawable.lc_message_square,
                        if (model.smsOn) "Texts are on" else "Turn texts on",
                        if (model.smsOn) "Tap to ask for SMS access again." else "Read and reply from the Mac too.",
                        "sms-on",
                        actions::enableSms,
                    )
                },
                { ActionSetting(R.drawable.lc_info, "Show SMS steps", "Android may ask you to allow restricted settings first.", "sms-steps", actions::smsSteps) },
            ),
        )
        if (model.simCount > 1) SimField(model)
    }
}

@Composable
private fun SimField(model: PhoneModel) {
    OutlinedTextField(
        value = model.sim,
        onValueChange = { model.sim = it },
        modifier = Modifier.fillMaxWidth().testTag("sms-sim"),
        label = { Text("SIM, 0 or 1") },
        singleLine = true,
        shape = RoundedCornerShape(BridgeTokens.fieldRadius),
    )
}

/** Top bar inside a conversation: back, avatar, number, and "SMS". */
@Composable
fun ThreadTop(model: PhoneModel) {
    val c = Bridge.colors
    val address = model.smsThread.orEmpty()
    Row(Modifier.fillMaxWidth().padding(vertical = BridgeTokens.s4), verticalAlignment = Alignment.CenterVertically) {
        BackButton("Back to Texts", "thread-back") { model.smsThread = null }
        if (address.isEmpty()) {
            Text("New text", color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.pageTitle)
        } else {
            Avatar(TextsWords.initials(address), c.avatars[TextsWords.colorIndex(address, c.avatars.size)], BridgeTokens.avatarSmall)
            Column(Modifier.padding(start = BridgeTokens.s10).weight(1f)) {
                Text(address, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.tileTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("SMS", color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.rowSub)
            }
        }
    }
}

/** One conversation: bubbles oldest first, a "To" box for a new text, and the composer. */
@Composable
fun ThreadView(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val address = model.smsThread.orEmpty()
    val rows = if (address.isEmpty()) emptyList() else TextsWords.thread(model.messages, address)
    val now = System.currentTimeMillis()
    val zone = java.util.TimeZone.getDefault()
    val list = rememberLazyListState()
    LaunchedEffect(address, rows.size) { if (rows.isNotEmpty()) list.scrollToItem(rows.size) }
    Column(Modifier.fillMaxSize().imePadding()) {
        LazyColumn(
            state = list,
            modifier = Modifier.weight(1f).fillMaxWidth().testTag("thread"),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = BridgeTokens.s16, vertical = BridgeTokens.s6),
            verticalArrangement = Arrangement.spacedBy(BridgeTokens.s8),
        ) {
            item {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(BridgeTokens.s8)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s6)) {
                        LineIcon(R.drawable.lc_laptop, null, c.muted, BridgeTokens.dirIcon)
                        Text("Also shown on your Mac", color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.rowSub)
                    }
                    if (address.isEmpty()) {
                        OutlinedTextField(
                            value = model.smsTo,
                            onValueChange = { model.smsTo = it },
                            modifier = Modifier.fillMaxWidth().testTag("sms-to"),
                            label = { Text("Phone number") },
                            singleLine = true,
                            shape = RoundedCornerShape(BridgeTokens.fieldRadius),
                        )
                    }
                    if (model.simCount > 1) SimField(model)
                }
            }
            var lastDay = ""
            rows.forEach { sms ->
                val day = ThreadWords.day(sms.at, now, zone)
                if (day.isNotEmpty() && day != lastDay) {
                    lastDay = day
                    item(key = "day-" + sms.id) { DayPill(day) }
                }
                item(key = sms.id) { Bubble(sms, ThreadWords.time(sms.at, zone)) }
            }
        }
        Composer(model, actions, address)
    }
}

@Composable
private fun DayPill(day: String) {
    val c = Bridge.colors
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Text(
            day,
            color = c.muted,
            fontFamily = Jakarta,
            fontWeight = FontWeight.Bold,
            fontSize = BridgeTokens.dayText,
            modifier = Modifier.background(c.mint, RoundedCornerShape(BridgeTokens.s10)).padding(horizontal = BridgeTokens.s10, vertical = BridgeTokens.s2),
        )
    }
}

@Composable
private fun Bubble(sms: SmsRow, time: String) {
    val c = Bridge.colors
    val r = BridgeTokens.bubbleRadius
    val tail = BridgeTokens.bubbleTail
    val mine = !sms.incoming
    val shape = if (mine) RoundedCornerShape(r, r, tail, r) else RoundedCornerShape(r, r, r, tail)
    Box(Modifier.fillMaxWidth(), contentAlignment = if (mine) Alignment.CenterEnd else Alignment.CenterStart) {
        Column(
            Modifier
                .fillMaxWidth(BridgeTokens.bubbleMax)
                .wrapBubble(mine)
                .background(if (mine) c.teal else c.card, shape)
                .then(if (mine) Modifier else Modifier.border(BridgeTokens.hairline, c.line, shape))
                .padding(horizontal = BridgeTokens.s14, vertical = BridgeTokens.s10)
                .testTag("bubble-" + sms.id),
        ) {
            Text(sms.body, color = if (mine) c.onTeal else c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.bubbleText)
            if (time.isNotEmpty()) {
                Text(time, color = (if (mine) c.onTeal else c.ink).copy(alpha = 0.7f), fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.bubbleTime)
            }
        }
    }
}

/** Bubbles hug their text but never pass 78% of the width. */
private fun Modifier.wrapBubble(mine: Boolean): Modifier = this.then(Modifier.wrapContentWidth(if (mine) Alignment.End else Alignment.Start))

@Composable
private fun Composer(model: PhoneModel, actions: PhoneActions, address: String) {
    val c = Bridge.colors
    Column(Modifier.fillMaxWidth().background(c.card)) {
        Box(Modifier.fillMaxWidth().heightIn(min = BridgeTokens.hairline, max = BridgeTokens.hairline).background(c.line))
        Row(
            Modifier.fillMaxWidth().padding(horizontal = BridgeTokens.s12, vertical = BridgeTokens.s8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s10),
        ) {
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = BridgeTokens.composer)
                    .border(BridgeTokens.hairline, c.line, RoundedCornerShape(BridgeTokens.composer / 2))
                    .padding(horizontal = BridgeTokens.s16, vertical = BridgeTokens.s12),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (model.smsBody.isEmpty()) {
                    Text("Text message", color = c.faint, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.fieldText)
                }
                BasicTextField(
                    value = model.smsBody,
                    onValueChange = { model.smsBody = it },
                    textStyle = TextStyle(color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.fieldText),
                    cursorBrush = SolidColor(c.teal),
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth().testTag("sms-body").semantics { contentDescription = "Text message" },
                )
            }
            RoundIcon(R.drawable.lc_send, "Send text", "sms-send", {
                if (address.isNotEmpty()) model.smsTo = address
                actions.sendSms()
                val to = model.smsTo.trim()
                if (address.isEmpty() && model.smsBody.isEmpty() && to.isNotEmpty()) model.smsThread = to
            }, filled = true, size = BridgeTokens.composer)
        }
    }
}

object ThreadWords {
    fun time(at: Long, zone: java.util.TimeZone): String {
        if (at <= 0) return ""
        return java.text.SimpleDateFormat("HH:mm", java.util.Locale.US).apply { timeZone = zone }.format(java.util.Date(at))
    }

    /** "Today", "Yesterday", or "4 Dec". Empty without a time. */
    fun day(at: Long, now: Long, zone: java.util.TimeZone): String {
        if (at <= 0) return ""
        val label = TextsWords.clock(at, now, zone)
        return when {
            label.contains(":") -> "Today"
            label == "Yesterday" -> label
            else -> java.text.SimpleDateFormat("d MMM", java.util.Locale.US).apply { timeZone = zone }.format(java.util.Date(at))
        }
    }
}
