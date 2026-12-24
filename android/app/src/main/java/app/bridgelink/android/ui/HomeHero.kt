package app.bridgelink.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.em
import app.bridgelink.android.R

/** What the hero shows. Pure, so the unit test can check the words without drawing. */
data class HeroFace(
    val on: Boolean,
    val word: String,
    val phoneLabel: String,
    val phoneLine: String,
    val macLabel: String,
    val macLine: String,
)

object HeroWords {
    const val PAIR_HINT = "On your Mac, open BridgeLink and press Pair new phone. Then scan the QR code."
    const val SAVED_HINT = "This phone is paired. It reconnects by itself when both are on the same Wi-Fi."
    val STEPS = listOf("Open BridgeLink on your Mac", "Press Pair new phone on the Mac", "Scan the QR with this phone")

    fun hint(macSaved: Boolean): String = if (macSaved) SAVED_HINT else PAIR_HINT

    fun face(model: PhoneModel): HeroFace {
        val phone = model.phoneName.trim()
        val battery = model.phoneBattery.takeIf { it.isNotBlank() && it != "—" }
        val phoneLine = listOfNotNull(if (phone.isEmpty()) null else "This phone", battery).joinToString(" · ").ifEmpty { "Android" }
        val mac = model.macName.trim()
        val macBattery = model.macBattery.takeIf { it.isNotBlank() && it != "—" }
        val macLine = when {
            model.linked -> macBattery?.let { "Battery $it" } ?: "Your Mac"
            mac.isEmpty() -> "Not paired yet"
            else -> "Saved Mac"
        }
        return HeroFace(
            on = model.linked,
            word = StatusText.word(model.linked, model.linkPhase),
            phoneLabel = phone.ifEmpty { "This phone" },
            phoneLine = phoneLine,
            macLabel = mac.ifEmpty { "Mac" },
            macLine = macLine,
        )
    }
}

/** The connection card: solid native surface with a subtle border; phone, lock, Mac; one status word; one main button. */
@Composable
fun HeroCard(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val face = HeroWords.face(model)
    val on = face.on
    val shape = RoundedCornerShape(BridgeTokens.heroRadius)
    val border = if (on) c.teal.copy(alpha = 0.30f) else c.line
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card)
            .border(BridgeTokens.hairline, border, shape)
            .padding(BridgeTokens.heroPad)
            .testTag("home-hero"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DeviceTile(R.drawable.lc_smartphone, face.phoneLabel, face.phoneLine, on, Modifier.weight(1f).testTag("hero-phone"))
            LockBridge(on)
            DeviceTile(R.drawable.lc_laptop, face.macLabel, face.macLine, on, Modifier.weight(1f).testTag("hero-mac"))
        }
        Row(
            modifier = Modifier.padding(top = BridgeTokens.s16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s10),
        ) {
            StatusDot(model)
            Text(
                face.word,
                color = c.ink,
                fontFamily = Jakarta,
                fontWeight = FontWeight.Bold,
                fontSize = BridgeTokens.heroTitle,
                letterSpacing = (-0.03).em,
                modifier = Modifier.testTag("home-status").semantics { heading() },
            )
        }
        Text(
            StatusText.detail(model.linked, model.linkPhase, model.status),
            color = c.muted,
            fontFamily = Jakarta,
            fontWeight = FontWeight.Medium,
            fontSize = BridgeTokens.heroMeta,
            modifier = Modifier.padding(top = BridgeTokens.s4).testTag("home-detail"),
        )
        if (on) {
            PillButton(
                "Send to Mac",
                R.drawable.lc_send,
                "hero-send",
                { model.page = Page.Send },
                c.teal,
                c.onTeal,
                Modifier.padding(top = BridgeTokens.s16),
            )
        } else {
            PillButton(
                "Scan the Mac QR",
                R.drawable.lc_qr_code,
                "scan",
                actions::scan,
                c.teal,
                c.onTeal,
                Modifier.padding(top = BridgeTokens.s16),
            )
            Text(
                HeroWords.hint(model.macSaved),
                color = c.muted,
                fontFamily = Jakarta,
                fontWeight = FontWeight.Medium,
                fontSize = BridgeTokens.helpText,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = BridgeTokens.s8),
            )
        }
    }
}

