package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import app.bridgelink.android.R

/**
 * Settings in grouped cards. Every switch reads a real model flag and calls its real toggle.
 * Rows without a known on/off state (clipboard sync, open links) are buttons, not fake switches.
 */
@Composable
fun SettingsPage(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    var byHand by rememberSaveable { mutableStateOf(false) }
    DesignScroll {
        SettingGroup(
            "Connection",
            listOf(
                {
                    SettingRow(
                        R.drawable.lc_laptop,
                        SettingsWords.macTitle(model.macName, model.linked),
                        LinkFace.explain(LinkFace.look(model.linked, model.linkPhase, model.status), model.status),
                        "settings-mac",
                    ) { LinkStrip(model, "link-settings", compact = true, showMac = false) }
                },
                { ActionSetting(R.drawable.lc_zap, "Keep me connected", "Let BridgeLink stay on in the background.", "battery", actions::batterySettings) },
                { ActionSetting(R.drawable.lc_wifi, "Find Mac on Wi-Fi", "Looks for BridgeLink on this network.", "find-mac", actions::findMac) },
            ),
        )
        SettingGroup(
            "Pairing",
            listOf<@Composable () -> Unit>(
                { ActionSetting(R.drawable.lc_qr_code, "Scan a new Mac QR", "", "scan-settings", actions::scan) },
            ) + (if (model.matchShown) listOf<@Composable () -> Unit>(
                { ActionSetting(R.drawable.lc_shield_check, "Codes match", "Confirm the code shown on both screens.", "confirm-settings", actions::confirm) },
            ) else emptyList()) + SettingsWords.savedMacRows(model.macName, model.macSaved, model.linked).map<String, @Composable () -> Unit> { row ->
                if (row == "use-saved-mac") {
                    { ActionSetting(R.drawable.lc_laptop, "Switch to this saved Mac", "", "use-saved-mac", actions::useSavedMac) }
                } else {
                    { ActionSetting(R.drawable.lc_key_round, "Forget this Mac", "", "forget", actions::forget) }
                }
            } + listOf<@Composable () -> Unit>(
                { ActionSetting(R.drawable.lc_pencil, if (byHand) "Hide details" else "Pair or rename by hand", "Pairing link, address, PIN, Mac name.", "pair-by-hand") { byHand = !byHand } },
            ),
        )
        if (byHand) ByHand(model, actions)
        SettingGroup(
            "Sharing",
            listOf<@Composable () -> Unit>(
                { ActionSetting(R.drawable.lc_clipboard, "Clipboard sync on or off", "", "clip-sync", actions::toggleClipboard) },
                { ActionSetting(R.drawable.lc_link, "Always open links", "Links from the Mac open without asking.", "links-always", actions::toggleLinks) },
                {
                    SwitchSetting(
                        R.drawable.lc_image,
                        if (model.photosOn) "Phone photos are on" else "Phone photos are off",
                        "The Mac Photos page stays empty while this is off.",
                        model.photosOn,
                        "photos-toggle",
                        actions::togglePhotos,
                    )
                },
            ) + if (model.partialPhotos) {
                listOf<@Composable () -> Unit>({ ActionSetting(R.drawable.lc_image, "Choose more photos", "Only the photos you picked are visible.", "photos-more", actions::chooseMorePhotos) })
            } else {
                emptyList()
            },
        )
        SettingGroup(
            "Notifications",
            listOf(
                {
                    SwitchSetting(
                        R.drawable.lc_phone,
                        if (model.callsOn) "Call alerts are on" else "Call alerts are off",
                        "A ringing call shows on the Mac with Decline.",
                        model.callsOn,
                        "calls-toggle",
                        actions::toggleCalls,
                    )
                },
                { ActionSetting(R.drawable.lc_moon, "Sync Do Not Disturb", "", "dnd", actions::dndAccess) },
                { ActionSetting(R.drawable.lc_bell_off, "Stop Mac ringing", "", "stop-ring", actions::stopRing) },
            ),
        )
        SettingGroup(
            "What the Mac may ask",
            listOf(
                {
                    SwitchSetting(
                        R.drawable.lc_eye,
                        "Show this phone's screen",
                        if (model.screenShareOn) "The Mac can ask. You tap Allow each time." else "The Mac cannot ask to see your screen.",
                        model.screenShareOn,
                        "mirror-flag",
                        actions::toggleScreenShare,
                    )
                },
                {
                    SwitchSetting(
                        R.drawable.lc_camera,
                        "Use this phone's camera",
                        if (model.cameraAskOn) "The Mac can ask. You tap Allow each time." else "The Mac cannot ask for the camera.",
                        model.cameraAskOn,
                        "camera-flag",
                        actions::toggleCameraAsk,
                    )
                },
                {
                    SwitchSetting(
                        R.drawable.lc_hand,
                        "Control this phone",
                        if (model.phoneControlOn) "Works only while screen share is running." else "The Mac cannot tap or type on this phone.",
                        model.phoneControlOn,
                        "control-flag",
                        actions::togglePhoneControl,
                    )
                },
            ),
        )
        LeaveLock(model, actions)
        SettingGroup(
            "Phone",
            listOf(
                { ActionSetting(R.drawable.lc_bug, "Send diagnostics", "", "diagnostics", actions::diagnostics) },
                { ActionSetting(R.drawable.lc_info, "Show setup again", "", "show-setup", actions::showSetup) },
                { ActionSetting(R.drawable.lc_rotate_ccw, "Reset BridgeLink", "Forgets the Mac and every setting.", "reset-app", actions::resetApp) },
            ),
        )
        GroupLabel("Permissions")
        ListCard(Modifier.testTag("permissions")) {
            Column(Modifier.padding(BridgeTokens.s14), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s4)) {
                Text("This list is checked every time you open Settings.", color = c.muted, fontFamily = Jakarta, fontSize = BridgeTokens.settingSub)
                if (model.permLines.isEmpty()) {
                    Text("Open this page again to refresh.", color = c.muted, fontFamily = Jakarta, fontSize = BridgeTokens.settingSub)
                }
                model.permLines.forEach { line ->
                    Text(line, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.settingSub)
                }
            }
        }
        SettingGroup(
            "About",
            listOf {
                SettingRow(R.drawable.lc_info, "BridgeLink", if (model.version.isNotEmpty()) "Version " + model.version else "Version unknown", "about")
            },
        )
        GroupLabel("Recent")
        ListCard {
            Column(Modifier.padding(BridgeTokens.s14)) { RecentList(model.lines) }
        }
    }
}

