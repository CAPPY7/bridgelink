package app.bridgelink.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import app.bridgelink.android.R

/** Small uppercase label above a group, like "TODAY" or "PAIRING". */
@Composable
fun GroupLabel(text: String) {
    Text(
        text.uppercase(),
        color = Bridge.colors.faint,
        fontFamily = Jakarta,
        fontWeight = FontWeight.Bold,
        fontSize = BridgeTokens.groupLabel,
        letterSpacing = 0.06.em,
        modifier = Modifier.padding(start = BridgeTokens.s4, top = BridgeTokens.s4),
    )
}

/** A row of filter chips. Only the chosen one is filled. */
@Composable
fun ChipRow(options: List<Pair<String, String>>, chosen: String, tagPrefix: String, onChoose: (String) -> Unit) {
    val c = Bridge.colors
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s8),
    ) {
        options.forEach { (key, label) ->
            val on = key == chosen
            Surface(
                onClick = { onChoose(key) },
                shape = RoundedCornerShape(BridgeTokens.chipRadius),
                color = if (on) c.teal else c.card,
                border = BorderStroke(BridgeTokens.hairline, if (on) c.teal else c.line),
                // Surface(onClick) keeps a 48 dp touch target around the 34 dp chip.
                modifier = Modifier
                    .testTag("$tagPrefix-$key")
                    .semantics { selected = on },
            ) {
                Box(
                    Modifier.height(BridgeTokens.chip).padding(horizontal = BridgeTokens.s14),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, color = if (on) c.onTeal else c.muted, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.chipText)
                }
            }
        }
    }
}

/** The white search box with a magnifier, as on Texts and Files. */
@Composable
fun SearchField(value: String, onChange: (String) -> Unit, placeholder: String, tag: String) {
    val c = Bridge.colors
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = BridgeTokens.field)
            .clip(RoundedCornerShape(BridgeTokens.fieldRadius))
            .background(c.card)
            .border(BridgeTokens.hairline, c.line, RoundedCornerShape(BridgeTokens.fieldRadius))
            .padding(horizontal = BridgeTokens.s14),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s10),
    ) {
        LineIcon(R.drawable.lc_search, null, c.faint, BridgeTokens.buttonIcon)
        Box(Modifier.weight(1f)) {
            if (value.isEmpty()) {
                Text(placeholder, color = c.faint, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.fieldText)
            }
            BasicTextField(
                value = value,
                onValueChange = onChange,
                singleLine = true,
                textStyle = TextStyle(color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.fieldText),
                cursorBrush = SolidColor(c.teal),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                modifier = Modifier.fillMaxWidth().testTag(tag).semantics { contentDescription = placeholder },
            )
        }
    }
}

/** Mint strip with a status dot: "Connected to Studio", "Alerts from Studio". */
@Composable
fun LiveBanner(text: String, live: Boolean, tag: String, trailing: String = "") {
    val c = Bridge.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BridgeTokens.bannerRadius))
            .background(c.mint)
            .padding(horizontal = BridgeTokens.s14, vertical = BridgeTokens.s12)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s10),
    ) {
        Box(
            Modifier
                .size(BridgeTokens.liveDot + BridgeTokens.liveRing * 2)
                .clip(CircleShape)
                .background(if (live) c.okSoft else c.line),
            contentAlignment = Alignment.Center,
        ) {
            Box(Modifier.size(BridgeTokens.liveDot).clip(CircleShape).background(if (live) c.ok else c.idleDot))
        }
        Text(
            text,
            color = c.teal,
            fontFamily = Jakarta,
            fontWeight = FontWeight.SemiBold,
            fontSize = BridgeTokens.bannerText,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (trailing.isNotEmpty()) {
            Text(trailing, color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.rowSub)
        }
    }
}

