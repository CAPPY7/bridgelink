package app.bridgelink.android.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics

enum class LinkLook { CONNECTING, CONNECTED, DISCONNECTED, FAILED }

/** Four link states. Home still uses StatusText. This is the bar and the second reader. */
object LinkFace {
    fun look(linked: Boolean, phase: String, status: String): LinkLook {
        val text = status.trim()
        if (phase == "FATAL" || text.startsWith("Could not") || text.startsWith("Needs attention")) {
            return LinkLook.FAILED
        }
        if (!linked && (phase == "CONNECTING" || phase == "BACKOFF" ||
                text.startsWith("Connecting") || text.startsWith("Reconnecting") || text.startsWith("Looking"))
        ) {
            return LinkLook.CONNECTING
        }
        if (linked) return LinkLook.CONNECTED
        return LinkLook.DISCONNECTED
    }

    fun label(look: LinkLook): String = when (look) {
        LinkLook.CONNECTING -> "Connecting"
        LinkLook.CONNECTED -> "Connected"
        LinkLook.DISCONNECTED -> "Disconnected"
        LinkLook.FAILED -> "Failed"
    }

    fun explain(look: LinkLook, status: String): String {
        val text = status.trim()
        return when (look) {
            LinkLook.CONNECTING -> "Looking for the Mac on this Wi-Fi."
            LinkLook.CONNECTED -> "Encrypted link on this Wi-Fi."
            LinkLook.DISCONNECTED -> "Open BridgeLink on the Mac, on the same Wi-Fi."
            LinkLook.FAILED -> if (text.startsWith("Could not") || text.startsWith("Needs attention")) {
                text
            } else {
                "The link failed. Try again."
            }
        }
    }

    fun icon(look: LinkLook): ImageVector = when (look) {
        LinkLook.CONNECTING -> Icons.Filled.Sync
        LinkLook.CONNECTED -> Icons.Filled.Link
        LinkLook.DISCONNECTED -> Icons.Filled.CloudOff
        LinkLook.FAILED -> Icons.Filled.Error
    }
}

/** Dot colour for a link state, from the redesign palette. */
@Composable
fun linkColor(look: LinkLook): androidx.compose.ui.graphics.Color = when (look) {
    LinkLook.CONNECTED -> Bridge.colors.ok
    LinkLook.CONNECTING -> Bridge.colors.wait
    LinkLook.FAILED -> MaterialTheme.colorScheme.error
    LinkLook.DISCONNECTED -> Bridge.colors.muted
}

@Composable
fun LinkStrip(model: PhoneModel, tag: String, compact: Boolean = false, showMac: Boolean = true) {
    val look = LinkFace.look(model.linked, model.linkPhase, model.status)
    val spoken = Announce.link(look)
    val tint = linkColor(look)
    Row(
        modifier = Modifier
            .testTag(tag)
            .semantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = spoken
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s8),
    ) {
        if (compact) {
            Box(Modifier.size(BridgeTokens.s8).clip(CircleShape).background(tint))
            Text(LinkFace.label(look), style = MaterialTheme.typography.labelMedium, color = tint)
            val mac = model.macName.trim()
            if (showMac && look == LinkLook.CONNECTED && mac.isNotEmpty()) {
                Text(
                    "· $mac",
                    style = MaterialTheme.typography.labelMedium,
                    color = Bridge.colors.muted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        } else {
            Icon(LinkFace.icon(look), contentDescription = LinkFace.label(look), tint = tint)
            Column {
                Text(LinkFace.label(look), style = MaterialTheme.typography.titleSmall)
                Text(
                    LinkFace.explain(look, model.status),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
