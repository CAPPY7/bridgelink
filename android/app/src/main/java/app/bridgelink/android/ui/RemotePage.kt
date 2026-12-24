package app.bridgelink.android.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import app.bridgelink.android.R
import app.bridgelink.android.protocol.VolumeStep

/** Words for the Remote page. Pure, so the unit test can run it. */
object RemoteWords {
    fun hint(on: Boolean): String =
        if (on) "Slide to move the pointer\nTap to click · two fingers to scroll"
        else "The trackpad is off. Turn it on with the switch.\nThe Mac must allow BridgeLink under Accessibility."

    /** Lines shown only while something on the Mac still blocks the trackpad. */
    fun macLines(on: Boolean, allows: Boolean, access: Boolean): List<String> {
        if (!on || (allows && access)) return emptyList()
        val out = mutableListOf<String>()
        if (!allows) out += "Mac allows it: No. Press Allow on the Mac."
        if (!access) out += "Mac Accessibility: No. On the Mac: System Settings, Privacy and Security, Accessibility, turn on BridgeLink."
        if (allows && !access) out += "If BridgeLink is already on in Accessibility, remove it with the minus button and add it again. macOS sometimes keeps an old entry after an update."
        return out
    }

    /** "Playing Sunny - Ada" reads "Sunny - Ada"; the default line stays as it is. */
    fun title(nowPlaying: String): String = nowPlaying.removePrefix("Playing ").trim().ifEmpty { "Nothing is playing" }
}

@Composable
fun RemotePage(model: PhoneModel, actions: PhoneActions) {
    DisposableEffect(Unit) {
        actions.media("watch")
        onDispose { actions.media("idle") }
    }
    val c = Bridge.colors
    var keyboard by rememberSaveable { mutableStateOf(false) }
    var slides by rememberSaveable { mutableStateOf(false) }
    DesignScroll {
        Trackpad(model, actions)
        val lines = RemoteWords.macLines(model.trackpadOn, model.macAllows, model.macAccess)
        if (lines.isNotEmpty()) {
            ListCard(Modifier.testTag("trackpad-mac")) {
                Column(Modifier.padding(BridgeTokens.s14), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s6)) {
                    lines.forEach { Text(it, color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.settingSub) }
                }
            }
        }
        MediaCard(model, actions)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
            ToolTile(R.drawable.lc_keyboard, "Keyboard", keyboard, "keyboard", Modifier.weight(1f)) { keyboard = !keyboard }
            ToolTile(R.drawable.lc_move, if (model.dragMode) "Drag is on" else "Drag", model.dragMode, "drag-mode", Modifier.weight(1f)) { model.dragMode = !model.dragMode }
            ToolTile(R.drawable.lc_presentation, "Slides", slides, "slides", Modifier.weight(1f)) { slides = !slides }
        }
        if (keyboard) {
            ListCard(Modifier.testTag("keyboard-card")) {
                Column(Modifier.padding(BridgeTokens.s14), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
                    OutlinedTextField(
                        value = model.typeText,
                        onValueChange = { model.typeText = it },
                        modifier = Modifier.fillMaxWidth().testTag("type-text"),
                        label = { Text("Type on the Mac") },
                        singleLine = true,
                        shape = RoundedCornerShape(BridgeTokens.fieldRadius),
                    )
                    PillButton("Type", R.drawable.lc_text_cursor_input, "type-send", { actions.pointer("key", 0, 0, model.typeText) }, c.teal, c.onTeal)
                }
            }
        }
        if (slides) {
            ListCard(Modifier.testTag("slides-card")) {
                ActionSetting(R.drawable.lc_skip_forward, "Slide next", "", "slide-next") { actions.pointer("slide", 0, 0, "next") }
                RowDivider()
                ActionSetting(R.drawable.lc_skip_back, "Slide previous", "", "slide-prev") { actions.pointer("slide", 0, 0, "prev") }
                RowDivider()
                ActionSetting(R.drawable.lc_mouse_pointer_click, "Laser pointer", "", "laser") { actions.pointer("laser", 1, 0, "") }
                RowDivider()
                ActionSetting(R.drawable.lc_circle_stop, "Laser off", "", "laser-off") { actions.pointer("laser", 0, 0, "") }
            }
        }
    }
}