/** The switch used on every redesigned page: teal when on, grey when off, a little smaller than Material. */
@Composable
fun BridgeSwitch(on: Boolean, tag: String, label: String, toggle: () -> Unit) {
    val c = Bridge.colors
    Switch(
        checked = on,
        onCheckedChange = { toggle() },
        colors = SwitchDefaults.colors(
            checkedTrackColor = c.teal,
            checkedThumbColor = c.switchThumbOn,
            checkedBorderColor = c.teal,
            uncheckedTrackColor = c.switchOff,
            uncheckedThumbColor = c.card,
            uncheckedBorderColor = c.switchOff,
        ),
        thumbContent = null,
        modifier = Modifier
            .scale(BridgeTokens.switchScale)
            .testTag(tag)
            .semantics {
                contentDescription = label
                stateDescription = if (on) "On" else "Off"
            },
    )
}

/** Small grey chevron at the end of a row that opens something. */
@Composable
fun Chevron() {
    LineIcon(R.drawable.lc_chevron_right, null, Bridge.colors.faint, BridgeTokens.chevron)
}

/**
 * One settings row: icon well, title, optional grey line, and a trailing control.
 * With onClick the whole row is the button.
 */
@Composable
fun SettingRow(
    @DrawableRes icon: Int,
    title: String,
    sub: String = "",
    tag: String = "",
    onClick: (() -> Unit)? = null,
    trailing: @Composable RowScope.() -> Unit = {},
) {
    val c = Bridge.colors
    val base = Modifier.fillMaxWidth().heightIn(min = BridgeTokens.settingRowMin)
    val tagged = if (tag.isEmpty()) base else base.testTag(tag)
    val body: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = BridgeTokens.s14, vertical = BridgeTokens.s8),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s12),
        ) {
            IconWell(icon, c.iconWell, c.teal)
            Column(Modifier.weight(1f)) {
                Text(title, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.settingTitle)
                if (sub.isNotEmpty()) {
                    Text(sub, color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.settingSub)
                }
            }
            trailing()
        }
    }
    if (onClick != null) {
        Surface(onClick = onClick, color = Color.Transparent, modifier = tagged) { body() }
    } else {
        Box(tagged, contentAlignment = Alignment.CenterStart) { body() }
    }
}

/** A settings row whose control is a switch. Tapping the row or the switch calls the same toggle. */
@Composable
fun SwitchSetting(@DrawableRes icon: Int, title: String, sub: String, on: Boolean, tag: String, toggle: () -> Unit) {
    SettingRow(icon, title, sub, tag = "$tag-row", onClick = toggle) {
        BridgeSwitch(on, tag, title, toggle)
    }
}

/** A row that runs an action or opens a page: trailing chevron. */
@Composable
fun ActionSetting(@DrawableRes icon: Int, title: String, sub: String, tag: String, onClick: () -> Unit) {
    SettingRow(icon, title, sub, tag = tag, onClick = onClick) { Chevron() }
}

/** Card holding settings rows with hairlines between them. */
@Composable
fun SettingGroup(label: String, rows: List<@Composable () -> Unit>) {
    Column(verticalArrangement = Arrangement.spacedBy(BridgeTokens.s6)) {
        GroupLabel(label)
        ListCard {
            rows.forEachIndexed { index, row ->
                if (index > 0) RowDivider()
                row()
            }
        }
    }
}

/** Round letter avatar for a texting contact. */
@Composable
fun Avatar(text: String, color: Color, size: androidx.compose.ui.unit.Dp = BridgeTokens.avatar) {
    Box(Modifier.size(size).clip(CircleShape).background(color), contentAlignment = Alignment.Center) {
        if (text.isEmpty()) {
            LineIcon(R.drawable.lc_user_round, null, Bridge.colors.fileInk, BridgeTokens.fileGlyph)
        } else {
            Text(text, color = Bridge.colors.fileInk, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.avatarText)
        }
    }
}

