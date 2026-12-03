package app.bridgelink.android.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag

@Composable
fun SettingsPage(model: PhoneModel, actions: PhoneActions) {
    PageScroll {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        LinkStrip(model, "link-settings")
        Text(
            StatusText.detail(model.linked, model.linkPhase, model.status),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text("Pair", style = MaterialTheme.typography.titleMedium)
        BigButton("Scan the Mac QR", "scan-settings", actions::scan)
        OutlinedTextField(
            value = model.pair,
            onValueChange = { model.pair = it },
            modifier = Modifier.fillMaxWidth().testTag("pair"),
            label = { Text("Or paste the pairing link") },
            singleLine = true,
        )
        BigButton("Use pairing link", "apply-link", actions::applyLink, tonal = true)
        BigButton("Find Mac on Wi-Fi", "find-mac", actions::findMac, tonal = true)
        OutlinedTextField(
            value = model.host,
            onValueChange = { model.host = it },
            modifier = Modifier.fillMaxWidth().testTag("host"),
            label = { Text("Mac address") },
            singleLine = true,
        )
        OutlinedTextField(
            value = model.port,
            onValueChange = { model.port = it },
            modifier = Modifier.fillMaxWidth().testTag("port"),
            label = { Text("Port") },
            singleLine = true,
        )
        OutlinedTextField(
            value = model.pin,
            onValueChange = { model.pin = it },
            modifier = Modifier.fillMaxWidth().testTag("pin"),
            label = { Text("PIN from the QR. Leave empty to match a code.") },
            singleLine = true,
        )
        BigButton("Connect", "connect", actions::connect)
        BigButton("Codes match", "confirm-settings", actions::confirm, tonal = true)
        BigButton("Forget this Mac", "forget", actions::forget, tonal = true)
        OutlinedTextField(
            value = model.macName,
            onValueChange = { model.macName = it },
            modifier = Modifier.fillMaxWidth().testTag("mac-name"),
            label = { Text("Name for this Mac") },
            singleLine = true,
        )
        BigButton("Rename this Mac", "rename-mac", actions::renameMac, tonal = true)
        BigButton("Switch to this saved Mac", "use-saved-mac", actions::useSavedMac, tonal = true)
        Text("Sharing", style = MaterialTheme.typography.titleMedium)
        BigButton("Clipboard sync on or off", "clip-sync", actions::toggleClipboard, tonal = true)
        BigButton("Always open links", "links-always", actions::toggleLinks, tonal = true)
        SwitchRow(
            if (model.callsOn) "Call alerts are on" else "Call alerts are off",
            "Off until you turn it on. A ringing call shows on the Mac with Decline.",
            model.callsOn,
            "calls-toggle",
            actions::toggleCalls,
        )
        SwitchRow(
            if (model.photosOn) "Phone photos are on" else "Phone photos are off",
            "Off until you turn it on. The Mac Photos page stays empty while this is off.",
            model.photosOn,
            "photos-toggle",
            actions::togglePhotos,
        )
        if (model.partialPhotos) {
            Text("Only the photos you picked are visible.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            BigButton("Choose more photos", "photos-more", actions::chooseMorePhotos, tonal = true)
        }
        BigButton("Sync Do Not Disturb", "dnd", actions::dndAccess, tonal = true)
        Text("Phone", style = MaterialTheme.typography.titleMedium)
        BigButton("Keep me connected", "battery", actions::batterySettings, tonal = true)
        BigButton("Send diagnostics", "diagnostics", actions::diagnostics, tonal = true)
        BigButton("Show setup again", "show-setup", actions::showSetup, tonal = true)
        Text("Permissions", style = MaterialTheme.typography.titleMedium)
        Text("This list is checked every time you open Settings.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (model.permLines.isEmpty()) {
            Text("Open this page again to refresh.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        model.permLines.forEach { line ->
            Text(line, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        BigButton("Reset BridgeLink", "reset-app", actions::resetApp, tonal = true)
        BigButton("Stop Mac ringing", "stop-ring", actions::stopRing, tonal = true)
        Text("Lock the Mac when you leave", style = MaterialTheme.typography.titleMedium)
        Text(
            if (model.lockOn) "On. The phone watches the Mac Bluetooth signal." else "Off.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            "When the signal stays weak, the Mac locks. This phone never unlocks the Mac. Charging, or At my desk, skips the lock.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = model.lockFar,
            onValueChange = { model.lockFar = it },
            modifier = Modifier.fillMaxWidth().testTag("lock-far"),
            label = { Text("How far, 40 close to 95 far") },
            singleLine = true,
        )
        OutlinedTextField(
            value = model.lockDelay,
            onValueChange = { model.lockDelay = it },
            modifier = Modifier.fillMaxWidth().testTag("lock-delay"),
            label = { Text("Wait this many seconds") },
            singleLine = true,
        )
        Text(if (model.lockOn) "On. The Mac locks when your phone walks away." else "Off. Turn on to lock the Mac when your phone walks away.")
        BigButton(if (model.lockOn) "Turn leave-lock off" else "Turn leave-lock on", "lock-toggle", actions::toggleLock)
        FlagSwitch(
            "Let the Mac show this phone's screen",
            if (model.screenShareOn) "On. The Mac can ask. You still tap Allow each time." else "Off. The Mac cannot ask to see your screen.",
            model.screenShareOn,
            "mirror-flag",
            actions::toggleScreenShare,
        )
        FlagSwitch(
            "Let the Mac use this phone's camera",
            if (model.cameraAskOn) "On. The Mac can ask. You still tap Allow each time." else "Off. The Mac cannot ask for the camera.",
            model.cameraAskOn,
            "camera-flag",
            actions::toggleCameraAsk,
        )
        FlagSwitch(
            "Let the Mac control this phone",
            if (model.phoneControlOn) "On. Works only while screen share is running." else "Off. The Mac cannot tap or type on this phone.",
            model.phoneControlOn,
            "control-flag",
            actions::togglePhoneControl,
        )
        BigButton(if (model.atDesk) "I left the desk" else "I am at my desk", "at-desk", actions::toggleDesk, tonal = true)
        BigButton("Save lock settings", "lock-save", actions::saveLock, tonal = true)
        if (model.version.isNotEmpty()) {
            Text("BridgeLink " + model.version, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("Recent", style = MaterialTheme.typography.titleMedium)
        RecentList(model.lines)
    }
}

@Composable
private fun SwitchRow(title: String, support: String, on: Boolean, tag: String, toggle: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = BridgeTokens.buttonMin),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(support, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = on, onCheckedChange = { toggle() }, modifier = Modifier.testTag(tag))
    }
}

@Composable
private fun FlagSwitch(title: String, status: String, on: Boolean, tag: String, toggle: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title)
            Text(status)
        }
        Switch(checked = on, onCheckedChange = { toggle() }, modifier = Modifier.testTag(tag))
    }
}
