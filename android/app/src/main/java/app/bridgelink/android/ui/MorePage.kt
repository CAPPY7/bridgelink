package app.bridgelink.android.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import app.bridgelink.android.R

/** More: the link banner, then one clean row for each page that is not on the bottom bar. */
@Composable
fun MorePage(model: PhoneModel, actions: PhoneActions) {
    val c = Bridge.colors
    DesignScroll {
        LiveBanner(
            BannerWords.more(model.linked, model.linkPhase, model.status, model.macName),
            model.linked,
            "more-banner",
            BannerWords.battery(model.linked, model.macBattery),
        )
        MoreRow(R.drawable.lc_folder, c.iconWell, c.teal, "Files", "Send, scan and browse recent files", "more-files") { model.page = Page.Files }
        MoreRow(R.drawable.lc_mouse_pointer_2, c.iconWell, c.teal, "Remote", "Trackpad, volume and media keys for the Mac", "more-remote") { model.page = Page.Remote }
        MoreRow(R.drawable.lc_cast, c.iconWell, c.teal, "Mirror", "Show this phone's screen on the Mac", "more-mirror") { model.page = Page.Mirror }
        MoreRow(R.drawable.lc_history, c.iconWell, c.teal, "History", "Everything you sent and received", "more-history") {
            model.page = Page.History
            actions.searchHistory()
        }
        MoreRow(R.drawable.lc_settings, c.iconWell, c.teal, "Settings", "Connection, pairing, sharing and permissions", "more-settings") { model.page = Page.Settings }
        FootNote(
            (if (model.version.isNotEmpty()) "BridgeLink " + model.version else "BridgeLink") + " · Encrypted link",
            "more-foot",
        )
    }
}

@Composable
private fun MoreRow(@DrawableRes icon: Int, well: Color, ink: Color, title: String, line: String, tag: String, onClick: () -> Unit) {
    val c = Bridge.colors
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(BridgeTokens.bigRowRadius),
        color = c.card,
        border = BorderStroke(BridgeTokens.hairline, if (c.dark) c.line else c.ink.copy(alpha = 0.05f)),
        modifier = Modifier.fillMaxWidth().heightIn(min = BridgeTokens.bigRowMin).testTag(tag),
    ) {
        Row(
            Modifier.padding(horizontal = BridgeTokens.s16, vertical = BridgeTokens.s16),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s14),
        ) {
            Box(
                Modifier.size(BridgeTokens.bigWell).clip(RoundedCornerShape(BridgeTokens.bigWellRadius)).background(well),
                contentAlignment = Alignment.Center,
            ) { LineIcon(icon, null, ink, BridgeTokens.bigWellIcon) }
            Column(Modifier.weight(1f)) {
                Text(title, color = c.ink, fontFamily = Jakarta, fontWeight = FontWeight.Bold, fontSize = BridgeTokens.bigRowTitle)
                Text(line, color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.Medium, fontSize = BridgeTokens.bigRowSub)
            }
            Chevron()
        }
    }
}
