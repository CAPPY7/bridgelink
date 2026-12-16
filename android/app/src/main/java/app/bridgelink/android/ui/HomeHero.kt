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
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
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

/** The connection card: phone, lock, Mac; one status word; one main button. */
@Composable
fun HeroCard(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val face = HeroWords.face(model)
    val on = face.on
    val ink = if (on) c.heroInk else c.ink
    val muted = if (on) c.heroMuted else c.muted
    val shape = RoundedCornerShape(BridgeTokens.heroRadius)
    val fill = if (on) {
        Brush.linearGradient(listOf(c.heroTop, c.heroMid, c.heroEnd), start = Offset.Zero, end = Offset.Infinite)
    } else {
        Brush.linearGradient(listOf(c.offTop, c.offEnd), start = Offset.Zero, end = Offset.Infinite)
    }
    val glow = c.heroGlow
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(fill)
            .then(if (on) Modifier else Modifier.border(BridgeTokens.hairline, c.line, shape))
            .drawBehind {
                if (on) {
                    drawCircle(
                        Brush.radialGradient(listOf(glow, Color.Transparent), center = Offset(size.width, 0f), radius = size.width * 0.6f),
                        radius = size.width * 0.6f,
                        center = Offset(size.width, 0f),
                    )
                }
            }
            .padding(BridgeTokens.heroPad)
            .testTag("home-hero"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            DeviceTile(R.drawable.lc_smartphone, face.phoneLabel, face.phoneLine, on, Modifier.weight(1f).testTag("hero-phone"))
            LockBridge(on)
            DeviceTile(R.drawable.lc_laptop, face.macLabel, face.macLine, on, Modifier.weight(1f).testTag("hero-mac"))
        }
        Row(
            modifier = Modifier.padding(top = BridgeTokens.s14),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s10),
        ) {
            StatusDot(model)
            Text(
                face.word,
                color = ink,
                fontFamily = Jakarta,
                fontWeight = FontWeight.Bold,
                fontSize = BridgeTokens.heroTitle,
                letterSpacing = (-0.03).em,
                modifier = Modifier.testTag("home-status").semantics { heading() },
            )
        }
        Text(
            StatusText.detail(model.linked, model.linkPhase, model.status),
            color = muted,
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
                c.heroButton,
                c.heroButtonInk,
                Modifier.padding(top = BridgeTokens.s14),
            )
        } else {
            PillButton(
                "Scan the Mac QR",
                R.drawable.lc_qr_code,
                "scan",
                actions::scan,
                c.teal,
                c.onTeal,
                Modifier.padding(top = BridgeTokens.s14),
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
    val ink = if (on) c.heroInk else c.ink
    val shape = RoundedCornerShape(BridgeTokens.deviceRadius)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (on) c.heroGlass else c.teal.copy(alpha = 0.08f))
            .border(BridgeTokens.hairline, if (on) c.heroGlassLine else c.line, shape)
            .padding(horizontal = BridgeTokens.s6, vertical = BridgeTokens.s10),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        LineIcon(icon, null, ink, BridgeTokens.deviceGlyph)
        Text(
            label,
            color = ink,
            fontFamily = Jakarta,
            fontWeight = FontWeight.Bold,
            fontSize = BridgeTokens.deviceName,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = BridgeTokens.s4),
        )
        Text(
            line,
            color = if (on) c.heroMuted else c.muted,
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
    val wire = if (on) c.linkGlow else c.faint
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
                .background(if (on) c.linkGlow.copy(alpha = 0.22f) else c.line),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier.size(BridgeTokens.lock).clip(CircleShape).background(if (on) c.heroInk else c.card),
                contentAlignment = Alignment.Center,
            ) {
                LineIcon(R.drawable.lc_lock, if (on) "Encrypted" else "Not linked", if (on) c.tealDeep else c.faint, BridgeTokens.lockIcon)
            }
        }
    }
}

@Composable
private fun StatusDot(model: PhoneModel) {
    val c = Bridge.colors
    val kind = StatusText.dot(model.linked, model.linkPhase)
    val color = when {
        model.linkPhase == "FATAL" && !model.linked -> MaterialTheme.colorScheme.error
        kind == "on" -> c.liveDot
        kind == "wait" -> c.wait
        else -> c.idleDot
    }
    Box(
        modifier = Modifier
            .size(BridgeTokens.statusDot + BridgeTokens.dotRing * 2)
            .clip(CircleShape)
            .background(if (kind == "on") color.copy(alpha = 0.22f) else Color.Transparent),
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