@Composable
private fun Trackpad(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val shape = RoundedCornerShape(BridgeTokens.padRadius)
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .border(BridgeTokens.hairline, c.line, shape)
            .background(c.iconWell),
    ) {
        Box(Modifier.fillMaxWidth().height(BridgeTokens.pad - BridgeTokens.padButton)) {
        Box(
            Modifier
                .fillMaxSize()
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
        ) {
            val dot = c.teal.copy(alpha = 0.2f)
            Canvas(Modifier.fillMaxSize()) {
                val gap = BridgeTokens.padDotGap.toPx()
                val r = BridgeTokens.padDot.toPx()
                var y = gap / 2
                while (y < size.height) {
                    var x = gap / 2
                    while (x < size.width) {
                        drawCircle(dot, r, Offset(x, y))
                        x += gap
                    }
                    y += gap
                }
            }
            Column(Modifier.align(Alignment.Center).padding(BridgeTokens.s16), horizontalAlignment = Alignment.CenterHorizontally) {
                LineIcon(R.drawable.lc_touchpad, null, c.teal, BridgeTokens.padIcon)
                Text("Trackpad", color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.padTitle, modifier = Modifier.padding(top = BridgeTokens.s8))
                Text(RemoteWords.hint(model.trackpadOn), color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.padHint, textAlign = TextAlign.Center)
            }
        }
            // A sibling above the pad, so a tap on the switch is never sent to the Mac as a click.
            Row(Modifier.align(Alignment.TopEnd).padding(BridgeTokens.s6), verticalAlignment = Alignment.CenterVertically) {
                Text(if (model.trackpadOn) "On" else "Off", color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.rowSub)
                BridgeSwitch(model.trackpadOn, "trackpad-toggle", "Phone trackpad", actions::toggleTrackpad)
            }
        }
        Row(Modifier.fillMaxWidth().background(c.card)) {
            PadButton("Left click", "left-click", Modifier.weight(1f)) { actions.pointer("tap", 0, 0, "") }
            Box(Modifier.width(BridgeTokens.hairline).height(BridgeTokens.padButton).background(c.line))
            PadButton("Right click", "right-click", Modifier.weight(1f)) { actions.pointer("right", 0, 0, "") }
        }
    }
}

@Composable
private fun PadButton(text: String, tag: String, modifier: Modifier, onClick: () -> Unit) {
    Surface(onClick = onClick, color = Color.Transparent, modifier = modifier.height(BridgeTokens.padButton).testTag(tag)) {
        Box(contentAlignment = Alignment.Center) {
            Text(text, color = Bridge.colors.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.tileTitle)
        }
    }
}

@Composable
private fun MediaCard(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    ListCard(Modifier.testTag("media-card")) {
        Column(Modifier.padding(BridgeTokens.s14), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s12)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s12)) {
                Box(
                    Modifier
                        .size(BridgeTokens.art)
                        .clip(RoundedCornerShape(BridgeTokens.artRadius))
                        .background(c.iconWell)
                        .border(BridgeTokens.hairline, c.line, RoundedCornerShape(BridgeTokens.artRadius)),
                    contentAlignment = Alignment.Center,
                ) {
                    LineIcon(R.drawable.lc_file_audio, null, c.teal, BridgeTokens.bigWellIcon)
                }
                Column(Modifier.weight(1f)) {
                    Text(RemoteWords.title(model.nowPlaying), color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.tileTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text("on the Mac", color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.rowSub)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                RoundIcon(R.drawable.lc_skip_back, "Previous", "media-prev", { actions.media("previous") })
                RoundIcon(R.drawable.lc_play, "Play", "media-play", { actions.media("play") }, filled = true, size = BridgeTokens.ctrlPlay)
                RoundIcon(R.drawable.lc_pause, "Pause", "media-pause", { actions.media("pause") }, filled = true, size = BridgeTokens.ctrlPlay)
                RoundIcon(R.drawable.lc_skip_forward, "Next", "media-next", { actions.media("next") })
            }
            VolumeControl(model, actions)
        }
    }
}