/** Little square arrow: down-left for from the Mac, up-right for sent. */
@Composable
fun DirBox(sent: Boolean) {
    val c = Bridge.colors
    Box(
        Modifier.size(BridgeTokens.dirBox).clip(RoundedCornerShape(BridgeTokens.dirRadius)).background(if (sent) c.indigoWell else c.mint),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(
            if (sent) R.drawable.lc_arrow_up_right else R.drawable.lc_arrow_down_left,
            if (sent) "Sent" else "From the Mac",
            if (sent) c.indigoInk else c.teal,
            BridgeTokens.dirIcon,
        )
    }
}

/** Three-way switch like Smooth, Balanced, Sharp. */
@Composable
fun Segmented(options: List<Pair<String, String>>, chosen: String, tagPrefix: String, onChoose: (String) -> Unit) {
    val c = Bridge.colors
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(BridgeTokens.segmentRadius))
            .background(c.mint)
            .padding(BridgeTokens.s4)
            .testTag(tagPrefix),
        horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s2),
    ) {
        options.forEach { (key, label) ->
            val on = key == chosen
            Surface(
                onClick = { onChoose(key) },
                shape = RoundedCornerShape(BridgeTokens.segmentInner),
                color = if (on) c.card else Color.Transparent,
                shadowElevation = if (on) BridgeTokens.s1 else BridgeTokens.s0,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = BridgeTokens.segment)
                    .testTag("$tagPrefix-$key")
                    .semantics {
                        selected = on
                        role = Role.Tab
                    },
            ) {
                Box(Modifier.heightIn(min = BridgeTokens.segment), contentAlignment = Alignment.Center) {
                    Text(
                        label,
                        color = if (on) c.teal else c.muted,
                        fontFamily = Jakarta,
                        fontWeight = if (on) FontWeight.Bold else FontWeight.SemiBold,
                        fontSize = BridgeTokens.chipText,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Grey centred line under a list, like "History is kept on this phone for 24 hours." */
@Composable
fun FootNote(text: String, tag: String = "") {
    Text(
        text,
        color = Bridge.colors.faint,
        fontFamily = Jakarta,
        fontWeight = FontWeight.SemiBold,
        fontSize = BridgeTokens.footText,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(vertical = BridgeTokens.s4).then(if (tag.isEmpty()) Modifier else Modifier.testTag(tag)),
    )
}

/** Round icon button: mint, or teal when filled. Used by media keys and the text send button. */
@Composable
fun RoundIcon(
    @DrawableRes icon: Int,
    description: String,
    tag: String,
    onClick: () -> Unit,
    filled: Boolean = false,
    size: androidx.compose.ui.unit.Dp = BridgeTokens.ctrl,
) {
    val c = Bridge.colors
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (filled) c.teal else c.mint,
        modifier = Modifier.size(maxOf(size, BridgeTokens.buttonMin)).padding((maxOf(size, BridgeTokens.buttonMin) - size) / 2).testTag(tag),
    ) {
        Box(contentAlignment = Alignment.Center) {
            LineIcon(icon, description, if (filled) c.onTeal else c.ink, BridgeTokens.ctrlIcon)
        }
    }
}

/** Top bar icon button with a 48 dp touch target. */
@Composable
fun TopIcon(@DrawableRes icon: Int, description: String, tag: String, onClick: () -> Unit) {
    IconButton(onClick = onClick, modifier = Modifier.size(BridgeTokens.buttonMin).testTag(tag)) {
        LineIcon(icon, description, Bridge.colors.ink, BridgeTokens.navIcon)
    }
}

/** Back arrow at the start of the top bar. */
@Composable
fun BackButton(description: String, tag: String, onClick: () -> Unit) {
    Box(Modifier.padding(end = BridgeTokens.s4).widthIn(min = BridgeTokens.buttonMin)) {
        IconButton(onClick = onClick, modifier = Modifier.size(BridgeTokens.buttonMin).testTag(tag)) {
            LineIcon(R.drawable.lc_chevron_left, description, Bridge.colors.ink, BridgeTokens.navIcon)
        }
    }
}
