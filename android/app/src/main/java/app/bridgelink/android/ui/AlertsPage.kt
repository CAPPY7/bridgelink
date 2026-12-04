package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.layout.fillMaxWidth
import app.bridgelink.android.R

/** Words for the mint banners on Alerts and More. Pure, so the unit test can run it. */
object BannerWords {
    fun mac(name: String): String = name.trim().ifEmpty { "your Mac" }

    fun alerts(linked: Boolean, macName: String): String =
        if (linked) "Alerts go to ${mac(macName)}" else "Alerts reach the Mac once it is connected"

    fun more(linked: Boolean, phase: String, status: String, macName: String): String =
        when (LinkFace.look(linked, phase, status)) {
            LinkLook.CONNECTED -> "Connected to ${mac(macName)}"
            LinkLook.CONNECTING -> "Connecting to ${mac(macName)}…"
            LinkLook.FAILED -> "Could not reach the Mac"
            LinkLook.DISCONNECTED -> "Not connected"
        }

    /** The Mac battery when the link is up and the Mac sent one. */
    fun battery(linked: Boolean, macBattery: String): String =
        if (linked && macBattery.any { it.isDigit() }) macBattery.trim() else ""
}

/**
 * Alerts. The phone does not keep a list of mirrored notifications, so there is no feed here:
 * the page turns mirroring on, keeps an app off the Mac, and explains the sideload block.
 */
@Composable
fun NotificationsPage(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    DesignScroll {
        LiveBanner(BannerWords.alerts(model.linked, model.macName), model.linked, "alerts-banner")
        SettingGroup(
            "On the Mac",
            listOf(
                { ActionSetting(R.drawable.lc_bell, "Turn on notification mirror", "Android asks for notification access once.", "mirror-page", actions::mirror) },
                { ActionSetting(R.drawable.lc_moon, "Sync Do Not Disturb", "Quiet the Mac when this phone is quiet.", "dnd-alerts", actions::dndAccess) },
            ),
        )
        if (model.restricted) {
            GroupLabel("Blocked by Android")
            ListCard(Modifier.testTag("restricted-card")) {
                Column(Modifier.padding(BridgeTokens.s16), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s8)) {
                    Text("Android is blocking notification access for this sideloaded app.", color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.settingTitle)
                    Text(app.bridgelink.android.protocol.RestrictedHelp.stepsText(), color = c.muted, fontFamily = Jakarta, fontSize = BridgeTokens.settingSub)
                }
                RowDivider()
                ActionSetting(R.drawable.lc_info, "Show me the steps", "", "restricted", actions::restrictedHelp)
            }
        } else {
            GroupLabel("Keep an app off the Mac")
            ListCard {
                Column(Modifier.padding(BridgeTokens.s14), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
                    OutlinedTextField(
                        value = model.blockApp,
                        onValueChange = { model.blockApp = it },
                        modifier = Modifier.fillMaxWidth().testTag("block-app"),
                        label = { Text("App package, like com.whatsapp") },
                        singleLine = true,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(BridgeTokens.fieldRadius),
                    )
                    PillButton("Block this app", R.drawable.lc_ban, "block-app-go", actions::blockNotify, c.mint, c.teal)
                }
            }
            EmptyState(
                Icons.Filled.Notifications,
                "No mirrored list is kept here.",
                "Banners show on the Mac. This page does not store the message text.",
            )
        }
    }
}