/** Mac volume: quieter and louder buttons around a slider. The value is sent when the finger lifts. */
@Composable
fun VolumeControl(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val level = VolumeStep.parse(model.volume)?.toInt() ?: 50
    Column {
        Text(
            "Mac volume · $level%",
            color = c.muted,
            fontFamily = Jakarta,
            fontWeight = FontWeight.SemiBold,
            fontSize = BridgeTokens.rowSub,
            modifier = Modifier.testTag("volume-label"),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = {
                    val next = VolumeStep.nudge(model.volume, -VolumeStep.STEP)
                    model.volume = next.toString()
                    actions.media("volume:$next")
                },
                modifier = Modifier.testTag("volume-down"),
            ) { LineIcon(R.drawable.lc_volume_1, "Quieter", c.muted, BridgeTokens.buttonIcon) }
            BridgeSlider(level.toFloat(), 0f..100f, 0, "volume", Modifier.weight(1f), { model.volume = it.toInt().toString() }) {
                actions.media("volume:" + model.volume)
            }
            IconButton(
                onClick = {
                    val next = VolumeStep.nudge(model.volume, VolumeStep.STEP)
                    model.volume = next.toString()
                    actions.media("volume:$next")
                },
                modifier = Modifier.testTag("volume-up"),
            ) { LineIcon(R.drawable.lc_volume_2, "Louder", c.muted, BridgeTokens.buttonIcon) }
        }
    }
}

@Composable
private fun ToolTile(icon: Int, title: String, on: Boolean, tag: String, modifier: Modifier, onClick: () -> Unit) {
    val c = Bridge.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(BridgeTokens.tileRadius),
        color = if (on) c.mint else c.card,
        border = androidx.compose.foundation.BorderStroke(BridgeTokens.hairline, if (on) c.teal else c.line),
        modifier = modifier.heightIn(min = BridgeTokens.tileMin).testTag(tag),
    ) {
        Column(
            Modifier.padding(BridgeTokens.s12),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(BridgeTokens.s8, Alignment.CenterVertically),
        ) {
            LineIcon(icon, null, c.teal, BridgeTokens.navIcon)
            Text(title, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.tileTitle, textAlign = TextAlign.Center, maxLines = 1)
        }
    }
}

/** Slider drawn like the mockup: a thin teal track and a round white knob with a teal ring. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun BridgeSlider(
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    tag: String,
    modifier: Modifier,
    change: (Float) -> Unit,
    done: () -> Unit = {},
) {
    val c = Bridge.colors
    val fraction = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    Slider(
        value = value,
        onValueChange = change,
        onValueChangeFinished = done,
        valueRange = range,
        steps = steps,
        colors = SliderDefaults.colors(thumbColor = c.teal, activeTrackColor = c.teal, inactiveTrackColor = c.line),
        thumb = {
            Box(
                Modifier
                    .size(BridgeTokens.sliderKnob)
                    .clip(CircleShape)
                    .background(c.card)
                    .border(BridgeTokens.sliderRing, c.teal, CircleShape),
            )
        },
        track = {
            Box(Modifier.fillMaxWidth().height(BridgeTokens.sliderTrack).clip(CircleShape).background(c.line)) {
                Box(Modifier.fillMaxWidth(fraction).height(BridgeTokens.sliderTrack).clip(CircleShape).background(c.teal))
            }
        },
        modifier = modifier.heightIn(min = BridgeTokens.buttonMin).testTag(tag),
    )
}