@Composable
private fun ByHand(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    ListCard(Modifier.testTag("pair-by-hand-card")) {
        Column(Modifier.padding(BridgeTokens.s14), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
            Field(model.pair, { model.pair = it }, "Or paste the pairing link", "pair")
            PillButton("Use pairing link", R.drawable.lc_link, "apply-link", actions::applyLink, c.mint, c.teal)
            Field(model.host, { model.host = it }, "Mac address", "host")
            Field(model.port, { model.port = it }, "Port", "port")
            Field(model.pin, { model.pin = it }, "PIN from the QR. Leave empty to match a code.", "pin")
            PillButton("Connect", R.drawable.lc_wifi, "connect", actions::connect, c.teal, c.onTeal)
            Field(model.macName, { model.macName = it }, "Name for this Mac", "mac-name")
            PillButton("Rename this Mac", R.drawable.lc_pencil, "rename-mac", actions::renameMac, c.mint, c.teal)
        }
    }
}

@Composable
private fun LeaveLock(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    GroupLabel("Lock the Mac when you leave")
    ListCard(Modifier.testTag("leave-lock")) {
        SwitchSetting(
            R.drawable.lc_bluetooth,
            if (model.lockOn) "Leave-lock is on" else "Leave-lock is off",
            if (model.lockOn) "The Mac locks when your phone walks away." else "Turn on to lock the Mac when your phone walks away.",
            model.lockOn,
            "lock-toggle",
            actions::toggleLock,
        )
        RowDivider()
        Column(Modifier.padding(BridgeTokens.s14), verticalArrangement = Arrangement.spacedBy(BridgeTokens.s10)) {
            Text(
                "The phone watches the Mac Bluetooth signal. When it stays weak, the Mac locks. This phone never unlocks the Mac. Charging, or At my desk, skips the lock.",
                color = c.muted,
                fontFamily = Jakarta,
                fontSize = BridgeTokens.settingSub,
            )
            Field(model.lockFar, { model.lockFar = it }, "How far, 40 close to 95 far", "lock-far")
            Field(model.lockDelay, { model.lockDelay = it }, "Wait this many seconds", "lock-delay")
        }
        RowDivider()
        ActionSetting(R.drawable.lc_laptop, if (model.atDesk) "I left the desk" else "I am at my desk", "", "at-desk", actions::toggleDesk)
        RowDivider()
        ActionSetting(R.drawable.lc_lock, "Save lock settings", "", "lock-save", actions::saveLock)
    }
}

@Composable
private fun Field(value: String, change: (String) -> Unit, label: String, tag: String) {
    OutlinedTextField(
        value = value,
        onValueChange = change,
        modifier = Modifier.fillMaxWidth().testTag(tag),
        label = { Text(label) },
        singleLine = true,
        shape = RoundedCornerShape(BridgeTokens.fieldRadius),
    )
}

/** Plain words for Settings. No Android types, so the unit test can run it. */
object SettingsWords {
    /**
     * The Connection card title. The saved or typed Mac name first. A connected phone with no saved
     * name says "Your Mac", never "No Mac paired yet" (that was the 1.3.1 bug).
     */
    fun macTitle(macName: String, linked: Boolean): String {
        val name = macName.trim()
        if (name.isNotEmpty()) return name
        return if (linked) "Your Mac" else "No Mac paired yet"
    }

    /**
     * Forget and Switch show only when they can do something: Switch needs a saved Mac name,
     * Forget needs a paired (or connected) Mac. Pressing Forget with nothing paired used to say "Forgot".
     */
    fun savedMacRows(macName: String, macSaved: Boolean, linked: Boolean): List<String> {
        val rows = mutableListOf<String>()
        if (macName.isNotBlank()) rows += "use-saved-mac"
        if (macSaved || linked) rows += "forget"
        return rows
    }
}
