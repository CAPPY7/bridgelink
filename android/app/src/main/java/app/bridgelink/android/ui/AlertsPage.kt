package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import app.bridgelink.android.NotifyBlockList
import app.bridgelink.android.R

/** Words for the banners on Alerts and More. Pure, so the unit test can run it. */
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
 * Alerts: turn notification mirroring and Do Not Disturb sync on, choose which installed apps
 * may show on the Mac, and explain the sideload block if Android restricts access.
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
            val allApps = NotifyBlockList.merge(model.installedApps, model.blockedApps)
            val mutedCount = model.blockedApps.size
            GroupLabel(
                if (mutedCount == 0) "Apps allowed on the Mac"
                else if (mutedCount == 1) "Apps allowed on the Mac · 1 muted"
                else "Apps allowed on the Mac · $mutedCount muted",
            )
            if (allApps.size > 5 || model.appQuery.isNotEmpty()) {
                SearchField(model.appQuery, { model.appQuery = it }, "Search installed apps", "block-app-search")
            }
            val shown = NotifyBlockList.filter(allApps, model.appQuery).take(40)
            ListCard(Modifier.testTag("block-app-list")) {
                if (shown.isEmpty()) {
                    Text(
                        if (allApps.isEmpty()) "Your installed apps will appear here so you can mute any app with one tap."
                        else "No installed app matches your search.",
                        color = c.muted,
                        fontFamily = Jakarta,
                        fontSize = BridgeTokens.settingSub,
                        modifier = Modifier.fillMaxWidth().padding(BridgeTokens.s16),
                    )
                } else {
                    shown.forEachIndexed { index, app ->
                        if (index > 0) RowDivider()
                        val allowed = app.pkg !in model.blockedApps
                        SwitchSetting(
                            R.drawable.lc_bell,
                            app.label,
                            if (allowed) "Showing on Mac" else "Kept off Mac",
                            allowed,
                            "app-toggle-" + app.pkg,
                        ) { actions.toggleBlockedApp(app.pkg) }
                    }
                }
            }
            EmptyState(
                Icons.Filled.Notifications,
                "Notifications go straight to your Mac",
                "When mirroring is on, new phone alerts appear on your Mac automatically. Turn off any app above to keep it private.",
            )
        }
    }
}