@Composable
private fun DeviceTile(@DrawableRes icon: Int, label: String, line: String, on: Boolean, modifier: Modifier) {
    val c = Bridge.colors
    Column(
        modifier = modifier.padding(horizontal = BridgeTokens.s4, vertical = BridgeTokens.s4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(BridgeTokens.bigWell)
                .clip(RoundedCornerShape(BridgeTokens.bigWellRadius))
                .background(if (on) c.iconWell else c.bg),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(icon, null, if (on) c.teal else c.muted, BridgeTokens.deviceGlyph)
        }
        Text(
            label,
            color = c.ink,
            fontFamily = Jakarta,
            fontWeight = FontWeight.Bold,
            fontSize = BridgeTokens.deviceName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = BridgeTokens.s6),
        )
        Text(
            line,
            color = c.muted,
            fontFamily = Jakarta,
            fontWeight = FontWeight.Medium,
            fontSize = BridgeTokens.deviceSub,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The wire and the lock between the two devices. Solid when linked, dashed when not. */
@Composable
private fun LockBridge(on: Boolean) {
    val c = Bridge.colors
    val wire = if (on) c.teal.copy(alpha = 0.45f) else c.line
    Box(Modifier.width(BridgeTokens.bridgeWidth).height(BridgeTokens.icon), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxWidth().height(BridgeTokens.wire)) {
            drawLine(
                wire,
                Offset(0f, size.height / 2),
                Offset(size.width, size.height / 2),
                strokeWidth = size.height,
                cap = StrokeCap.Round,
                pathEffect = if (on) null else PathEffect.dashPathEffect(floatArrayOf(BridgeTokens.wireDash.toPx(), BridgeTokens.wireDash.toPx())),
            )
        }
        Box(
            modifier = Modifier
                .size(BridgeTokens.lock + BridgeTokens.lockRing * 2)
                .clip(CircleShape)
                .background(if (on) c.mint else c.bg),
            contentAlignment = Alignment.Center,
        ) {
            LineIcon(R.drawable.lc_lock, if (on) "Encrypted" else "Not linked", if (on) c.teal else c.faint, BridgeTokens.lockIcon)
        }
    }
}

@Composable
private fun StatusDot(model: PhoneModel) {
    val c = Bridge.colors
    val kind = StatusText.dot(model.linked, model.linkPhase)
    val color = when {
        model.linkPhase == "FATAL" && !model.linked -> MaterialTheme.colorScheme.error
        kind == "on" -> c.ok
        kind == "wait" -> c.wait
        else -> c.idleDot
    }
    Box(
        modifier = Modifier
            .size(BridgeTokens.statusDot + BridgeTokens.dotRing * 2)
            .clip(CircleShape)
            .background(if (kind == "on") color.copy(alpha = 0.18f) else Color.Transparent),
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.size(BridgeTokens.statusDot).clip(CircleShape).background(color))
    }
}

/** Not paired yet: three plain steps under the quick actions. */
@Composable
fun HowToConnect() {
    val c = Bridge.colors
    val steps = HeroWords.STEPS
    ListCard(Modifier.testTag("how-to-connect")) {
        steps.forEachIndexed { index, step ->
            if (index > 0) RowDivider()
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = BridgeTokens.s14, vertical = BridgeTokens.s12),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s14),
            ) {
                Box(
                    modifier = Modifier.size(BridgeTokens.stepBadge).clip(RoundedCornerShape(BridgeTokens.stepRadius)).background(c.mint),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("${index + 1}", color = c.teal, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.badgeText)
                }
                Text(step, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.stepText)
            }
        }
    }
}
