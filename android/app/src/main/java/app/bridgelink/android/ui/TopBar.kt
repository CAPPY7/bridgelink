package app.bridgelink.android.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import app.bridgelink.android.R

/** Page buttons on the right of the top bar. Only buttons with a real action are shown. */
@Composable
fun TopActions(model: PhoneModel, actions: PhoneActions) {
    when (model.page) {
        Page.Messages -> TopIcon(R.drawable.lc_refresh_cw, "Refresh texts", "sms-refresh", actions::refreshSms)
        Page.Files -> TopIcon(R.drawable.lc_upload, "Send files", "files-send-top", actions::pickFile)
        Page.History -> ClearPill(actions)
        else -> Unit
    }
}

@Composable
private fun ClearPill(actions: PhoneActions) {
    val c = Bridge.colors
    Surface(
        onClick = actions::clearHistory,
        shape = RoundedCornerShape(BridgeTokens.chipRadius),
        color = c.card,
        border = BorderStroke(BridgeTokens.hairline, c.line),
        modifier = Modifier.heightIn(min = BridgeTokens.buttonMin).padding(vertical = BridgeTokens.s4).testTag("history-clear"),
    ) {
        Row(
            Modifier.padding(horizontal = BridgeTokens.s14),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(BridgeTokens.s6),
        ) {
            LineIcon(R.drawable.lc_trash_2, null, c.muted, BridgeTokens.buttonIcon)
            Text("Clear", color = c.muted, fontFamily = Jakarta, fontWeight = FontWeight.SemiBold, fontSize = BridgeTokens.chipText)
        }
    }
}
