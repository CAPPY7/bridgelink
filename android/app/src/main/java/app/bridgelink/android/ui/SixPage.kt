package app.bridgelink.android.ui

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import app.bridgelink.android.R
import app.bridgelink.android.protocol.StageSix

/** Words for the Mirror page. Pure, so the unit test can run it. */
object MirrorWords {
    fun sharing(status: String): Boolean = status.startsWith("Sharing")

    /** The three tiles show the chosen quality's real target: picture, frame rate, and bitrate. */
    fun stats(quality: String): List<Pair<String, String>> {
        val p = StageSix.quality(quality.trim())
        val mbps = p.bitrate / 1_000_000.0
        val rate = String.format(java.util.Locale.US, "%.1f Mb/s", mbps).replace(".0 ", " ")
        return listOf("${p.height}p" to "Quality", "${p.fps} fps" to "Frame rate", rate to "Bitrate")
    }

    fun zoom(raw: String): Int = raw.trim().toIntOrNull()?.coerceIn(1, 8) ?: 1
}

@Composable
fun MirrorPage(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    val sharing = MirrorWords.sharing(model.mirrorStatus)
    DesignScroll {
        MirrorHero(model, sharing)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s8)) {
            MirrorWords.stats(model.mirrorQuality).forEach { (value, label) ->
                Column(
                    Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(BridgeTokens.s14))
                        .background(c.card)
                        .border(BridgeTokens.hairline, c.line, RoundedCornerShape(BridgeTokens.s14))
                        .padding(vertical = BridgeTokens.s10),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(value, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.tileTitle)
                    Text(label, color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.rowSub)
                }
            }
        }
        GroupLabel("Quality")
        Segmented(
            listOf("low" to "Smooth", "medium" to "Balanced", "high" to "Sharp"),
            StageSix.qualityName(model.mirrorQuality.trim()),
            "mirror-quality",
        ) { model.mirrorQuality = it }
        // Both stay on screen: the share state comes from status text, so Stop must never hide.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
            if (!sharing) PillButton("Share screen", R.drawable.lc_cast, "share-screen", actions::shareScreen, c.teal, c.onTeal, Modifier.weight(1f))
            PillButton(if (sharing) "Stop sharing" else "Stop", R.drawable.lc_circle_stop, "stop-share", actions::stopShare, c.roseWell, c.roseInk, Modifier.weight(if (sharing) 1f else 0.6f))
        }
        FootNote(StageSix.MIRROR_STEPS)
        SettingGroup(
            "Control from the Mac",
            listOf { ActionSetting(R.drawable.lc_hand, "Show control steps", "Back, Home, and Recents after Accessibility is on.", "control-steps", actions::controlSteps) },
        )
        GroupLabel("Camera for the Mac")
        ListCard(Modifier.testTag("camera-card")) {
            SettingRow(R.drawable.lc_switch_camera, "Camera", if (model.camFacing == "front") "Front camera" else "Back camera", "cam-facing", onClick = {
                model.camFacing = if (model.camFacing == "front") "back" else "front"
            }) {
                Text(if (model.camFacing == "front") "Use back" else "Use front", color = c.teal, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.rowSub)
            }
            RowDivider()
            SwitchSetting(R.drawable.lc_zap, "Flash", "", model.camFlash, "cam-flash") { model.camFlash = !model.camFlash }
            RowDivider()
            SwitchSetting(R.drawable.lc_mic, "Microphone", "", model.camMic, "cam-mic") { model.camMic = !model.camMic }
            RowDivider()
            val zoom = MirrorWords.zoom(model.camZoom)
            SettingRow(R.drawable.lc_search, "Zoom", "${zoom}x") {
                BridgeSlider(zoom.toFloat(), 1f..8f, 6, "cam-zoom", Modifier.width(BridgeTokens.mirrorWire * 3), { model.camZoom = it.toInt().toString() })
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
            PillButton("Start camera", R.drawable.lc_camera, "cam-start", actions::startCamera, c.teal, c.onTeal, Modifier.weight(1f))
            PillButton("Stop camera", R.drawable.lc_circle_stop, "cam-stop", actions::stopCamera, c.roseWell, c.roseInk, Modifier.weight(1f))
        }
        FootNote(StageSix.CAM_NOTE)
    }
}

@Composable
private fun MirrorHero(model: PhoneModel, sharing: Boolean) {
    val c = Bridge.colors
    val shape = RoundedCornerShape(BridgeTokens.heroRadius)
    val well = if (sharing) c.iconWell else c.bg
    val glyph = if (sharing) c.teal else c.muted
    val border = if (sharing) c.teal.copy(alpha = 0.35f) else c.line
    Column(
        Modifier
            .fillMaxWidth()
            .clip(shape)
            .background(c.card)
            .border(BridgeTokens.hairline, border, shape)
            .padding(BridgeTokens.heroPad)
            .testTag("mirror-hero"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(BridgeTokens.s10),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MirrorDevice(R.drawable.lc_smartphone, well, glyph)
            Box(Modifier.width(BridgeTokens.mirrorWire).height(BridgeTokens.wire).background(if (sharing) c.teal.copy(alpha = 0.45f) else c.line))
            MirrorDevice(R.drawable.lc_laptop, well, glyph)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s8)) {
            Box(Modifier.size(BridgeTokens.statusDot).clip(CircleShape).background(if (sharing) c.ok else c.idleDot))
            Text(
                if (sharing) "Sharing now" else "Share this screen",
                color = c.ink,
                fontFamily = Jakarta,
                fontWeight = FontWeight.Bold,
                fontSize = BridgeTokens.mirrorTitle,
                modifier = Modifier.testTag("mirror-title"),
            )
        }
        Text(
            if (sharing) "to " + BannerWords.mac(model.macName) else model.mirrorStatus,
            color = c.muted,
            fontFamily = Jakarta,
            fontWeight = FontWeight.Medium,
            fontSize = BridgeTokens.rowSub,
            textAlign = TextAlign.Center,
            modifier = Modifier.testTag("mirror-status"),
        )
    }
}

@Composable
private fun MirrorDevice(icon: Int, well: androidx.compose.ui.graphics.Color, ink: androidx.compose.ui.graphics.Color) {
    Box(
        Modifier
            .size(BridgeTokens.mirrorDevice)
            .clip(RoundedCornerShape(BridgeTokens.mirrorDeviceRadius))
            .background(well),
        contentAlignment = Alignment.Center,
    ) {
        LineIcon(icon, null, ink, BridgeTokens.mirrorGlyph)
    }
}
